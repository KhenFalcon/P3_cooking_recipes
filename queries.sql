--- Bookmark Service Queries ----------------------------------------------------------------------
--- Location: BookmarkServices.getRecipes()
--- Webpage: http://localhost:8081/bookmarks
--- Description: Gets the posts that are bookmarked by a specific userId
--- Obtains the recipes followed by the correspodning ingredients .
SELECT r.recipeId, r.postDate, r.userId, r.title, r.directions, r.link, r.source, r.ner FROM bookmarks b JOIN recipes r ON r.recipeId = b.recipeId WHERE b.userId = ? ORDER BY r.postDate DESC, r.recipeId DESC
SELECT ri.recipeId, i.ingredientName, ri.quantity, ri.quantityUnit FROM bookmarks b JOIN recipeIngredients ri ON ri.recipeId = b.recipeId JOIN ingredients i ON i.ingredientId = ri.ingredientId WHERE b.userId = ? ORDER BY ri.recipeId, i.ingredientName

-- Location: BookmarkServices.isBookmarked()
--- Webpage: http://localhost:8081/, http://localhost:8081/bookmarks 
--- Description: Checks if a post is bookmarked by a specific user
SELECT * FROM bookmarks WHERE userId = ? AND recipeId = ?

--- Location: BookmarkServices.addBookmark()
--- Webpage: http://localhost:8081/,  http://localhost:8081/bookmarks 
--- Description: Adds a new entry to bookmarks so the above query will return true (a non-empty relation)
INSERT IGNORE INTO bookmarks (userId, recipeId) VALUES (?, ?);

--- Location: BookmarkServices.removeBookmark()
--- Webpage: http://localhost:8081/, http://localhost:8081/bookmarks  
--- Description: Undos the above query
DELETE FROM bookmarks WHERE userId = ? AND recipeId = ?;

--- User Service Queries ---------------------------------------------------------------------------
--- Location: UserService.authenticate()
--- Webpage: http://localhost:8081/login
--- Description: Finds the account associated with a username to authenticate the user.
SELECT * FROM users WHERE username = ?;

--- Location: UserService.registerUser()
--- Webpage: http://localhost:8081/register
--- Description: Adds a new user account.
INSERT INTO users (username, password, firstName, lastName) VALUES (?, ?, ?, ?);

--- Location: UserService.getUser()
--- Webpage: User details used by posts, comments, and profile pages
--- Description: Gets a user by their userId.
SELECT * FROM users WHERE userId = ?;

--- Recipe Service Queries ------------------------------------------------------------------------
--- Location: RecipeService.getHomeRecipes()
--- Webpage: http://localhost:8081/?page=1
--- Description: Gets most recent recipes posted on the Homepage. 
SELECT r.recipeId, r.postDate, r.userId, u.firstName, u.lastName, r.title, r.directions,
       r.link, r.source, r.ner,
       EXISTS (
           SELECT 1 FROM bookmarks b
           WHERE b.userId = ? AND b.recipeId = r.recipeId
       ) AS isBookmarked
FROM recipes r
JOIN users u ON u.userId = r.userId
ORDER BY r.postDate DESC, r.recipeId DESC
LIMIT ? OFFSET ?;

-- Location: RecipeService.getRecipesByUser()
-- Webpage: /profile and /profile/{userId}
-- Description: Gets every recipe posted by one author, newest first.
SELECT r.recipeId, r.postDate, r.userId, u.firstName, u.lastName, r.title, r.directions,
       r.link, r.source, r.ner,
       EXISTS (
           SELECT 1 FROM bookmarks b
           WHERE b.userId = ? AND b.recipeId = r.recipeId
       ) AS isBookmarked
FROM recipes r
JOIN users u ON u.userId = r.userId
WHERE r.userId = ?
ORDER BY r.postDate DESC, r.recipeId DESC;

-- Location: RecipeService.loadIngredients()
-- Webpage: /, /bookmarks, /profile/{userId}, /aisearch
-- Description: Loads the ingredients (with amounts) for the recipes being displayed.
--              One ? per recipe on the page.
SELECT ri.recipeId, i.ingredientName, ri.quantity, ri.quantityUnit
FROM recipeIngredients ri
JOIN ingredients i ON i.ingredientId = ri.ingredientId
WHERE ri.recipeId IN (?, ?, ?)
ORDER BY ri.recipeId, i.ingredientName;

--- Location: RecipeService.createRecipe()
--- Webpage: http://localhost:8081/p-recipe 
--- Description: Inserts a new recipe. 
INSERT INTO recipes (postDate, userId, title, directions, link, source, ner) VALUES (?, ?, ?, ?, ?, ?, ?);

--- Location: RecipeService.createRecipe()
--- Webpage: http://localhost:8081/p-recipe 
--- Description: Selects an ingredient.
SELECT ingredientId, ingredientName FROM ingredients;

--- Location: RecipeService.createRecipe()
--- Webpage: http://localhost:8081/p-recipe
--- Description: Adds a new ingredient. 
INSERT INTO ingredients (ingredientName) VALUES (?);

--- Location: RecipeService.createRecipe()
--- Webpage:  http://localhost:8081/p-recipe 
--- Description: Connects the recipe with corresponding ingredients recipe needs. 
SELECT r.recipeId, r.postDate, r.userId, u.firstName, u.lastName, r.title, r.directions,
       r.link, r.source, r.ner
FROM bookmarks b
JOIN recipes r ON r.recipeId = b.recipeId
JOIN users u ON u.userId = r.userId
WHERE b.userId = ?
ORDER BY r.postDate DESC, r.recipeId DESC;

--- Location: RecipeService.loadIngredients()
--- Webpage: http://localhost:8081/, http://localhost:8081/bookmarks, http://localhost:8081/pantry
--- Description: Loads the ingredients needed based on the recipe.         
SELECT ri.recipeId, i.ingredientName, ri.quantity, ri.quantityUnit
                FROM recipeIngredients ri
                JOIN ingredients i ON i.ingredientId = ri.ingredientId
                WHERE ri.recipeId IN (""" + placeholders + """
                )
                ORDER BY ri.recipeId, i.ingredientName


---- Pantry Service Queries --------------------------------------------------------

-- Location: PantryService.getPantry()
-- Webpage: /pantry
-- Description: Lists the ingredients in a user's pantry, alphabetically.
SELECT p.userId, p.ingredientId, i.ingredientName, p.quantity, p.quantityUnit
FROM pantryItems p
JOIN ingredients i ON i.ingredientId = p.ingredientId
WHERE p.userId = ?
ORDER BY i.ingredientName;

-- Location: PantryService.toPantryItem()
-- Webpage: /pantry (Add to Pantry, posts to /pantry/add)
-- Description: Looks up an ingredient by name.
SELECT ingredientId FROM ingredients WHERE ingredientName = ? LIMIT 1;

-- Location: PantryService.insertIngredient()
-- Webpage: /pantry (Add to Pantry)
-- Description: Creates the ingredient if the lookup above found nothing.
INSERT INTO ingredients (ingredientName) VALUES (?);

-- Location: PantryService.addIngredients()
-- Webpage: /pantry (Add to Pantry, posts to /pantry/add)
-- Description: Adds an ingredient to the pantry, or updates its amount if already there.
INSERT INTO pantryItems (userId, ingredientId, quantity, quantityUnit)
VALUES (?, ?, ?, ?)
ON DUPLICATE KEY UPDATE
    quantity = VALUES(quantity),
    quantityUnit = VALUES(quantityUnit);

-- Location: PantryService.editPantryItem()
-- Webpage: /pantry (Edit button, posts to /pantry/edit)
-- Description: Changes the quantity and unit of one pantry item.
UPDATE pantryItems
SET quantity = ?, quantityUnit = ?
WHERE userId = ? AND ingredientId = ?;

-- Location: PantryService.removePantryItem()
-- Webpage: /pantry (X button, posts to /pantry/remove)
-- Description: Removes an ingredient from the pantry.
DELETE FROM pantryItems WHERE userId = ? AND ingredientId = ?;


--- Initialization of Data Queries ------------------------------------------------------------------
--- Note that these queries do NOT directly modify the web application 
--- They are used to ensure data from csv populates successfully within database

--- Used to record an attempt or mark as in-progress/failed
UPDATE importSuccess SET importAttempts = importAttempts + 1, successful = FALSE, lastAttemptTime = CURRENT_TIMESTAMP WHERE importId = 1

--- Mark the import as successful
UPDATE importSuccess SET successful = TRUE, successAttempt = ?, successAttemptTime = CURRENT_TIMESTAMP WHERE importId = 1 AND importAttempts = ?

--- Reads import attempt 
SELECT importId, successful, importAttempts, successAttempt, lastAttemptTime, successAttemptTime FROM importSuccess WHERE importId = 1

--- inserting users into the database 
--- webpage: http://localhost:8081/register 
--- Description: Not used. An example of what new users would look like
insert into user (username, password, firstName, lastName) values ("mmm05", "rando543", "Mia", "Martinez Martinez")
insert into user (username, password, firstName, lastName) values ("mellybelly", "twin1isgreat" , "Melanie", "Martinez")
insert into user (username, password, firstName, lastName) values ("booby07", "foodlover", "Bob", "Smith")
insert into user (username, password, firstName, lastName) values ("chayo76", "lovemom", "Maria", "Lopez")
insert into user (username, password, firstName, lastName) values ("juanwill", "trucklover" , "Juan", "Williams")
