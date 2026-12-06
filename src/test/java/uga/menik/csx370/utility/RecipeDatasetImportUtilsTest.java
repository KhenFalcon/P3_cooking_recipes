package uga.menik.csx370.utility;

import java.util.List;

import junit.framework.TestCase;
import uga.menik.csx370.utility.RecipeDatasetImportUtils.RecipeIngredient;
import uga.menik.csx370.utility.RecipeDatasetImportUtils.RecipeRow;

public class RecipeDatasetImportUtilsTest extends TestCase {
    public void testUsesCanonicalNerNameAndParsesMixedFraction() {
        List<RecipeIngredient> ingredients = RecipeDatasetImportUtils.buildRecipeIngredients(
                row(List.of("1 1/2 c. diced onions"), List.of("Onions")), 1);

        assertEquals(1, ingredients.size());
        assertEquals("Onions", ingredients.get(0).name());
        assertEquals(Double.valueOf(1.5), ingredients.get(0).quantity());
        assertEquals("cups", ingredients.get(0).quantityUnit());
    }

    public void testKeepsRawIngredientsMissingFromNerWithNullAmounts() {
        List<RecipeIngredient> ingredients = RecipeDatasetImportUtils.buildRecipeIngredients(
                row(List.of("salt and pepper"), List.of("salt")), 2);

        assertEquals(2, ingredients.size());
        assertEquals("salt", ingredients.get(0).name());
        assertNull(ingredients.get(0).quantity());
        assertNull(ingredients.get(0).quantityUnit());
        assertEquals("pepper", ingredients.get(1).name());
        assertNull(ingredients.get(1).quantity());
        assertNull(ingredients.get(1).quantityUnit());
    }

    public void testPrefersSpecificNerMatchAndParsesPackageUnit() {
        List<RecipeIngredient> ingredients = RecipeDatasetImportUtils.buildRecipeIngredients(
                row(List.of("1 (10 1/2 oz.) can chicken gravy"),
                        List.of("chicken", "chicken gravy")), 3);

        assertEquals(1, ingredients.size());
        assertEquals("chicken gravy", ingredients.get(0).name());
        assertEquals(Double.valueOf(1.0), ingredients.get(0).quantity());
        assertEquals("cans", ingredients.get(0).quantityUnit());
    }

    public void testAddsUnmatchedNerNameWithNullAmounts() {
        List<RecipeIngredient> ingredients = RecipeDatasetImportUtils.buildRecipeIngredients(
                row(List.of("1 c. flour"), List.of("flour", "salt")), 4);

        assertEquals(2, ingredients.size());
        assertEquals("salt", ingredients.get(1).name());
        assertNull(ingredients.get(1).quantity());
        assertNull(ingredients.get(1).quantityUnit());
    }

    private static RecipeRow row(List<String> descriptions, List<String> normalizedNames) {
        return new RecipeRow(
                "Example recipe", "[]", "[]", null, null, null, descriptions, normalizedNames);
    }
}
