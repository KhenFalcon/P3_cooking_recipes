package uga.menik.csx370.controllers;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import uga.menik.csx370.models.PantryItem;
import uga.menik.csx370.services.UserService;
import uga.menik.csx370.utility.Utility;

@Controller
@RequestMapping("/pantry")
public class PantryController {
    
    private final UserService userService;

    @Autowired
    public PantryController(UserService userService) {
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
        System.out.println("User is attempting to view pantry of the logged in user.");
        return pantryOfSpecificUser(userService.getLoggedInUser().getUserId());
    }
    
    @GetMapping("/{userId}")
    public ModelAndView pantryOfSpecificUser(@PathVariable("userId") String userId) {
        System.out.println("User is attempting to view profile: " + userId);
        
        // See notes on ModelAndView in BookmarksController.java.
        ModelAndView mv = new ModelAndView("pantry_page");


        List<PantryItem> pantryItems = Utility.createSamplePantryItems(Integer.parseInt(userId));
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
}
