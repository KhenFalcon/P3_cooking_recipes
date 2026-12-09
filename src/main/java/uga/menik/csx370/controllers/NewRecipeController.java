package uga.menik.csx370.controllers;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import uga.menik.csx370.services.RecipeService;
import uga.menik.csx370.services.UserService;

@Controller
@RequestMapping({"/p-recipe", "/newrecipe"})
public class NewRecipeController {

    private final RecipeService recipeService;
    private final UserService userService;

    @Autowired
    public NewRecipeController(RecipeService recipeService, UserService userService) {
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
    public ModelAndView webpage(@RequestParam(name = "error", required = false) String error) {
        // See notes on ModelAndView in BookmarksController.java.
        ModelAndView mv = new ModelAndView("new_recipe_page");

        // If an error occured, you can set the following property with the
        // error message to show the error message to the user.
        // An error message can be optionally specified with a url query parameter too.
        String errorMessage = error;
        mv.addObject("errorMessage", errorMessage);

        mv.addObject("loggedInUser", userService.getLoggedInUser());
        return mv;
    }
    
    /**
     * 
     * TODO
     * 
     * @param ingredients
     * @param quantities
     * @param units
     * @param directions
     * @return
     */
    @PostMapping("/postrecipe")
    public String createRecipe(
            @RequestParam(name="title") String title,
            @RequestParam(name = "ingredients[]") String[] ingredients,
            @RequestParam(name = "quantities[]") double[] quantities,
            @RequestParam(name = "units[]") String[] units,
            @RequestParam(name = "directs") String directions,
            @RequestParam(name = "ner", required = false) String ner,
            @RequestParam(name = "src", required = false) String source,
            @RequestParam(name = "link", required = false) String link) {

        System.out.println("User is creating recipe: ");

        try {
            // Redirect the user if the post creation is a success.
            // postService.createPost(postText);
            int userId = Integer.parseInt(userService.getLoggedInUser().getUserId());
            recipeService.createRecipe(userId, title, ingredients, quantities, units, directions, ner, source, link);
            return "redirect:/newrecipe";

        } catch (Exception e) {
            // Redirect the user with an error message if there was an error.
            e.printStackTrace();
            String message = URLEncoder.encode("Failed to create the post. Please check your inputs and try again.",
                    StandardCharsets.UTF_8);
            return "redirect:/?error=" + message;
        }
    }
}
