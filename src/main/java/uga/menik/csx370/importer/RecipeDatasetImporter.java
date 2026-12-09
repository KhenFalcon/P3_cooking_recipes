package uga.menik.csx370.importer;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.sql.DataSource;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

import uga.menik.csx370.App;
import uga.menik.csx370.models.ImportAttempt;
import uga.menik.csx370.services.ImporterService;
import uga.menik.csx370.utility.RecipeDatasetImportUtils;
import uga.menik.csx370.utility.RecipeDatasetImportUtils.RecipeIngredient;
import uga.menik.csx370.utility.RecipeDatasetImportUtils.RecipeRow;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.stereotype.Component;

/**
 * Initializes the database schema and imports the seed CSV during Spring Boot startup.
 * The paths default to database_setup.sql and dataset.csv in the working directory.
 *
 * The paths can be overridden with recipe.dataset.path and
 * recipe.database-setup.path.
 */
@Component
public final class RecipeDatasetImporter implements ApplicationRunner {
    private static final int DATASET_USER_ID = 10001;
    private static final String DATASET_USERNAME = "recipe_dataset_import";
    private static final String DATASET_PASSWORD = "recipe_dataset_password";
    private static final int BATCH_SIZE = 500;
    private static final CSVFormat CSV_FORMAT = CSVFormat.DEFAULT.builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .build();

    private final DataSource dataSource;
    private final ImporterService importerService;

    private final Path datasetPath;
    private final Path databaseSetupPath;

    public RecipeDatasetImporter(
            DataSource dataSource,
            ImporterService importerService,
            @Value("${recipe.dataset.path:dataset.csv}") String datasetPath,
            @Value("${recipe.database-setup.path:database_setup.sql}") String databaseSetupPath) {
        this.dataSource = dataSource;
        this.importerService = importerService;
        this.datasetPath = Path.of(datasetPath);
        this.databaseSetupPath = Path.of(databaseSetupPath);
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        requireFile(databaseSetupPath, "Database setup SQL");
        requireFile(datasetPath, "Dataset CSV");

        try (Connection connection = dataSource.getConnection()) {
            runDatabaseSetup(connection, databaseSetupPath);
            importCsv(connection, datasetPath);
        }
    }

    public static void main(String[] args) {
        SpringApplication.run(App.class, args);
    }

    private static void runDatabaseSetup(Connection connection, Path setupPath) throws IOException {
        ScriptUtils.executeSqlScript(connection, new FileSystemResource(setupPath.toFile()));
    }

    private static void requireFile(Path path, String description) throws IOException {
        if (!Files.isRegularFile(path)) {
            throw new IOException(description + " file does not exist: " + path.toAbsolutePath());
        }
    }

    private void importCsv(Connection connection, Path csvPath) throws IOException, SQLException {
        ImportAttempt previousAttempt = importerService.getImportAttempt();
        if (previousAttempt.isSuccessful()
                && previousAttempt.getSuccessAttempt() == previousAttempt.getImportAttempts()) {
            backfillExistingRecipeIngredients(connection, csvPath);
            System.out.println("Dataset was already imported successfully on attempt "
                    + previousAttempt.getSuccessAttempt() + "; skipping.");
            return;
        }

        ImportAttempt currentAttempt = importerService.startImportAttempt();
        int attemptNumber = currentAttempt.getImportAttempts();
        ensureDatasetUser(connection);
        backfillExistingRecipeHashes(connection, csvPath);

        Timestamp importTime = Timestamp.valueOf(LocalDateTime.now());
        String findHashSql = "SELECT recipeId FROM recipeHashes WHERE datasetHash = ?";
        String insertRecipeSql = """
                INSERT INTO recipes
                    (postDate, userId, title, directions, link, source, ner)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        String insertHashSql = "INSERT INTO recipeHashes (recipeId, datasetHash) VALUES (?, ?)";
        String insertIngredientSql = "INSERT INTO ingredients (ingredientName) VALUES (?)";
        String updateIngredientSql = "UPDATE ingredients SET ingredientName = ? WHERE ingredientId = ?";
        String insertRecipeIngredientSql = """
                INSERT INTO recipeIngredients (recipeId, ingredientId, quantity, quantityUnit)
                VALUES (?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                    quantity = VALUES(quantity),
                    quantityUnit = VALUES(quantityUnit)
                """;
        long processed = 0;
        long inserted = 0;
        Map<String, Integer> ingredientIds = loadIngredientIds(connection);

        try (Reader reader = Files.newBufferedReader(csvPath, StandardCharsets.UTF_8);
                CSVParser parser = CSV_FORMAT.parse(reader);
                PreparedStatement findHash = connection.prepareStatement(findHashSql);
                PreparedStatement insertRecipe = connection.prepareStatement(
                        insertRecipeSql, Statement.RETURN_GENERATED_KEYS);
                PreparedStatement insertHash = connection.prepareStatement(insertHashSql);
                PreparedStatement insertIngredient = connection.prepareStatement(
                        insertIngredientSql, Statement.RETURN_GENERATED_KEYS);
                PreparedStatement updateIngredient = connection.prepareStatement(updateIngredientSql);
                PreparedStatement insertRecipeIngredient = connection.prepareStatement(
                        insertRecipeIngredientSql)) {
            Map<String, String> headers = RecipeDatasetImportUtils.findHeaders(parser);
            RecipeDatasetImportUtils.requireHeaders(headers);

            connection.setAutoCommit(false);
            try {
                for (CSVRecord record : parser) {
                    RecipeRow row = RecipeDatasetImportUtils.readRecipe(record, headers);
                    String hash = RecipeDatasetImportUtils.datasetHash(row);
                    findHash.setString(1, hash);
                    Integer existingRecipeId = null;
                    try (ResultSet existing = findHash.executeQuery()) {
                        if (existing.next()) {
                            existingRecipeId = existing.getInt("recipeId");
                        }
                    }
                    if (existingRecipeId != null) {
                        ensureRecipeIngredients(
                                existingRecipeId,
                                row,
                                record.getRecordNumber(),
                                ingredientIds,
                                insertIngredient,
                                updateIngredient,
                                insertRecipeIngredient);
                        processed++;
                        if (processed % BATCH_SIZE == 0) {
                            connection.commit();
                        }
                        continue;
                    }

                    insertRecipe.setTimestamp(1, importTime);
                    insertRecipe.setInt(2, DATASET_USER_ID);
                    insertRecipe.setString(3, row.title());
                    insertRecipe.setString(4, row.directionsJson());
                    insertRecipe.setString(5, row.link());
                    insertRecipe.setString(6, row.source());
                    insertRecipe.setString(7, row.nerJson());
                    insertRecipe.executeUpdate();

                    int recipeId;
                    try (ResultSet generatedKeys = insertRecipe.getGeneratedKeys()) {
                        if (!generatedKeys.next()) {
                            throw new SQLException("MySQL did not return a recipeId for CSV record "
                                    + record.getRecordNumber());
                        }
                        recipeId = generatedKeys.getInt(1);
                    }

                    ensureRecipeIngredients(
                            recipeId,
                            row,
                            record.getRecordNumber(),
                            ingredientIds,
                            insertIngredient,
                            updateIngredient,
                            insertRecipeIngredient);
                    insertHash.setInt(1, recipeId);
                    insertHash.setString(2, hash);
                    insertHash.executeUpdate();
                    processed++;
                    inserted++;

                    if (processed % BATCH_SIZE == 0) {
                        connection.commit();
                        System.out.println("Processed " + processed + " CSV rows; inserted "
                                + inserted + " new recipes.");
                    }
                }

                connection.commit();
            } catch (SQLException | IOException | RuntimeException exception) {
                connection.rollback();
                throw exception;
            }
        } finally {
            connection.setAutoCommit(true);
        }

        importerService.recordSuccessfulAttempt(attemptNumber);
        System.out.println("Finished. Processed " + processed + " CSV rows; inserted " + inserted
                + " new recipes and skipped " + (processed - inserted)
                + " existing matches. Successful attempt: " + attemptNumber + ".");
    }

    private static void backfillExistingRecipeIngredients(
            Connection connection, Path csvPath) throws IOException, SQLException {
        String findHashSql = "SELECT recipeId FROM recipeHashes WHERE datasetHash = ?";
        String insertIngredientSql = "INSERT INTO ingredients (ingredientName) VALUES (?)";
        String updateIngredientSql = "UPDATE ingredients SET ingredientName = ? WHERE ingredientId = ?";
        String insertRecipeIngredientSql = """
                INSERT INTO recipeIngredients (recipeId, ingredientId, quantity, quantityUnit)
                VALUES (?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                    quantity = VALUES(quantity),
                    quantityUnit = VALUES(quantityUnit)
                """;
        Map<String, Integer> ingredientIds = loadIngredientIds(connection);
        long processed = 0;

        try (Reader reader = Files.newBufferedReader(csvPath, StandardCharsets.UTF_8);
                CSVParser parser = CSV_FORMAT.parse(reader);
                PreparedStatement findHash = connection.prepareStatement(findHashSql);
                PreparedStatement insertIngredient = connection.prepareStatement(
                        insertIngredientSql, Statement.RETURN_GENERATED_KEYS);
                PreparedStatement updateIngredient = connection.prepareStatement(updateIngredientSql);
                PreparedStatement insertRecipeIngredient = connection.prepareStatement(
                        insertRecipeIngredientSql)) {
            Map<String, String> headers = RecipeDatasetImportUtils.findHeaders(parser);
            RecipeDatasetImportUtils.requireHeaders(headers);

            connection.setAutoCommit(false);
            try {
                for (CSVRecord record : parser) {
                    RecipeRow row = RecipeDatasetImportUtils.readRecipe(record, headers);
                    findHash.setString(1, RecipeDatasetImportUtils.datasetHash(row));
                    Integer recipeId = null;
                    try (ResultSet existing = findHash.executeQuery()) {
                        if (existing.next()) {
                            recipeId = existing.getInt("recipeId");
                        }
                    }
                    if (recipeId != null) {
                        ensureRecipeIngredients(
                                recipeId,
                                row,
                                record.getRecordNumber(),
                                ingredientIds,
                                insertIngredient,
                                updateIngredient,
                                insertRecipeIngredient);
                        processed++;
                        if (processed % BATCH_SIZE == 0) {
                            connection.commit();
                        }
                    }
                }
                connection.commit();
            } catch (SQLException | IOException | RuntimeException exception) {
                connection.rollback();
                throw exception;
            }
        } finally {
            connection.setAutoCommit(true);
        }

        if (processed > 0) {
            System.out.println("Backfilled ingredient relationships for " + processed
                    + " previously imported recipes.");
        }
    }

    private static void ensureDatasetUser(Connection connection) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement(
                "SELECT username FROM users WHERE userId = ?")) {
            query.setInt(1, DATASET_USER_ID);
            try (ResultSet result = query.executeQuery()) {
                if (result.next()) {
                    String existingUsername = result.getString("username");
                    if (!DATASET_USERNAME.equals(existingUsername)) {
                        throw new SQLException("userId " + DATASET_USER_ID
                                + " already belongs to '" + existingUsername
                                + "', not the dataset import account");
                    }
                    return;
                }
            }
        }

        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO users (userId, username, password, firstName, lastName) "
                        + "VALUES (?, ?, ?, ?, ?)")) {
            insert.setInt(1, DATASET_USER_ID);
            insert.setString(2, DATASET_USERNAME);
            insert.setString(3, DATASET_PASSWORD);
            insert.setString(4, "Recipe");
            insert.setString(5, "Dataset");
            insert.executeUpdate();
        }
    }

    private static void ensureRecipeHashesTable(Connection connection) throws SQLException {
        String createTableSql = """
                CREATE TABLE IF NOT EXISTS recipeHashes (
                    recipeId INT NOT NULL,
                    datasetHash CHAR(64) NOT NULL,
                    PRIMARY KEY (recipeId),
                    UNIQUE KEY uq_recipes_dataset_hash (datasetHash),
                    FOREIGN KEY (recipeId) REFERENCES recipes(recipeId)
                )
                """;
        try (Statement statement = connection.createStatement()) {
            statement.execute(createTableSql);
        }
    }

    private static void ensureRecipeHashIndex(Connection connection) throws SQLException {
        String sql = "SELECT 1 FROM information_schema.statistics "
                + "WHERE table_schema = DATABASE() AND table_name = 'recipeHashes' "
                + "AND column_name = 'datasetHash' AND non_unique = 0";
        try (Statement query = connection.createStatement();
                ResultSet result = query.executeQuery(sql)) {
            if (!result.next()) {
                try (Statement statement = connection.createStatement()) {
                    statement.execute("CREATE UNIQUE INDEX uq_recipes_dataset_hash "
                            + "ON recipeHashes (datasetHash)");
                }
            }
        }
    }

    private static void backfillExistingRecipeHashes(Connection connection, Path csvPath)
            throws IOException, SQLException {
        String selectSql = "SELECT r.recipeId, r.title, r.directions, r.link, r.source, r.ner "
                + "FROM recipes r LEFT JOIN recipeHashes h ON h.recipeId = r.recipeId "
                + "WHERE r.userId = ? AND h.recipeId IS NULL";
        Map<RecipeIdentity, List<Integer>> existingRecipes = new HashMap<>();

        try (PreparedStatement select = connection.prepareStatement(selectSql)) {
            select.setInt(1, DATASET_USER_ID);
            try (ResultSet rows = select.executeQuery()) {
                while (rows.next()) {
                    RecipeIdentity identity = new RecipeIdentity(
                            stripTrailing(rows.getString("title")),
                            rows.getString("directions"),
                            RecipeDatasetImportUtils.optionalValue(
                                    stripTrailing(rows.getString("link"))),
                            RecipeDatasetImportUtils.optionalValue(
                                    stripTrailing(rows.getString("source"))),
                            RecipeDatasetImportUtils.optionalValue(rows.getString("ner")));
                    existingRecipes.computeIfAbsent(identity, ignored -> new java.util.ArrayList<>())
                            .add(rows.getInt("recipeId"));
                }
            }
        }
        if (existingRecipes.isEmpty()) {
            return;
        }

        Map<RecipeIdentity, List<RecipeRow>> datasetRecipes = new HashMap<>();
        try (Reader reader = Files.newBufferedReader(csvPath, StandardCharsets.UTF_8);
                CSVParser parser = CSV_FORMAT.parse(reader)) {
            Map<String, String> headers = RecipeDatasetImportUtils.findHeaders(parser);
            RecipeDatasetImportUtils.requireHeaders(headers);
            for (CSVRecord record : parser) {
                RecipeRow row = RecipeDatasetImportUtils.readRecipe(record, headers);
                datasetRecipes.computeIfAbsent(recipeIdentity(row), ignored -> new java.util.ArrayList<>())
                        .add(row);
            }
        }

        String findHashSql = "SELECT recipeId FROM recipeHashes WHERE datasetHash = ?";
        String insertSql = "INSERT INTO recipeHashes (recipeId, datasetHash) VALUES (?, ?)";
        long registered = 0;

        connection.setAutoCommit(false);
        try (PreparedStatement findHash = connection.prepareStatement(findHashSql);
                PreparedStatement insert = connection.prepareStatement(insertSql)) {
            for (Map.Entry<RecipeIdentity, List<Integer>> entry : existingRecipes.entrySet()) {
                List<Integer> recipeIds = entry.getValue();
                List<RecipeRow> matchingRows = datasetRecipes.get(entry.getKey());
                if (recipeIds.size() != 1 || matchingRows == null || matchingRows.size() != 1) {
                    throw new SQLException("Could not uniquely match unhashed dataset recipe IDs "
                            + recipeIds + " to one CSV record after removing recipes.ingredients");
                }

                int recipeId = recipeIds.get(0);
                String hash = RecipeDatasetImportUtils.datasetHash(matchingRows.get(0));
                findHash.setString(1, hash);
                try (ResultSet existing = findHash.executeQuery()) {
                    if (existing.next()) {
                        throw new SQLException("Recipes " + recipeId + " and "
                                + existing.getInt("recipeId")
                                + " have identical dataset fields; resolve this duplicate before importing.");
                    }
                }

                insert.setInt(1, recipeId);
                insert.setString(2, hash);
                insert.executeUpdate();
                registered++;

                if (registered % BATCH_SIZE == 0) {
                    connection.commit();
                }
            }
            connection.commit();
        } catch (SQLException | RuntimeException exception) {
            connection.rollback();
            throw exception;
        } finally {
            connection.setAutoCommit(true);
        }

        if (registered > 0) {
            System.out.println("Registered " + registered
                    + " existing recipes for duplicate-safe imports.");
        }
    }

    private static RecipeIdentity recipeIdentity(RecipeRow row) {
        return new RecipeIdentity(
                stripTrailing(row.title()),
                row.directionsJson(),
                stripTrailing(row.link()),
                stripTrailing(row.source()),
                row.nerJson());
    }

    private static String stripTrailing(String value) {
        return value == null ? null : value.stripTrailing();
    }

    private static void ensureRecipeIngredients(
            int recipeId,
            RecipeRow row,
            long recordNumber,
            Map<String, Integer> ingredientIds,
            PreparedStatement insertIngredient,
            PreparedStatement updateIngredient,
            PreparedStatement insertRecipeIngredient) throws SQLException {
        List<RecipeIngredient> recipeIngredients = RecipeDatasetImportUtils
                .buildRecipeIngredients(row, recordNumber);
        for (RecipeIngredient recipeIngredient : recipeIngredients) {
            String name = recipeIngredient.name();
            String ingredientKey = RecipeDatasetImportUtils.normalizeIngredientName(name);
            Integer ingredientId = ingredientIds.get(ingredientKey);
            if (ingredientId == null) {
                insertIngredient.setString(1, name);
                insertIngredient.executeUpdate();
                try (ResultSet generatedKeys = insertIngredient.getGeneratedKeys()) {
                    if (!generatedKeys.next()) {
                        throw new SQLException(
                                "MySQL did not return an ingredientId for '" + name + "'");
                    }
                    ingredientId = generatedKeys.getInt(1);
                }
                ingredientIds.put(ingredientKey, ingredientId);
            } else if (recipeIngredient.canonical()) {
                updateIngredient.setString(1, name);
                updateIngredient.setInt(2, ingredientId);
                updateIngredient.executeUpdate();
            }

            insertRecipeIngredient.setInt(1, recipeId);
            insertRecipeIngredient.setInt(2, ingredientId);
            if (recipeIngredient.quantity() == null) {
                insertRecipeIngredient.setNull(3, Types.FLOAT);
            } else {
                insertRecipeIngredient.setDouble(3, recipeIngredient.quantity());
            }
            if (recipeIngredient.quantityUnit() == null) {
                insertRecipeIngredient.setNull(4, Types.CHAR);
            } else {
                insertRecipeIngredient.setString(4, recipeIngredient.quantityUnit());
            }
            insertRecipeIngredient.executeUpdate();
        }
    }

    private static Map<String, Integer> loadIngredientIds(Connection connection) throws SQLException {
        Map<String, Integer> ingredientIds = new HashMap<>();
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery(
                        "SELECT ingredientId, ingredientName FROM ingredients")) {
            while (rows.next()) {
                ingredientIds.putIfAbsent(
                        RecipeDatasetImportUtils.normalizeIngredientName(
                                rows.getString("ingredientName")),
                        rows.getInt("ingredientId"));
            }
        }
        return ingredientIds;
    }

    private record RecipeIdentity(
            String title, String directions, String link, String source, String ner) {
    }
}
