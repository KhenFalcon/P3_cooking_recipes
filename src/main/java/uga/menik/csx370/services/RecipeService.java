package uga.menik.csx370.services;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import uga.menik.csx370.models.Recipe;
import uga.menik.csx370.utility.RecipeDatasetImportUtils;

@Service
public class RecipeService {

    public static final int HOME_RECIPE_LIMIT = 50;
    private final DataSource dataSource;

    @Autowired
    public RecipeService(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public List<Recipe> getHomeRecipes(String currentUserId) throws SQLException {
        return getHomeRecipes(currentUserId, 1);
    }

    /**
     * Gets recent recipes posted by any user for the home page, newest first.
     */
    public List<Recipe> getHomeRecipes(String currentUserId, int page) throws SQLException {
        int offset = (Math.max(1, page) - 1) * HOME_RECIPE_LIMIT;

        final String recipesSql = """
                SELECT r.recipeId, r.postDate, r.userId, r.title, r.directions, r.link, r.source, r.ner,
                       EXISTS (
                           SELECT 1 FROM bookmarks b
                           WHERE b.userId = ? AND b.recipeId = r.recipeId
                       ) AS isBookmarked
                FROM recipes r
                ORDER BY r.postDate DESC, r.recipeId DESC
                LIMIT ? OFFSET ?
                """;

        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(recipesSql)) {

            stmt.setString(1, currentUserId);
            stmt.setInt(2, HOME_RECIPE_LIMIT + 1);
            stmt.setInt(3, offset);

            List<Integer> recipeIds = new ArrayList<>();
            List<Object[]> rows = new ArrayList<>();

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    int recipeId = rs.getInt("recipeId");
                    recipeIds.add(recipeId);
                    rows.add(new Object[] {
                            recipeId,
                            rs.getTimestamp("postDate"),
                            rs.getInt("userId"),
                            rs.getString("title"),
                            rs.getString("directions"),
                            rs.getString("link"),
                            rs.getString("source"),
                            rs.getString("ner"),
                            rs.getBoolean("isBookmarked")
                    });
                }
            }

            if (rows.isEmpty()) return List.of();

            Map<Integer, List<String>> ingredientsByRecipe = loadIngredients(conn, recipeIds);
            List<Recipe> recipes = new ArrayList<>(rows.size());

            for (Object[] row : rows) {
                int recipeId = (int) row[0];
                Timestamp ts = (Timestamp) row[1];
                recipes.add(new Recipe(
                        recipeId,
                        ts != null ? ts.toLocalDateTime() : null,
                        (int) row[2],
                        (String) row[3],
                        ingredientsByRecipe.getOrDefault(recipeId, List.of()),
                        Recipe.parse((String) row[4]),
                        (String) row[5],
                        (String) row[6],
                        Recipe.parse((String) row[7]),
                        (boolean) row[8]));
            }

            return recipes;
        }
    }

    /**
     * Gets all recipes posted by a specific user, newest first.
     */
    public List<Recipe> getRecipesByUser(String currentUserId, int authorUserId) throws SQLException {
        final String userRecipesSql = """
                SELECT r.recipeId, r.postDate, r.userId, r.title, r.directions, r.link, r.source, r.ner,
                       EXISTS (
                           SELECT 1 FROM bookmarks b
                           WHERE b.userId = ? AND b.recipeId = r.recipeId
                       ) AS isBookmarked
                FROM recipes r
                WHERE r.userId = ?
                ORDER BY r.postDate DESC, r.recipeId DESC
                """;

        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(userRecipesSql)) {
            stmt.setString(1, currentUserId);
            stmt.setInt(2, authorUserId);
            return executeRecipeQuery(conn, stmt);
        }
    }

    private List<Recipe> executeRecipeQuery(Connection conn, PreparedStatement stmt) throws SQLException {
        List<Object[]> rows = new ArrayList<>();
        List<Integer> recipeIds = new ArrayList<>();

        try (ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                int recipeId = rs.getInt("recipeId");
                recipeIds.add(recipeId);
                rows.add(new Object[] {
                        recipeId,
                        rs.getTimestamp("postDate"),
                        rs.getInt("userId"),
                        rs.getString("title"),
                        rs.getString("directions"),
                        rs.getString("link"),
                        rs.getString("source"),
                        rs.getString("ner"),
                        rs.getBoolean("isBookmarked")
                });
            }
        }

        Map<Integer, List<String>> ingredientsByRecipe = recipeIds.isEmpty()
                ? Map.of()
                : loadIngredients(conn, recipeIds);

        List<Recipe> recipes = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            int recipeId = (int) row[0];
            java.sql.Timestamp ts = (java.sql.Timestamp) row[1];
            recipes.add(new Recipe(
                    recipeId,
                    ts != null ? ts.toLocalDateTime() : null,
                    (int) row[2],
                    (String) row[3],
                    ingredientsByRecipe.getOrDefault(recipeId, List.of()),
                    Recipe.parse((String) row[4]),
                    (String) row[5],
                    (String) row[6],
                    Recipe.parse((String) row[7]),
                    (boolean) row[8]));
        }

        return recipes;
    }

    public int createRecipe(
            int userId,
            String title,
            String[] ingredients,
            double[] quantities,
            String[] units,
            String directions,
            String ner,
            String source,
            String link) throws SQLException {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Recipe title is required.");
        }
        if (ingredients == null || ingredients.length == 0) {
            throw new IllegalArgumentException("At least one ingredient is required.");
        }

        List<String> directionSteps = splitLines(directions);
        if (directionSteps.isEmpty()) {
            throw new IllegalArgumentException("Recipe directions are required.");
        }

        List<String> nerTags = splitCommaList(ner);
        String directionsJson = Recipe.stringify(directionSteps);
        String nerJson = nerTags.isEmpty() ? null : Recipe.stringify(nerTags);

        final String insertRecipeSql = """
                INSERT INTO recipes (postDate, userId, title, directions, link, source, ner)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        final String selectIngredientsSql = "SELECT ingredientId, ingredientName FROM ingredients";
        final String insertIngredientSql = "INSERT INTO ingredients (ingredientName) VALUES (?)";
        final String insertRecipeIngredientSql = """
                INSERT INTO recipeIngredients (recipeId, ingredientId, quantity, quantityUnit)
                VALUES (?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                    quantity = VALUES(quantity),
                    quantityUnit = VALUES(quantityUnit)
                """;

        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int recipeId;
                try (PreparedStatement stmt = conn.prepareStatement(insertRecipeSql, Statement.RETURN_GENERATED_KEYS)) {
                    stmt.setTimestamp(1, Timestamp.valueOf(LocalDateTime.now()));
                    stmt.setInt(2, userId);
                    stmt.setString(3, title.strip());
                    stmt.setString(4, directionsJson);
                    setNullableString(stmt, 5, link);
                    setNullableString(stmt, 6, source);
                    setNullableString(stmt, 7, nerJson);
                    stmt.executeUpdate();

                    try (ResultSet keys = stmt.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("Failed to retrieve generated recipeId.");
                        }
                        recipeId = keys.getInt(1);
                    }
                }

                Map<String, Integer> existingIngredients = new HashMap<>();
                try (PreparedStatement stmt = conn.prepareStatement(selectIngredientsSql);
                     ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        existingIngredients.putIfAbsent(
                                RecipeDatasetImportUtils.normalizeIngredientName(rs.getString("ingredientName")),
                                rs.getInt("ingredientId"));
                    }
                }

                try (PreparedStatement insertIngStmt = conn.prepareStatement(insertIngredientSql, Statement.RETURN_GENERATED_KEYS);
                     PreparedStatement linkIngStmt = conn.prepareStatement(insertRecipeIngredientSql)) {

                    for (int i = 0; i < ingredients.length; i++) {
                        String rawName = ingredients[i] == null ? "" : ingredients[i].strip();
                        if (rawName.isEmpty()) {
                            continue;
                        }

                        String normalizedKey = RecipeDatasetImportUtils.normalizeIngredientName(rawName);
                        Integer ingredientId = existingIngredients.get(normalizedKey);
                        if (ingredientId == null) {
                            insertIngStmt.setString(1, rawName);
                            insertIngStmt.executeUpdate();
                            try (ResultSet keys = insertIngStmt.getGeneratedKeys()) {
                                if (!keys.next()) {
                                    throw new SQLException("Failed to retrieve generated ingredientId.");
                                }
                                ingredientId = keys.getInt(1);
                            }
                            existingIngredients.put(normalizedKey, ingredientId);
                        }

                        linkIngStmt.setInt(1, recipeId);
                        linkIngStmt.setInt(2, ingredientId);
                        if (quantities != null && i < quantities.length) {
                            linkIngStmt.setDouble(3, quantities[i]);
                        } else {
                            linkIngStmt.setNull(3, Types.FLOAT);
                        }
                        String unit = (units != null && i < units.length) ? units[i] : null;
                        setNullableString(linkIngStmt, 4, unit);
                        linkIngStmt.executeUpdate();
                    }
                }

                conn.commit();
                return recipeId;
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    private Map<Integer, List<String>> loadIngredients(Connection conn, List<Integer> recipeIds) throws SQLException {
        String placeholders = String.join(", ", Collections.nCopies(recipeIds.size(), "?"));
        String ingredientsSql = """
                SELECT ri.recipeId, i.ingredientName, ri.quantity, ri.quantityUnit
                FROM recipeIngredients ri
                JOIN ingredients i ON i.ingredientId = ri.ingredientId
                WHERE ri.recipeId IN (""" + placeholders + """
                )
                ORDER BY ri.recipeId, i.ingredientName
                """;

        Map<Integer, List<String>> ingredientsByRecipe = new HashMap<>();
        try (PreparedStatement stmt = conn.prepareStatement(ingredientsSql)) {
            for (int i = 0; i < recipeIds.size(); i++) {
                stmt.setInt(i + 1, recipeIds.get(i));
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    ingredientsByRecipe
                            .computeIfAbsent(rs.getInt("recipeId"), id -> new ArrayList<>())
                            .add(formatIngredient(
                                    rs.getString("ingredientName"),
                                    (Number) rs.getObject("quantity"),
                                    rs.getString("quantityUnit")));
                }
            }
        }
        return ingredientsByRecipe;
    }

    private static String formatIngredient(String name, Number quantity, String unit) {
        StringJoiner text = new StringJoiner(" ");
        if (quantity != null) {
            double q = quantity.doubleValue();
            text.add(q == Math.rint(q) ? String.valueOf((long) q) : String.valueOf(quantity.floatValue()));
        }
        if (unit != null && !unit.isBlank()) {
            text.add(unit.strip());
        }
        text.add(name);
        return text.toString();
    }

    private static List<String> splitLines(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        return Arrays.stream(text.split("\\R"))
                .map(String::strip)
                .filter(line -> !line.isEmpty())
                .toList();
    }

    private static List<String> splitCommaList(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        return Arrays.stream(text.split(","))
                .map(String::strip)
                .filter(tag -> !tag.isEmpty())
                .toList();
    }

    private static void setNullableString(PreparedStatement stmt, int index, String value) throws SQLException {
        if (value == null || value.isBlank()) {
            stmt.setNull(index, Types.VARCHAR);
        } else {
            stmt.setString(index, value.strip());
        }
    }
}