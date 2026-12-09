package uga.menik.csx370.controllers;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.List;

import javax.naming.directory.InvalidAttributeValueException;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import uga.menik.csx370.models.PantryItem;
import uga.menik.csx370.services.PantryService;
import uga.menik.csx370.services.UserService;

@Controller
@RequestMapping("/pantry")
public class PantryController {
    
    private final UserService userService;
    private final PantryService pantryService;

    /**
     * Constructor
     */
    @Autowired
    public PantryController(UserService userService, PantryService pantryService) {
        this.userService = userService;
        this.pantryService = pantryService;
    }

    /**
     * /pantry main webpage
     * @param error
     * @return
     */
    @GetMapping
    public ModelAndView webpage(@RequestParam(name = "error", required = false) String error) throws SQLException {
        System.out.println("User is attempting to view pantry of the logged in user.");
        ModelAndView view = pantryOfSpecificUser(userService.getLoggedInUser().getUserId());
        if (error != null) {
            view.addObject("errorMessage", error);
        }
        return view;
    }
    
    /**
     * Gets the pantry of the given user
     * @param userId - the userId of the user we are retrieving the pantry of.
     * @return A new ModelAndView containing a List<PantryItem> object named pantry.
     */
    @GetMapping("/{userId}")
    public ModelAndView pantryOfSpecificUser(@PathVariable("userId") String userId) throws SQLException {
        System.out.println("User is attempting to view profile: " + userId);

        // See notes on ModelAndView in BookmarksController.java.
        ModelAndView mv = new ModelAndView("pantry_page");

        // List<PantryItem> pantryItems = Utility.createSamplePantryItems(Integer.parseInt(userId));
        List<PantryItem> pantryItems = pantryService.getPantry(userId);
        mv.addObject("pantry", pantryItems);
        mv.addObject("loggedInUser", userService.getLoggedInUser());

        // If an error occured, you can set the following property with the
        // error message to show the error message to the user.
        // String errorMessage = "Some error occured!";
        // mv.addObject("errorMessage", errorMessage);

        // Enable the following line if you want to show no content message.
        // Do that if your content list is empty.
        // mv.addObject("isNoContent", true);

        return mv;
    }
    
    /**
     * Adds submitted ingredients to the logged-in user's pantry.
     * @param ingredients ingredient names
     * @param quantities quantities for each ingredient
     * @param units units for each ingredient
     * @return
     */
    @PostMapping("/add")
    public String addIngredients(@RequestParam(name = "ingredients[]") String[] ingredients,
            @RequestParam(name = "quantities[]") String[] quantities,
            @RequestParam(name = "units[]") String[] units) {

        System.out.println("User is adding " + ingredients.length + " ingredients to their pantry.");

        try {
            String userId = userService.getLoggedInUser().getUserId();
            if (pantryService.addIngredients(userId, ingredients, quantities, units)) {
                return "redirect:/pantry";
            }
            String message = URLEncoder.encode("Could not add the ingredients. Please try again.",
                    StandardCharsets.UTF_8);
            return "redirect:/pantry?error=" + message;
        } catch (SQLException | IllegalArgumentException e) {
            String message = URLEncoder.encode("Could not add the ingredients. Please check the values and try again.",
                    StandardCharsets.UTF_8);
            return "redirect:/pantry?error=" + message;
        }
    }

    /**
     *
     * @param ingredientId ingredient to update
     * @param quantity replacement quantity
     * @param quantityUnit replacement unit
     * @return
     */
    @PostMapping("/edit")
    public String editPantryItem(@RequestParam(name = "ingredientId") String ingredientId,
            @RequestParam(name = "quantity") String quantity,
            @RequestParam(name = "quantityUnit") String quantityUnit) {

        System.out.println("User is editing an ingredient in their pantry.");

        try {
            String userId = userService.getLoggedInUser().getUserId();
            if (pantryService.editPantryItem(userId, ingredientId, quantity, quantityUnit)) {
                return "redirect:/pantry";
            }
            String message = URLEncoder.encode("Pantry item was not found.",
                    StandardCharsets.UTF_8);
            return "redirect:/pantry?error=" + message;
        } catch (SQLException | IllegalArgumentException e) {
            String message = URLEncoder.encode("Could not update the pantry item. Please try again.",
                    StandardCharsets.UTF_8);
            return "redirect:/pantry?error=" + message;
        }
    }

    /**
     * @param ingredientId
     * @param quantity
     * @param quantityUnit
     * @return
     */
    @PostMapping("/remove")
    public String removePantryItem(@RequestParam(name = "ingredientId") String ingredientId,
            @RequestParam(name = "quantity") String quantity,
            @RequestParam(name = "quantityUnit") String quantityUnit) {

        System.out.println("User is removing a pantryItem from their pantry: ");

        try {
            String userId = userService.getLoggedInUser().getUserId();
            if (pantryService.removePantryItem(userId, ingredientId, quantity, quantityUnit)) {
                return "redirect:/pantry";
            }
            String message = URLEncoder.encode("Pantry item was not found.",
                    StandardCharsets.UTF_8);
            return "redirect:/pantry?error=" + message;
        } catch (SQLException e) {
            String message = URLEncoder.encode("Could not remove the pantry item. Please try again.",
                    StandardCharsets.UTF_8);
            return "redirect:/pantry?error=" + message;
        }
    }
}
