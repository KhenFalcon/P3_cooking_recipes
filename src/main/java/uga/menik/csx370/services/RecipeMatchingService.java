package uga.menik.csx370.services;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.stereotype.Service;
import uga.menik.csx370.models.Recipe;

@Service
public class RecipeMatchingService {

    private final AIQueryService aiQueryService;

    public RecipeMatchingService(
            AIQueryService aiQueryService) {
        this.aiQueryService = aiQueryService;
    }

    private static final Set<String> STOP_WORDS = Set.of(
        "i", "want", "to", "make", "something",
        "with", "and", "a", "the", "find", "me",
        "recipe", "recipes", "using", "can",
        "what", "cook", "some", "show", "for"
    );

    public List<Recipe> findMatches(
            String query, List<Recipe> recipes) {

        String interpretedQuery =
                aiQueryService.interpretQuery(query);

        List<String> keywords = Arrays.stream(
                interpretedQuery.toLowerCase(Locale.ROOT)
                    .split("[^a-z0-9]+"))
                .filter(word -> !word.isBlank())
                .filter(word -> !STOP_WORDS.contains(word))
                .distinct()
                .toList();

        if (keywords.isEmpty()) {
            return List.of();
        }

        return recipes.stream()
                .filter(recipe -> {
                    String content = (
                        recipe.getTitle() + " " +
                        recipe.getIngredients() + " " +
                        recipe.getNer()
                    ).toLowerCase(Locale.ROOT);

                    return keywords.stream()
                            .allMatch(content::contains);
                })
                .toList();
    }
}
