package uga.menik.csx370.services;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import uga.menik.csx370.models.Recipe;

@Service 
public class BookmarksService {
    private final DataSource dataSource;
    private final UserService userService;

    @Autowired
    public BookmarksService(DataSource dataSource, UserService userService) {
        this.dataSource = dataSource;
        this.userService = userService;
    }

    /**
     * Gets the recipes bookmarked by the given user, newest first.
     * Uses two queries (recipes, then all of their ingredients) instead of one
     * ingredient query per recipe.
     *
     * @param userId the user whose bookmarks to load
     * @return the bookmarked recipes; empty if the user has none
     * @throws SQLException if either query fails
     */
    public List<Recipe> getRecipes(String userId) throws SQLException {
        final String recipesSql = """
                SELECT r.recipeId, r.postDate, r.userId, u.firstName, u.lastName, r.title, r.directions, r.link, r.source, r.ner
                FROM bookmarks b
                JOIN recipes r ON r.recipeId = b.recipeId
                JOIN users u ON u.userId = r.userId
                WHERE b.userId = ?
                ORDER BY r.postDate DESC, r.recipeId DESC
                """;
        final String ingredientsSql = """
                SELECT ri.recipeId, i.ingredientName, ri.quantity, ri.quantityUnit
                FROM bookmarks b
                JOIN recipeIngredients ri ON ri.recipeId = b.recipeId
                JOIN ingredients i ON i.ingredientId = ri.ingredientId
                WHERE b.userId = ?
                ORDER BY ri.recipeId, i.ingredientName
                """;

        try (Connection conn = dataSource.getConnection()) {
            // recipeId -> display strings such as "2 cup brown sugar"
            Map<Integer, List<String>> ingredientsByRecipe = new HashMap<>();
            try (PreparedStatement stmt = conn.prepareStatement(ingredientsSql)) {
                stmt.setString(1, userId);
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        ingredientsByRecipe
                                .computeIfAbsent(rs.getInt("recipeId"), id -> new ArrayList<>())
                                .add(formatIngredient(rs.getString("ingredientName"),
                                        (Number) rs.getObject("quantity"), rs.getString("quantityUnit")));
                    }
                }
            }

            List<Recipe> recipes = new ArrayList<>();
            try (PreparedStatement stmt = conn.prepareStatement(recipesSql)) {
                stmt.setString(1, userId);
                try (ResultSet rs = stmt.executeQuery()) {
                    while (rs.next()) {
                        int recipeId = rs.getInt("recipeId");
                        recipes.add(new Recipe(
                                recipeId,
                                rs.getTimestamp("postDate").toLocalDateTime(),
                                rs.getInt("userId"),
                                rs.getString("firstName") + " " + rs.getString("lastName"),
                                rs.getString("title"),
                                ingredientsByRecipe.getOrDefault(recipeId, List.of()),
                                Recipe.parse(rs.getString("directions")),
                                rs.getString("link"),
                                rs.getString("source"),
                                Recipe.parse(rs.getString("ner")),
                                true));
                    }
                }
            }
            return recipes;
        }
    }

    /** builds "2 cup brown sugar" */
    private static String formatIngredient(String name, Number quantity, String unit) {
        StringJoiner text = new StringJoiner(" ");
        if (quantity != null) {
            double q = quantity.doubleValue();
            text.add(q == Math.rint(q) ? String.valueOf((long) q) : String.valueOf(quantity.floatValue()));
        }
        if (unit != null && !unit.isBlank()) text.add(unit.strip());
        text.add(name);
        return text.toString();
    }

    /**
     * Checks if the recipe is bookmarked by the current logged-in user.
     * @param recipeId the recipe to check
     * @return true if bookmarked, false otherwise
     */
    public boolean isBookmarked(String recipeId) {
        // Prep Query - Write an SQL query to find the users that are not the current user.
        final String getBookmarkSql = "SELECT * FROM bookmarks WHERE userId = ? AND recipeId = ?";

        // Prep Query Params
        // postId = postId;
        String userId = userService.getLoggedInUser().getUserId();

        // Connect to DB - Run the query with a datasource.
        try (Connection conn = dataSource.getConnection();
                PreparedStatement getBookmarkStmt = conn.prepareStatement(getBookmarkSql)) {

            // Insert Query Params
            getBookmarkStmt.setString(1, userId);
            getBookmarkStmt.setString(2, recipeId);

            // Send Query
            try (ResultSet rs = getBookmarkStmt.executeQuery()) {
                return rs.next(); // Return true/false based on if there is an appropriate entry in bookmarks
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        // Replace the following line and return the list you created.
        return false;
    }

     /**
     * Adds a bookmark associated with the provided recipeId for the current logged-in user.
     * @param recipeId the recipe to bookmark
     */    
    public void addBookmark(String recipeId) {
        // Prep Query - Write an SQL query to insert a new post-bookmark into the database.
        final String createPostSql = "INSERT IGNORE INTO bookmarks (userId, recipeId) VALUES (?, ?)";

        // Prep Query Params
        String userId = userService.getLoggedInUser().getUserId();

        // Connect to DB
        try (Connection conn = dataSource.getConnection();
                PreparedStatement createPostStmt = conn.prepareStatement(createPostSql)) {

            // Insert Query Params
            createPostStmt.setString(1, userId);
            createPostStmt.setString(2, recipeId);

            // Send Query
            createPostStmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    /**
     * Removes the bookmark associated with the provided postId for the current logged-in user.
     * @param recipeId the recipe to un-bookmark
     */
    public void removeBookmark(String recipeId) {
        // Prep Query - Write an SQL query to insert a new post-bookmark into the database.
        final String createPostSql = "DELETE FROM bookmarks WHERE userId = ? AND recipeId = ?";

        // Prep Query Params
        // postId = postId;
        String userId = userService.getLoggedInUser().getUserId();

        // Connect to DB
        try (Connection conn = dataSource.getConnection();
                PreparedStatement createPostStmt = conn.prepareStatement(createPostSql)) {

            // Insert Query Params
            createPostStmt.setString(1, userId);
            createPostStmt.setString(2, recipeId);

            // Send Query
            createPostStmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
