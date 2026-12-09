/**
Copyright (c) 2026 Sami Menik, PhD. All rights reserved.

This is a project developed by Dr. Menik to give the students an opportunity to apply database concepts learned in the class in a real world project. Permission is granted to host a running version of this software and to use images or videos of this work solely for the purpose of demonstrating the work to potential employers. Any form of reproduction, distribution, or transmission of the software's source code, in part or whole, without the prior written consent of the copyright owner, is strictly prohibited.
*/
package uga.menik.csx370.controllers;

import java.sql.SQLException;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import uga.menik.csx370.models.Recipe;
import uga.menik.csx370.models.User;
import uga.menik.csx370.services.RecipeService;
import uga.menik.csx370.services.UserService;

/**
 * This controller handles the home page and some of its sub URLs.
 */
@Controller
@RequestMapping
public class HomeController {

    private final RecipeService recipeService;
    private final UserService userService;

    @Autowired
    public HomeController(RecipeService recipeService, UserService userService) {
        this.recipeService = recipeService;
        this.userService = userService;
    }

    /**
     * This is the specific function that handles the root URL itself.
     * 
     * Note that this accepts a URL parameter called error.
     * The value to this parameter can be shown to the user as an error message.
     * See notes in HashtagSearchController.java regarding URL parameters.
     */
    @GetMapping
    public ModelAndView webpage(
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "error", required = false) String error) {
        // See notes on ModelAndView in BookmarksController.java.
        ModelAndView mv = new ModelAndView("home_page");
        User loggedInUser = userService.getLoggedInUser();
        int currentPage = Math.max(1, page);

        List<Recipe> recipes = List.of();
        boolean hasNext = false;
        String errorMessage = error;

        try {
            List<Recipe> fetched = recipeService.getHomeRecipes(loggedInUser.getUserId(), currentPage);
            hasNext = fetched.size() > RecipeService.HOME_RECIPE_LIMIT;
            recipes = hasNext ? fetched.subList(0, RecipeService.HOME_RECIPE_LIMIT) : fetched;
        } catch (SQLException e) {
            e.printStackTrace();
            errorMessage = "Could not load recipes. Please try again.";
        }

        mv.addObject("recipes", recipes);
        mv.addObject("hasPrev", currentPage > 1);
        mv.addObject("prevPage", currentPage - 1);
        mv.addObject("hasNext", hasNext);
        mv.addObject("nextPage", currentPage + 1);
        mv.addObject("errorMessage", errorMessage);
        mv.addObject("isNoContent", recipes.isEmpty());
        mv.addObject("loggedInUser", loggedInUser);

        return mv;
    }

}
