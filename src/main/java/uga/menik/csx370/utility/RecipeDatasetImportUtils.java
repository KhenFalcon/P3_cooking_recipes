package uga.menik.csx370.utility;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

public final class RecipeDatasetImportUtils {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Pattern MIXED_OR_SIMPLE_QUANTITY = Pattern.compile(
            "^(\\d+\\s+\\d+/\\d+|\\d+/\\d+|\\d+(?:\\.\\d+)?)(?:\\s+|$)(.*)$");
    private static final Pattern QUANTITY_RANGE = Pattern.compile(
            "^(\\d+\\s+\\d+/\\d+|\\d+/\\d+|\\d+(?:\\.\\d+)?)\\s*"
                    + "(?:to|or|-)\\s*(\\d+\\s+\\d+/\\d+|\\d+/\\d+|\\d+(?:\\.\\d+)?)"
                    + "(?:\\s+|$)(.*)$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern FIRST_WORD = Pattern.compile("^([\\p{L}.]+)(?:\\s+|$)(.*)$");
    private static final Pattern MEASURE_PARENTHESIS = Pattern.compile(
            "^\\s*\\([^)]*\\b(?:oz|ounces?|lb|pounds?|g|grams?|kg|ml|l|liters?)\\b"
                    + "[^)]*\\)\\s*(.*)$",
            Pattern.CASE_INSENSITIVE);
    private static final Set<String> LEADING_DESCRIPTORS = Set.of(
            "large", "small", "medium", "whole", "fresh", "frozen", "boned", "skinless",
            "boneless", "chopped", "diced", "sliced", "shredded", "grated", "minced",
            "crushed", "ground", "dry", "dried", "soft", "softened", "cooked", "uncooked",
            "instant", "firmly", "packed", "thawed", "drained", "thin", "finely", "coarsely");

    private RecipeDatasetImportUtils() {
    }

    public static Map<String, String> findHeaders(CSVParser parser) {
        return parser.getHeaderMap().keySet().stream()
                .collect(Collectors.toMap(
                        RecipeDatasetImportUtils::normalizeHeader,
                        header -> header,
                        (first, ignored) -> first));
    }

    public static void requireHeaders(Map<String, String> headers) {
        for (String required : new String[] {
                "title", "ingredients", "directions", "link", "source", "ner"
        }) {
            if (!headers.containsKey(required)) {
                throw new IllegalArgumentException("CSV is missing the required column: " + required);
            }
        }
    }

    public static RecipeRow readRecipe(CSVRecord record, Map<String, String> headers)
            throws IOException {
        String title = record.get(headers.get("title"));
        String ingredientsJson = record.get(headers.get("ingredients"));
        String directionsJson = record.get(headers.get("directions"));
        String link = optionalValue(record.get(headers.get("link")));
        String source = optionalValue(record.get(headers.get("source")));
        String nerJson = optionalValue(record.get(headers.get("ner")));

        requireText(title, "title", record);
        requireText(ingredientsJson, "ingredients", record);
        requireText(directionsJson, "directions", record);
        requireMaxLength(title, 255, "title", record);
        requireMaxLength(link, 255, "link", record);
        requireMaxLength(source, 255, "source", record);
        requireMaxTextBytes(ingredientsJson, "ingredients", record);
        requireMaxTextBytes(directionsJson, "directions", record);
        requireMaxTextBytes(nerJson, "NER", record);
        List<String> ingredientDescriptions = readJsonArray(
                ingredientsJson, "ingredients", record);
        readJsonArray(directionsJson, "directions", record);
        List<String> normalizedIngredients = nerJson == null
                ? List.of()
                : readJsonArray(nerJson, "NER", record);

        return new RecipeRow(
                title,
                ingredientsJson,
                directionsJson,
                link,
                source,
                nerJson,
                ingredientDescriptions,
                normalizedIngredients);
    }

    public static String datasetHash(RecipeRow row) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (String value : new String[] {
                    row.title(),
                    row.ingredientsJson(),
                    row.directionsJson(),
                    row.link(),
                    row.source(),
                    row.nerJson()
            }) {
                byte[] bytes = value == null ? null : value.getBytes(StandardCharsets.UTF_8);
                digest.update(ByteBuffer.allocate(Integer.BYTES)
                        .putInt(bytes == null ? -1 : bytes.length)
                        .array());
                if (bytes != null) {
                    digest.update(bytes);
                }
            }
            return java.util.HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    public static List<RecipeIngredient> buildRecipeIngredients(
            RecipeRow row, long recordNumber) {
        Map<String, IngredientUsage> ingredients = new LinkedHashMap<>();
        Set<String> matchedNormalizedNames = new java.util.HashSet<>();

        for (String description : row.ingredientDescriptions()) {
            List<String> parts = splitConjoinedIngredients(description, row.normalizedIngredients());
            for (String part : parts) {
                ParsedAmount amount = parseAmount(part);
                List<String> allMatchingNames = row.normalizedIngredients().stream()
                        .filter(name -> containsIngredientName(part, name))
                        .toList();
                allMatchingNames.stream()
                        .map(RecipeDatasetImportUtils::normalizeIngredientName)
                        .forEach(matchedNormalizedNames::add);
                List<String> matchingNames = allMatchingNames.stream()
                        .filter(name -> {
                            String normalizedName = normalizeIngredientName(name);
                            return allMatchingNames.stream().noneMatch(other -> {
                                String normalizedOther = normalizeIngredientName(other);
                                return normalizedOther.length() > normalizedName.length()
                                        && normalizedOther.startsWith(normalizedName + " ");
                            });
                        })
                        .toList();

                if (matchingNames.isEmpty()) {
                    String derivedName = deriveIngredientName(part, amount.remainder());
                    addIngredient(ingredients, derivedName, amount.quantity(), amount.unit(), false,
                            recordNumber);
                } else {
                    for (String name : matchingNames) {
                        addIngredient(ingredients, name, amount.quantity(), amount.unit(), true,
                                recordNumber);
                    }
                }
            }
        }

        for (String normalizedName : row.normalizedIngredients()) {
            if (!matchedNormalizedNames.contains(normalizeIngredientName(normalizedName))) {
                addIngredient(ingredients, normalizedName, null, null, true, recordNumber);
            }
        }

        return ingredients.values().stream()
                .map(usage -> new RecipeIngredient(
                        usage.name, usage.quantity, usage.quantityUnit, usage.canonical))
                .toList();
    }

    public static String normalizeIngredientName(String value) {
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]+", " ")
                .trim();
        return java.util.Arrays.stream(normalized.split("\\s+"))
                .map(RecipeDatasetImportUtils::singularize)
                .collect(Collectors.joining(" "));
    }

    private static String singularize(String word) {
        if (word.length() > 4 && word.endsWith("ies")) {
            return word.substring(0, word.length() - 3) + "y";
        }
        if (word.length() > 4 && (word.endsWith("ches") || word.endsWith("shes")
                || word.endsWith("xes") || word.endsWith("zes") || word.endsWith("oes"))) {
            return word.substring(0, word.length() - 2);
        }
        if (word.length() > 3 && word.endsWith("s")
                && !word.endsWith("ss") && !word.endsWith("us") && !word.endsWith("is")) {
            return word.substring(0, word.length() - 1);
        }
        return word;
    }

    private static List<String> splitConjoinedIngredients(
            String description, List<String> normalizedNames) {
        String normalizedDescription = normalizeIngredientName(description);
        boolean hasCompoundName = normalizedNames.stream()
                .map(RecipeDatasetImportUtils::normalizeIngredientName)
                .anyMatch(name -> name.contains(" and ")
                        && normalizedDescription.contains(name));
        if (hasCompoundName || description.contains(",")) {
            return List.of(description);
        }

        String[] parts = description.split("(?i)\\s+and\\s+");
        if (parts.length < 2) {
            return List.of(description);
        }
        List<String> result = new ArrayList<>();
        for (String part : parts) {
            if (!part.isBlank()) {
                result.add(part.trim());
            }
        }
        return result.isEmpty() ? List.of(description) : result;
    }

    private static boolean containsIngredientName(String description, String ingredientName) {
        String normalizedDescription = normalizeIngredientName(description);
        String normalizedName = normalizeIngredientName(ingredientName);
        return !normalizedName.isEmpty()
                && (" " + normalizedDescription + " ").contains(" " + normalizedName + " ");
    }

    private static void addIngredient(
            Map<String, IngredientUsage> ingredients,
            String name,
            Double quantity,
            String quantityUnit,
            boolean canonical,
            long recordNumber) {
        String cleanedName = name == null ? "" : name.trim();
        requireIngredientName(cleanedName, recordNumber);
        String key = normalizeIngredientName(cleanedName);
        IngredientUsage existing = ingredients.get(key);
        if (existing == null) {
            ingredients.put(key, new IngredientUsage(cleanedName, quantity, quantityUnit, canonical));
            return;
        }

        if (canonical && !existing.canonical) {
            existing.name = cleanedName;
            existing.canonical = true;
        }
        existing.merge(quantity, quantityUnit);
    }

    private static void requireIngredientName(String name, long recordNumber) {
        if (name.isBlank()) {
            throw new IllegalArgumentException(
                    "CSV record " + recordNumber + " has an ingredient with no usable name");
        }
        if (name.codePointCount(0, name.length()) > 255) {
            throw new IllegalArgumentException(
                    "CSV record " + recordNumber + " has an ingredient name longer than 255 characters");
        }
    }

    private static ParsedAmount parseAmount(String description) {
        Matcher range = QUANTITY_RANGE.matcher(description.trim());
        if (range.matches()) {
            String remainder = skipMeasureParenthesis(range.group(3));
            return new ParsedAmount(null, extractUnit(remainder, null), remainder);
        }

        Matcher quantity = MIXED_OR_SIMPLE_QUANTITY.matcher(description.trim());
        if (!quantity.matches()) {
            return new ParsedAmount(null, null, description.trim());
        }

        String remainder = skipMeasureParenthesis(quantity.group(2));
        Double amount = parseNumber(quantity.group(1));
        String unit = extractUnit(remainder, amount);
        return new ParsedAmount(amount, unit, remainder);
    }

    private static Double parseNumber(String value) {
        String trimmed = value.trim();
        int mixedNumberSpace = trimmed.indexOf(' ');
        if (mixedNumberSpace > 0) {
            double whole = Double.parseDouble(trimmed.substring(0, mixedNumberSpace));
            return whole + parseFraction(trimmed.substring(mixedNumberSpace + 1));
        }
        if (trimmed.contains("/")) {
            return parseFraction(trimmed);
        }
        return Double.valueOf(trimmed);
    }

    private static double parseFraction(String value) {
        String[] parts = value.split("/");
        return Double.parseDouble(parts[0]) / Double.parseDouble(parts[1]);
    }

    private static String extractUnit(String remainder, Double quantity) {
        Matcher firstWord = FIRST_WORD.matcher(remainder.trim());
        if (!firstWord.matches()) {
            return quantity == null ? null : "whole";
        }

        String candidate = firstWord.group(1).toLowerCase(Locale.ROOT).replace(".", "");
        String unit = switch (candidate) {
            case "c", "cup", "cups" -> "cups";
            case "tsp", "teaspoon", "teaspoons" -> "teaspoons";
            case "tbsp", "tablespoon", "tablespoons" -> "tablespoons";
            case "lb", "lbs", "pound", "pounds" -> "pounds";
            case "oz", "ounce", "ounces" -> "ounces";
            case "pt", "pint", "pints" -> "pints";
            case "qt", "quart", "quarts" -> "quarts";
            case "gal", "gallon", "gallons" -> "gallons";
            case "g", "gram", "grams" -> "grams";
            case "kg", "kilogram", "kilograms" -> "kilograms";
            case "ml", "milliliter", "milliliters" -> "milliliters";
            case "l", "liter", "liters" -> "liters";
            case "clove", "cloves" -> "cloves";
            case "can", "cans" -> "cans";
            case "jar", "jars" -> "jars";
            case "pkg", "package", "packages" -> "packages";
            case "box", "boxes" -> "boxes";
            case "stick", "sticks" -> "sticks";
            case "slice", "slices" -> "slices";
            case "egg", "eggs" -> "eggs";
            case "dash", "dashes" -> "dashes";
            case "pinch", "pinches" -> "pinches";
            case "bottle", "bottles" -> "bottles";
            case "carton", "cartons" -> "cartons";
            case "container", "containers" -> "containers";
            case "envelope", "envelopes" -> "envelopes";
            case "head", "heads" -> "heads";
            case "bunch", "bunches" -> "bunches";
            case "loaf", "loaves" -> "loaves";
            case "piece", "pieces" -> "pieces";
            case "whole" -> "whole";
            default -> null;
        };
        if (unit != null) {
            return unit;
        }

        String[] words = remainder.trim().toLowerCase(Locale.ROOT).split("\\s+");
        for (String word : words) {
            if ("whole".equals(word)) {
                return "whole";
            }
            if (!LEADING_DESCRIPTORS.contains(word)) {
                break;
            }
        }
        return quantity == null ? null : "whole";
    }

    private static String deriveIngredientName(String description, String remainder) {
        String name = skipMeasureParenthesis(remainder);
        Matcher firstWord = FIRST_WORD.matcher(name.trim());
        if (firstWord.matches() && isKnownUnit(firstWord.group(1))) {
            name = firstWord.group(2);
        }

        String[] words = name.trim().split("\\s+");
        int firstIngredientWord = 0;
        while (firstIngredientWord < words.length
                && LEADING_DESCRIPTORS.contains(words[firstIngredientWord]
                        .toLowerCase(Locale.ROOT).replaceAll("[^a-z]", ""))) {
            firstIngredientWord++;
        }
        if (firstIngredientWord > 0 && firstIngredientWord < words.length) {
            name = String.join(" ", java.util.Arrays.copyOfRange(
                    words, firstIngredientWord, words.length));
        }
        name = name.replaceAll("^[,;:.\\s]+|[,;:.\\s]+$", "").trim();
        if (name.isBlank()) {
            name = description.trim();
        }
        return name;
    }

    private static boolean isKnownUnit(String word) {
        return extractUnit(word + " ingredient", 1.0) != null
                && !"whole".equals(extractUnit(word + " ingredient", 1.0));
    }

    private static String skipMeasureParenthesis(String value) {
        Matcher matcher = MEASURE_PARENTHESIS.matcher(value);
        return matcher.matches() ? matcher.group(1).trim() : value.trim();
    }

    private static List<String> readJsonArray(String value, String field, CSVRecord record)
            throws IOException {
        final JsonNode node;
        try {
            node = JSON.readTree(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("CSV record " + record.getRecordNumber()
                    + " has invalid JSON in " + field, exception);
        }

        if (node == null || !node.isArray()) {
            throw new IllegalArgumentException("CSV record " + record.getRecordNumber()
                    + " must contain a JSON array in " + field);
        }
        List<String> values = new ArrayList<>();
        for (JsonNode item : node) {
            if (!item.isTextual()) {
                throw new IllegalArgumentException("CSV record " + record.getRecordNumber()
                        + " must contain only strings in the " + field + " JSON array");
            }
            values.add(item.asText());
        }
        return List.copyOf(values);
    }

    private static void requireText(String value, String field, CSVRecord record) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    "CSV record " + record.getRecordNumber() + " has an empty " + field);
        }
    }

    private static void requireMaxLength(
            String value, int maxLength, String field, CSVRecord record) {
        if (value != null && value.codePointCount(0, value.length()) > maxLength) {
            throw new IllegalArgumentException("CSV record " + record.getRecordNumber()
                    + " has a " + field + " longer than " + maxLength + " characters");
        }
    }

    private static void requireMaxTextBytes(String value, String field, CSVRecord record) {
        if (value != null && value.getBytes(StandardCharsets.UTF_8).length > 65_535) {
            throw new IllegalArgumentException("CSV record " + record.getRecordNumber()
                    + " has " + field + " larger than MySQL TEXT can store");
        }
    }

    private static String normalizeHeader(String header) {
        return header.replace("\uFEFF", "").trim().toLowerCase(Locale.ROOT);
    }

    public static String optionalValue(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    public record RecipeRow(
            String title,
            String ingredientsJson,
            String directionsJson,
            String link,
            String source,
            String nerJson,
            List<String> ingredientDescriptions,
            List<String> normalizedIngredients) {
    }

    public record RecipeIngredient(
            String name, Double quantity, String quantityUnit, boolean canonical) {
    }

    private record ParsedAmount(Double quantity, String unit, String remainder) {
    }

    private static final class IngredientUsage {
        private String name;
        private Double quantity;
        private String quantityUnit;
        private boolean canonical;

        private IngredientUsage(
                String name, Double quantity, String quantityUnit, boolean canonical) {
            this.name = name;
            this.quantity = quantity;
            this.quantityUnit = quantityUnit;
            this.canonical = canonical;
        }

        private void merge(Double otherQuantity, String otherUnit) {
            if (quantity == null || otherQuantity == null) {
                quantity = null;
            } else if (quantityUnit == null || otherUnit == null
                    || !quantityUnit.equalsIgnoreCase(otherUnit)) {
                quantity = null;
            } else {
                quantity += otherQuantity;
            }

            if (quantityUnit == null || otherUnit == null
                    || !quantityUnit.equalsIgnoreCase(otherUnit)) {
                quantityUnit = null;
            }
        }
    }
}
