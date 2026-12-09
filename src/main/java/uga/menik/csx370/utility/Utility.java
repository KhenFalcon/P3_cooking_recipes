package uga.menik.csx370.utility;

import java.util.ArrayList;
import java.util.List;

import uga.menik.csx370.models.Comment;
import uga.menik.csx370.models.ExpandedPost;
import uga.menik.csx370.models.FollowableUser;
import uga.menik.csx370.models.PantryItem;
import uga.menik.csx370.models.Post;
import uga.menik.csx370.models.Recipe;
import uga.menik.csx370.models.User;

public class Utility {

    public static List<Recipe> createSampleRecipes() {
        List<Recipe> sampleRecipes = new ArrayList<>();

        List<String> sampleIngredients = new ArrayList<>();
        sampleIngredients.add("3 apples");
        sampleIngredients.add("2 oranges");
        sampleIngredients.add("1 banana");

        List<String> sampleDirections = new ArrayList<>();
        sampleDirections.add("Step 1");
        sampleDirections.add("Step 2");
        sampleDirections.add("Step 3");

        sampleRecipes.add(new Recipe(1, null, 1, "test title 1", sampleIngredients, sampleDirections, null, null, null));
        sampleRecipes.add(new Recipe(2, null, 2, "test title 2", sampleIngredients, sampleDirections, null, null, null));
        sampleRecipes.add(new Recipe(3, null, 3, "test title 3", sampleIngredients, sampleDirections, null, null, null));
        
        return sampleRecipes;
    }

    public static List<PantryItem> createSamplePantryItems(int userId) {
        List<PantryItem> samplePantryItems = new ArrayList<>();
        samplePantryItems.add(new PantryItem(userId, 1, "All-purpose flour", 2.0f, "cups"));
        samplePantryItems.add(new PantryItem(userId, 2, "Granulated sugar", 1.0f, "cup"));
        samplePantryItems.add(new PantryItem(userId, 3, "Olive oil", 0.5f, "cup"));
        samplePantryItems.add(new PantryItem(userId, 4, "Eggs", 6.0f, "whole"));
        samplePantryItems.add(new PantryItem(userId, 5, "Salt", 0.25f, "tsp"));
        return samplePantryItems;
    }

    public static List<FollowableUser> createSampleFollowableUserList() {
        List<FollowableUser> followableUsers = new ArrayList<>();
        followableUsers.add(new FollowableUser("1", "Anakin", "Skywalker",
                true, "Mar 07, 2026, 10:54 PM"));
        followableUsers.add(new FollowableUser("2", "Luke", "Skywalker",
                false, "Mar 05, 2026, 11:00 AM"));
        followableUsers.add(new FollowableUser("3", "Leah", "Organa",
                true, "Mar 06, 2026, 09:30 AM"));
        followableUsers.add(new FollowableUser("4", "Darth", "Vader",
                false, "Mar 02, 2026, 08:15 PM"));
        return followableUsers;
    }

    public static List<Post> createSamplePostsListWithoutComments() {
        User user1 = new User("1", "John", "Doe");
        User user2 = new User("2", "Jane", "Doe");
        User user3 = new User("3", "Alice", "Smith");
        User user4 = new User("4", "Bob", "Brown");
        User user5 = new User("5", "Charlie", "Green");
        List<Post> postsWithoutComments = new ArrayList<>();
        postsWithoutComments.add(new Post("1", "Exploring Spring Boot features",
                "Mar 07, 2026, 10:54 PM", user1, 10, 4, false, false));
        postsWithoutComments.add(new Post("2", "Introduction to Microservices",
                "Mar 08, 2026, 11:00 AM", user2, 15, 6, true, true));
        postsWithoutComments.add(new Post("3", "Basics of Reactive Programming",
                "Mar 09, 2026, 09:30 AM", user3, 20, 3, true, false));
        return postsWithoutComments;
    }

    public static List<ExpandedPost> createSampleExpandedPostWithComments() {
        User user1 = new User("1", "John", "Doe");
        User user2 = new User("2", "Jane", "Doe");
        User user3 = new User("3", "Alice", "Smith");
        User user4 = new User("4", "Bob", "Brown");
        User user5 = new User("5", "Charlie", "Green");
        List<Comment> commentsForPost = new ArrayList<>();

        commentsForPost.add(new Comment("1", "Great insights, thanks for sharing!", 
            "Mar 07, 2026, 10:54 PM", user2));
        commentsForPost.add(new Comment("2", "I'm looking forward to trying this out.", 
            "Mar 08, 2026, 11:00 AM", user4));
        commentsForPost.add(new Comment("3", "Can you provide more examples in your next post?", 
            "Mar 09, 2026, 09:30 AM", user5));
        ExpandedPost postWithComments = new ExpandedPost("4", "Advanced Techniques " + 
            "in Spring Security", "Mar 10, 2026, 08:15 PM", user1, 25, 
            commentsForPost.size(), false, true, commentsForPost);
        return List.of(postWithComments);
    }

}
