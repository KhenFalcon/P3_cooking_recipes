package uga.menik.csx370.models;

import java.time.LocalDateTime;
import java.util.List;

public class Recipe {
    /**
     * Primary Key; enforces BSNF, because the other properties are all and only functionally 
     * dependent on this property
     */
    private final int recipeId;
    /**
     * The time the recipe was posted
     */
    private final LocalDateTime postDate;
    /**
     * the userId of the user that posted this recipe. kaggle.com has userId 10001
     */
    private final int userId;
    /**
     * Title/name of the recipe
     */
    private final String title;
    /**
     * The ingredients used in the recipe. May need to get parsed/stringified from the database.
     */
    private final List<String> ingredients;
    /**
     * The directions for the recipe. May need to get parsed/stringified from the database.
     */
    private final List<String> directions;
    /**
     * The original url/link to the source recipe
     */
    private final String link;
    /**
     * The name of the original source of the recipe
     */
    private final String source;
    /**
     * The Named Entity Recognition in the recipe (generally used for generic nutrition and dietary
     * restriction labels). May need to get parsed/stringified from the database.
     */
    private final List<String> ner;

    public Recipe( int recipeId, LocalDateTime postDate, int userId, String title, List<String> ingredients,
            List<String> directions, String link, String source, List<String> ner) {
        this.recipeId = recipeId;
        this.postDate = postDate;
        this.userId = userId;
        this.title = title;
        this.ingredients = ingredients;
        this.directions = directions;
        this.link = link;
        this.source = source;
        this.ner = ner;
    }

    public static List<String> parse(String dbList) {
        // TODO: parse the string from the database (ingredients, directions, etc.) into a List<String>
        // Consider importing json package if applicable
        return null;
    }

    public static String stringify(List<String> list) {
        // TODO: stringify the List<String> (ingredients, directions, etc.) into a string in the same format as in the DB.
        return null;
    }

    // --- Getter Methods --- 

    public int getRecipeId() {
        return recipeId;
    }

    public LocalDateTime getPostDate() {
        return postDate;
    }

    public int getUserId() {
        return userId;
    }

    public String getTitle() {
        return title;
    }

    public List<String> getIngredients() {
        return List.copyOf(ingredients);
    }

    public List<String> getDirections() {
        return List.copyOf(directions);
    }

    public String getLink() {
        return link;
    }

    public String getSource() {
        return source;
    }

    public List<String> getNer() {
        return List.copyOf(ner);
    }
}
