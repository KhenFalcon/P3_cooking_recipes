package uga.menik.csx370.controllers;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import uga.menik.csx370.models.Recipe;
import uga.menik.csx370.services.RecipeService;
import uga.menik.csx370.services.UserService;
import uga.menik.csx370.services.RecipeMatchingService;

@Controller
public class AISearchController {

    private final UserService userService;
    private final RecipeService recipeService;
    private final RecipeMatchingService matchingService;

    public AISearchController(
            UserService userService,
            RecipeService recipeService,
            RecipeMatchingService matchingService) {

        this.userService = userService;
        this.recipeService = recipeService;
        this.matchingService = matchingService;
    }

    @GetMapping("/aisearch")
    public ModelAndView webpage(
            @RequestParam(defaultValue = "") String query) {

        ModelAndView mv = new ModelAndView("ai_search_page");

        var user = userService.getLoggedInUser();
        List<Recipe> recipes = List.of();
        String errorMessage = "";

        if (!query.isBlank()) {
            try {
                List<Recipe> candidates = new ArrayList<>();

                int page = 1;
                int pageSize = RecipeService.HOME_RECIPE_LIMIT;

                while (true) {
                    List<Recipe> fetched =
                        recipeService.getHomeRecipes(
                            user.getUserId(), page);

                    candidates.addAll(fetched.subList(
                        0, Math.min(fetched.size(), pageSize)));

                    if (fetched.size() <= pageSize) {
                        break;
                    }

                    page++;
                }

                recipes = matchingService.findMatches(
                    query, candidates);

            } catch (SQLException e) {
                errorMessage = "Could not load recipes.";
            }
        }

        mv.addObject("loggedInUser", user);
        mv.addObject("query", query);
        mv.addObject("searched", !query.isBlank());
        mv.addObject("recipes", recipes);
        mv.addObject("resultCount", recipes.size());
        mv.addObject("errorMessage", errorMessage);
        mv.addObject("isNoContent",
                !query.isBlank() && recipes.isEmpty()
                && errorMessage.isEmpty());

        return mv;
    }
}
