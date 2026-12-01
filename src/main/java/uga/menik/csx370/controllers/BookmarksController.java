/**
Copyright (c) 2026 Sami Menik, PhD. All rights reserved.

This is a project developed by Dr. Menik to give the students an opportunity to apply database concepts learned in the class in a real world project. Permission is granted to host a running version of this software and to use images or videos of this work solely for the purpose of demonstrating the work to potential employers. Any form of reproduction, distribution, or transmission of the software's source code, in part or whole, without the prior written consent of the copyright owner, is strictly prohibited.
*/
package uga.menik.csx370.controllers;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import uga.menik.csx370.models.Post;
import uga.menik.csx370.models.User;
import uga.menik.csx370.services.BookmarksService;
import uga.menik.csx370.services.UserService;
import uga.menik.csx370.utility.Utility;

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

        // Following lines populate sample data.
        User user = userService.getLoggedInUser();

        // List<Post> recipes = Utility.createSampleRecipes();
        // mv.addObject("recipes", recipes);

        // If an error occured, you can set the following property with the
        // error message to show the error message to the user.
        String errorMessage = error; // Corrected from "Some error occured!" (Always forced it to appear)
        mv.addObject("errorMessage", errorMessage);

        // Show no content message if posts is empty
        // if (posts.isEmpty())
            mv.addObject("isNoContent", true);

        mv.addObject("loggedInUser", userService.getLoggedInUser());
        return mv;
    }
    
}
