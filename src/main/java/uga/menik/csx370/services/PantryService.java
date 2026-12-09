package uga.menik.csx370.services;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import uga.menik.csx370.models.PantryItem;

@Service
public class PantryService {
    
    private final DataSource dataSource;

    @Autowired
    public PantryService(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public List<PantryItem> getPantry(String userId) throws SQLException {
        final String sql = """
                SELECT p.userId, p.ingredientId, i.ingredientName, p.quantity, p.quantityUnit
                FROM pantryItems p
                JOIN ingredients i ON i.ingredientId = p.ingredientId
                WHERE p.userId = ?
                ORDER BY i.ingredientName
                """;
        List<PantryItem> pantryItems = new ArrayList<>();

        try (Connection conn = dataSource.getConnection();
                PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, userId);

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    pantryItems.add(new PantryItem(
                            rs.getInt("userId"),
                            rs.getInt("ingredientId"),
                            rs.getString("ingredientName"),
                            rs.getFloat("quantity"),
                            rs.getString("quantityUnit")));
                }
            }
        }

        return pantryItems;
    }

    public boolean addIngredients(String userId, String[] ingredients, String[] quantities, String[] units)
            throws IllegalArgumentException, SQLException {
        if (ingredients == null || quantities == null || units == null
                || ingredients.length != quantities.length || quantities.length != units.length) {
            throw new IllegalArgumentException(
                    "The ingredient, quantity, and unit lists must have equal lengths.");
        }

        final String sql = """
                INSERT INTO pantryItems (userId, ingredientId, quantity, quantityUnit)
                VALUES (?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                    quantity = VALUES(quantity),
                    quantityUnit = VALUES(quantityUnit)
                """;

        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                for (int i = 0; i < ingredients.length; i++) {
                    float quantity = parseQuantity(quantities[i]);
                    PantryItem pantryItem = toPantryItem(conn, userId, ingredients[i], quantity, units[i]);

                    stmt.setInt(1, pantryItem.getUserId());
                    stmt.setInt(2, pantryItem.getIngredientId());
                    stmt.setFloat(3, pantryItem.getQuantity());
                    stmt.setString(4, pantryItem.getQuantityUnit());
                    stmt.executeUpdate();
                }
                conn.commit();
                return true;
            } catch (SQLException | RuntimeException e) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
                throw e;
            }
        }
    }

    public boolean editPantryItem(String userId, String ingredientId, String newQuantity, String newUnit) throws SQLException {
        final String sql = """
                UPDATE pantryItems
                SET quantity = ?, quantityUnit = ?
                WHERE userId = ? AND ingredientId = ?
                """;

        try (Connection conn = dataSource.getConnection();
                PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setFloat(1, parseQuantity(newQuantity));
            stmt.setString(2, newUnit);
            stmt.setString(3, userId);
            stmt.setString(4, ingredientId);
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean removePantryItem(String userId, String ingredientId, String quantity, String unit)
            throws SQLException {
        final String sql = "DELETE FROM pantryItems WHERE userId = ? AND ingredientId = ?";

        try (Connection conn = dataSource.getConnection();
                PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, userId);
            stmt.setString(2, ingredientId);
            return stmt.executeUpdate() > 0;
        }
    }

    // --- private helper methods ---

    private PantryItem toPantryItem(
            Connection conn, String userId, String ingredientName, float quantity, String unit) throws SQLException {
        String cleanedName = ingredientName == null ? "" : ingredientName.strip();
        if (cleanedName.isEmpty()) {
            throw new IllegalArgumentException("Ingredient name is required.");
        }

        final String ingredientIdSql = "SELECT ingredientId FROM ingredients WHERE ingredientName = ? LIMIT 1";
        int ingredientId;
        try (PreparedStatement stmt = conn.prepareStatement(ingredientIdSql)) {
            stmt.setString(1, cleanedName);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    ingredientId = rs.getInt("ingredientId");
                } else {
                    ingredientId = insertIngredient(conn, cleanedName);
                }
            }
        }

        return new PantryItem(Integer.parseInt(userId), ingredientId, cleanedName, quantity, unit);
    }

    private int insertIngredient(Connection conn, String ingredientName) throws SQLException {
        final String sql = "INSERT INTO ingredients (ingredientName) VALUES (?)";
        try (PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setString(1, ingredientName);
            stmt.executeUpdate();

            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Failed to retrieve ingredientId for: " + ingredientName);
                }
                return keys.getInt(1);
            }
        }
    }

    private static float parseQuantity(String quantity) {
        if (quantity == null) {
            throw new IllegalArgumentException("Quantity is required.");
        }
        try {
            float parsedQuantity = Float.parseFloat(quantity);
            if (!Float.isFinite(parsedQuantity) || parsedQuantity < 0) {
                throw new IllegalArgumentException("Quantity must be a finite, non-negative number.");
            }
            return parsedQuantity;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Quantity must be a valid number.", e);
        }
    }
}
