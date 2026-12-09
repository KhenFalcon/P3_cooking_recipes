package uga.menik.csx370.models;

public class PantryItem {
    /**
     * The userId of the user who's pantry this ingredient is in
     */
    private final int userId;
    /**
     * The ingredientId of this ingredient
     */
    private final int ingredientId;
    /**
     * The conventional name of this ingredient
     */
    private final String ingredient;
    /**
     * The quantity of this ingredient
     */
    private final float quantity;
    /**
     * The unit for the quantity of this ingredient
     */
    private final String quantityUnit;

    public PantryItem(int userId, int ingredientId, String ingredient, float quantity, String quantityUnit) {
        this.userId = userId;
        this.ingredientId = ingredientId;
        this.ingredient = ingredient;
        this.quantity = quantity;
        this.quantityUnit = quantityUnit;
    }

    // --- getter methods ---

    public int getUserId() {
        return userId;
    }

    public int getIngredientId() {
        return ingredientId;
    }
    
    public String getIngredientName() {
        return ingredient;
    }

    public float getQuantity() {
        return quantity;
    }

    public String getQuantityUnit() {
        return quantityUnit;
    }
}
