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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import uga.menik.csx370.models.Recipe;
import uga.menik.csx370.services.BookmarksService;
import uga.menik.csx370.services.UserService;

/**
 * Handles /bookmarks and its sub URLs.
 * No other URLs at this point.
 * 
 * Learn more about @Controller here: 
 * https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller.html
 */
@Controller
@RequestMapping("/bookmarks")
public class BookmarksController {

    private final BookmarksService bookmarksService;
    private final UserService userService;

    @Autowired
    public BookmarksController(BookmarksService bookmarksService, UserService userService) {
        this.bookmarksService = bookmarksService;
        this.userService = userService;
    }

    /**
     * /bookmarks URL itself is handled by this.
     */
    @GetMapping
    public ModelAndView webpage(@RequestParam(name = "error", required = false) String error) {
        // posts_page is a mustache template from src/main/resources/templates.
        // ModelAndView class enables initializing one and populating placeholders
        // in the template using Java objects assigned to named properties.
        ModelAndView mv = new ModelAndView("posts_page");

        List<Recipe> recipes = List.of();
        String errorMessage = error;
        try {
            recipes = bookmarksService.getRecipes(userService.getLoggedInUser().getUserId());
        } catch (SQLException e) {
            e.printStackTrace();
            errorMessage = "Could not load your bookmarks. Please try again.";
        }
        mv.addObject("recipes", recipes);

        mv.addObject("errorMessage", errorMessage);

        // Show no content message if there are no bookmarked recipes
        mv.addObject("isNoContent", recipes.isEmpty());

        mv.addObject("loggedInUser", userService.getLoggedInUser());
        return mv;
    }

    /** bookmarks a recipe for the logged-in user (the "Save" button on a recipe card). */
    @PostMapping("/{recipeId}")
    public String addBookmark(@PathVariable("recipeId") String recipeId) {
        bookmarksService.addBookmark(recipeId);
        return "redirect:/"; // since "/" is only place to bookmark recipes, stay on that page
    }

    /** removes a bookmark for the logged-in user. */
    @PostMapping("/{recipeId}/remove")
    public String removeBookmark(@PathVariable("recipeId") String recipeId) {
        bookmarksService.removeBookmark(recipeId);
        return "redirect:/bookmarks";
    }
    
}
