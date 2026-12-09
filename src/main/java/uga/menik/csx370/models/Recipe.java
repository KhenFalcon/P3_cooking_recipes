package uga.menik.csx370.models;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class Recipe {
    private static final DateTimeFormatter POST_DATE_FORMATTER =
        DateTimeFormatter.ofPattern("MMM d, yyyy, hh:mm a", Locale.ENGLISH);
    private static final int DATASET_USER_ID = 10001;
    private static final String DATASET_AUTHOR_NAME = "RecipeNLG Archive";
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
     * the author's name
     */
    private final String authorName;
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
    /**
     * Whether the current logged-in user has bookmarked this recipe
     */
    private final boolean isBookmarked;

    public Recipe(int recipeId, LocalDateTime postDate, int userId, String title, List<String> ingredients,
                  List<String> directions, String link, String source, List<String> ner) {
        this(recipeId, postDate, userId, String.valueOf(userId), title, ingredients, directions, link, source, ner, false);
    }

    public Recipe(int recipeId, LocalDateTime postDate, int userId, String title, List<String> ingredients,
                  List<String> directions, String link, String source, List<String> ner, boolean isBookmarked) {
        this(recipeId, postDate, userId, String.valueOf(userId), title, ingredients, directions, link, source, ner, isBookmarked);
    }

    public Recipe(int recipeId, LocalDateTime postDate, int userId, String authorName, String title, List<String> ingredients,
                  List<String> directions, String link, String source, List<String> ner, boolean isBookmarked) {
        this.recipeId = recipeId;
        this.postDate = postDate;
        this.userId = userId;
        this.authorName = authorName;
        this.title = title;
        this.ingredients = ingredients;
        this.directions = directions;
        this.link = link;
        this.source = source;
        this.ner = ner;
        this.isBookmarked = isBookmarked;
    }

    public static List<String> parse(String dbList) {
        // Consider importing json package if applicable

        List<String> result = new ArrayList<>();
        if (dbList == null || dbList.isBlank()) return result;
        String s = dbList.strip();
        int end = s.length() - 1; // index of the closing ']'
        if (end < 1 || s.charAt(0) != '[' || s.charAt(end) != ']') throw invalid(dbList);

        int i = skipSpaces(s, 1, end);
        if (i == end) return result; // "[]"
        while (true) {
            if (s.charAt(i) != '"') throw invalid(dbList);
            i++;
            StringBuilder item = new StringBuilder();
            while (true) {
                if (i >= end) throw invalid(dbList); // string never closed
                char c = s.charAt(i++);
                if (c == '"') break;
                if (c != '\\') {
                    item.append(c);
                    continue;
                }
                if (i >= end) throw invalid(dbList);
                char escaped = s.charAt(i++);
                switch (escaped) {
                    case '"', '\\', '/' -> item.append(escaped);
                    case 'b' -> item.append('\b');
                    case 'f' -> item.append('\f');
                    case 'n' -> item.append('\n');
                    case 'r' -> item.append('\r');
                    case 't' -> item.append('\t');
                    case 'u' -> {
                        if (i + 4 > end) throw invalid(dbList);
                        int codeUnit = 0;
                        for (int k = 0; k < 4; k++) {
                            int digit = Character.digit(s.charAt(i + k), 16);
                            if (digit < 0) throw invalid(dbList);
                            codeUnit = codeUnit * 16 + digit;
                        }
                        item.append((char) codeUnit);
                        i += 4;
                    }
                    default -> throw invalid(dbList);
                }
            }
            result.add(item.toString());

            i = skipSpaces(s, i, end);
            if (i == end) return result;
            if (s.charAt(i) != ',') throw invalid(dbList);
            i = skipSpaces(s, i + 1, end);
            if (i == end) throw invalid(dbList); // trailing comma
        }
    }

    public static String stringify(List<String> list) {
        StringBuilder sb = new StringBuilder("[");
        if (list != null) {
            for (int i = 0; i < list.size(); i++) {
                String item = list.get(i);
                if (item == null) throw new IllegalArgumentException("List contains a null element");
                if (i > 0) sb.append(", ");
                sb.append('"');
                for (char c : item.toCharArray()) {
                    switch (c) {
                        case '"' -> sb.append("\\\"");
                        case '\\' -> sb.append("\\\\");
                        case '\n' -> sb.append("\\n");
                        case '\r' -> sb.append("\\r");
                        case '\t' -> sb.append("\\t");
                        default -> {
                            if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                            else sb.append(c);
                        }
                    }
                }
                sb.append('"');
            }
        }
        return sb.append(']').toString();
    }

    /** returns the index of the first non-whitespace char in s[from, end], or end */
    private static int skipSpaces(String s, int from, int end) {
        int i = from;
        while (i < end && Character.isWhitespace(s.charAt(i))) i++;
        return i;
    }

    private static IllegalArgumentException invalid(String text) {
        return new IllegalArgumentException("Not a valid list of strings: " + text);
    }

    // --- Getter Methods --- 

    public int getRecipeId() {
        return recipeId;
    }

    public LocalDateTime getPostDate() {
        return postDate;
    }

    public String getFormattedPostDate() {
        return postDate == null ? "" : postDate.format(POST_DATE_FORMATTER);
    }

    public int getUserId() {
        return userId;
    }

    public String getAuthorName() {
        if (userId == DATASET_USER_ID || "Recipe Dataset".equalsIgnoreCase(authorName)) return DATASET_AUTHOR_NAME;
        return (authorName == null || authorName.isBlank()) ? String.valueOf(userId) : authorName;
    }

    public String getTitle() {
        return title;
    }

    public List<String> getIngredients() {
        return ingredients == null ? List.of() : List.copyOf(ingredients);
    }

    public List<String> getDirections() {
        return directions == null ? List.of() : List.copyOf(directions);
    }

    public String getLink() {
        return (link == null || link.isBlank()) ? null : link.strip();
    }

    public String getFormattedLink() {
        String clean = getLink();
        if (clean == null) return null;
        if (clean.startsWith("http://") || clean.startsWith("https://")) {
            return clean;
        }
        return "https://" + clean;
    }

    public String getSource() {
        return (source == null || source.isBlank()) ? null : source.strip();
    }

    public List<String> getNer() {
        return ner == null ? List.of() : List.copyOf(ner);
    }

    public boolean hasNer() {
        return ner != null && !ner.isEmpty();
    }

    public boolean getIsBookmarked() {
        return isBookmarked;
    }
}
