package uga.menik.csx370.services;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import uga.menik.csx370.models.Recipe;

@Service
public class RecipeService {

    public static final int HOME_RECIPE_LIMIT = 50;
    private final DataSource dataSource;

    @Autowired
    public RecipeService(DataSource dataSource) {
        this.dataSource = dataSource;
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
}