-- Create the database.
CREATE DATABASE IF NOT EXISTS csx370_recipes_db;

-- Use the created database.
USE csx370_recipes_db;

-- Create the users table.
CREATE TABLE IF NOT EXISTS users (
    userId INT AUTO_INCREMENT,
    username VARCHAR(255) NOT NULL,
    password VARCHAR(255) NOT NULL,
    firstName VARCHAR(255) NOT NULL,
    lastName VARCHAR(255) NOT NULL,

    PRIMARY KEY (userId),
    UNIQUE (username),
    CONSTRAINT userName_min_length CHECK (CHAR_LENGTH(TRIM(userName)) >= 2),
    CONSTRAINT firstName_min_length CHECK (CHAR_LENGTH(TRIM(firstName)) >= 2),
    CONSTRAINT lastName_min_length CHECK (CHAR_LENGTH(TRIM(lastName)) >= 2)
);

-- Create the recipes tables.
CREATE TABLE IF NOT EXISTS recipes (
    recipeId INT AUTO_INCREMENT,
    postDate DATETIME NOT NULL,
    userId INT NOT NULL, -- user that posted the recipe. kraggle = 10001
    title CHAR(255) NOT NULL,
    directions TEXT NOT NULL, -- JSON list
    link CHAR(255),
    source CHAR(255),
    ner TEXT, -- JSON list

    PRIMARY KEY (recipeId),
    FOREIGN KEY (userId) REFERENCES users(userId),
    INDEX idx_recipes_post_date (postDate, recipeId),
    INDEX idx_recipes_user_post_date (userId, postDate, recipeId)
);

-- This is used as a fingerprint/checksum check for partial uploads and avoiding duplicates
CREATE TABLE IF NOT EXISTS recipeHashes (
    recipeId INT NOT NULL,
    datasetHash CHAR(64) NOT NULL,

    PRIMARY KEY (recipeId),
    UNIQUE KEY uq_recipes_dataset_hash (datasetHash),
    FOREIGN KEY (recipeId) REFERENCES recipes(recipeId)
);

-- This is used as an overall completion check of uploading dataset.csv.
-- There should only be one row
CREATE TABLE IF NOT EXISTS importSuccess (
    importId TINYINT NOT NULL, -- only needed for BCNF even though there is only 1 row
    successful BOOLEAN NOT NULL DEFAULT FALSE,
    importAttempts INT NOT NULL DEFAULT 0,
    successAttempt INT,
    lastAttemptTime DATETIME,
    successAttemptTime DATETIME,

    PRIMARY KEY (importId),
    CONSTRAINT import_success_singleton CHECK (importId = 1),
    CONSTRAINT import_success_state CHECK (
        (successAttempt IS NULL AND successAttemptTime IS NULL)
        OR ( successAttempt IS NOT NULL
            AND successAttemptTime IS NOT NULL
            AND successAttempt > 0
            AND successAttempt <= importAttempts
        )
    ),
    CONSTRAINT import_success_latest_attempt CHECK (
        successful = FALSE OR successAttempt = importAttempts
    )
);
INSERT INTO importSuccess (importId, successful, importAttempts)
    SELECT 1, FALSE, 0
    WHERE NOT EXISTS (
        SELECT 1 FROM importSuccess WHERE importId = 1
    );

-- Create bookmarks table.
CREATE TABLE IF NOT EXISTS bookmarks ( 
    userId INT, 
    recipeId INT, 

    PRIMARY KEY (userId, recipeId), 
    FOREIGN KEY (userId) REFERENCES users(userId), 
    FOREIGN KEY (recipeId) REFERENCES recipes(recipeId) 
);

-- Create Ingredients table.
-- ("onion", "Onions", and "diced onions" should all have the same ingredientId)
CREATE TABLE IF NOT EXISTS ingredients (
    ingredientId INT AUTO_INCREMENT,
    ingredientName CHAR(255) NOT NULL,

    PRIMARY KEY (ingredientId)
);

-- Create pantryItems table
CREATE TABLE IF NOT EXISTS pantryItems (
    userId INT,
    ingredientId INT,
    quantity FLOAT,
    quantityUnit CHAR(255),

    PRIMARY KEY (userId, ingredientId),
    FOREIGN KEY (userId) REFERENCES users(userId),
    FOREIGN KEY (ingredientId) REFERENCES ingredients(ingredientId)
);

-- Create recipeIngredients table
CREATE TABLE IF NOT EXISTS recipeIngredients (
    recipeId INT,
    ingredientId INT,
    quantity FLOAT,
    quantityUnit CHAR(255),

    PRIMARY KEY (recipeId, ingredientId),
    FOREIGN KEY (recipeId) REFERENCES recipes(recipeId),
    FOREIGN KEY (ingredientId) REFERENCES ingredients(ingredientId)
);