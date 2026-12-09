# P3_cooking_recipes (Group 25)
This project is meant to simulate an archive web application, where users can view recorded cooking recipes as well add to it with their own personal recipes. The purpose of this project is to build and manage a large database for a full-stack application, and understand how it is meant to be used. The original project structure is provided by Prof. Sami Menik at the University of Georgia.

## Group 25 Members 
- Mia Martinez
- Amy Vu
- Joshua Mark
- Sasha Park
- Adiva Parisa

## Contributions
**Provided Code:**
- The original framework of this project was directly copied from Project 2 (and therefore is either sourced by our own past work or from Professor Sami Menik)
- All copyright notes made by and for Sami Menik has been maintained in all sections of his code that we have used.
- The login, registration, and user logic and code was barely changed from Prof. Menik's original work.
- For personal group contributions (below): "Developed" refers to that contributor to have heavily modified or added to that file or section of code, but was not the original author of it. In the majority of cases the original author will be Sami Menik; in some other cases it will be a different member of Group 25.  

**Mia Martinez:**
- Created `queries.sql`
- Created `prelim.txt`, `datasource.txt`, and `db_design.pdf`
- Managed Group-Contribution Form

**Amy Vu:**
- Created new recipe controller and service
- Developed bookmark controller and service
- Developed home page controller and service
- Implemented recipe stringify and parse methods
- Contributed to front-end code
- Created database indexing and created `perf.txt`

**Joshua Mark:**
- Created github and markdown files
- Created startup (`windows-start.bat` and `unix-start.sh`) files
- Created `ddl.sql`, `data.sql,`, and `dataset.csv`
- Created `security.txt`
- Created the logic to automatically import the "starting data" from `dataset.csv` into docker
- Created PantryItem, Recipe, and ImportAttempt models
- Developed home page (front-end)
- Created new recipe page (front-end)
- Created pantry page (both front-end and back-end)
- Created various fragments used in other pages (front-end)
- Contributed to utility classes and temporary/starter controller code

**Sasha Park:**
- Came up with cooking/recipe ideas during the group discussion
- Covered Pantry page and compiling process demo videos
- Checked group members' video contents
- Combined each groups video segments into the final demo video

**Adiva Parisa:**
- Developed the AI-powered recipe search feature.
- Created the AI search controller, query interpretation service, and recipe matching service.
- Integrated Qwen2.5 and llama.cpp using Docker to support natural-language recipe searches.
- Developed the AI Search user interface and integrated existing recipe display components.
- Implemented keyword-based fallback functionality when the AI service is unavailable.
- Tested the AI search feature and its integration with the existing application.

## How to Use:
- Make sure Docker is running, and has a proper x370 container running.
- Start the webapp. This can be done by running the appropriate `.bat` (windows) or `.sh` (linux) file.
    - If the running the appropriate start file does not work, try opening the file in a text-editor (or IDE) and copy-pasting the command directly into Powershell (this has been a re-occuring problem).  
### AI Search Setup

The AI Search feature uses Qwen2.5 through llama.cpp and runs locally using Docker.

1. For the first-time setup, run:
   docker run --name recipe-ai -p 127.0.0.1:8090:8090 ghcr.io/ggml-org/llama.cpp:server -hf Qwen/Qwen2.5-1.5B-Instruct-GGUF:Q4_K_M --host 0.0.0.0 --port 8090 --alias recipe-ai

2. For future startups, simply run:
   docker start recipe-ai

3. Once the model is loaded, start the web application normally and navigate to the AI Search page.

No API key is required. If the AI server is not running, the application will use regular keyword-based search instead.

## Database Credentials:
### JDBC Connection
- Database Name: csx370_recipes_db
- Database Username: root
- Database Password: mysqlpass
### Demo Video User Credentials
- Joshua Mark: (username) "j. doe", (password) "1234"
- Mia Martinez Martinez: (username) "mmm05", (password) "lovesickBPmimi27-"
- Amy Vu: (username) "amyvu", (password) "password"
- Sasha Park: (username) "sasha1234", (password) "Sasha0818*"
- Adiva Parisa: (username) "arainbowg", (password) "Wicked1993"

## Some Other Notes:
1) This project uses a local copy of the dataset ["RecipeNLG (cooking recipes dataset)" from kaggle.com](https://www.kaggle.com/datasets/paultimothymooney/recipenlg), HOWEVER, this local copy has been greatly reduced. 
<br> The original dataset contains several million recipes (over 2 GB of raw data) and storing/managing a dataset of that size prior to it being uploaded into your docker container is not at all logical (and is frankly beyond the scope of this assignment). 
<br> Therefore, we have reduced the original dataset to a local copy of 1,500 entries (recipes) (roughly 1 MB or 0.05% of the original size) and this will be used to populate the web-app with "starting data"
2) Also on the topic of the starting dataset, in `database_setup.sql` there is a seperate recipe table that only stores a hashcode of each recipe (this can be thought of as something similar to a checksum for each recipe). This is used in combination with `RecipeDatasetImporter.java` as part of the process of loading the starting data into your docker container. 
<br> In essence, both `database_setup.sql` and `RecipeDatasetImporter.java` will be ran on each app-startup and will ensure that your docker container is not missing the database or any of the tables. `RecipeDatasetImporter.java` will then try to load the recipes from `dataset.csv` into your docker container (into the "recipe" table) and will refer to the hashcodes in "recipeHashes" table to avoid adding duplicates.
3) Finally, in a similar way manner of the "recipeHashes" table, there is another table called "importSuccess" that has a single row with a boolean, a version code, and a timestamp. This represents whether or not (and when) `RecipeDatasetImporter.java` has been ran in its entirety successfully (i.e. `dataset.csv` has been fully loaded into docker). This is used as a bigger shortcut in the web-app's startups after its first so the entire importting process can be skipped. 

## Known Shortcomings:
1) This project assumes that `dataset.csv` will remain unchanged.
2) This project makes no attempt to evaluate the SQL tables. If it is missing, it will be added, but if a table has incorrect features or rows, this project will not check for or correct it.
3) The AI Search feature allows users to search for recipes using natural-language descriptions. However, the language model may not accurately interpret more complex requests, such as specific dietary restrictions or ingredient exclusions. The search also falls back to regular keyword matching if the AI model is unavailable.
4) Originally, the home page was meant to show recipes the user can currently cook with the ingredients in their pantry (hence, why we have a pantry page). Sadly, this was not done in time, and so right now it only shows the most recent recipes that were posted.

## Third-Party Libraries
- **Spring Boot 3.1.4 / Spring Framework** — application startup and web framework. The project uses:
  - `spring-boot-starter-web` for Spring MVC controllers and the embedded web server.
  - `spring-boot-starter-mustache` for server-rendered Mustache templates.
  - `spring-boot-starter-jdbc` for JDBC and database access (explicitly versioned 3.2.3 in `pom.xml`).
- **Spring Security Crypto** — `BCryptPasswordEncoder` for password hashing; its version is managed by Spring Boot.
- **MySQL Connector/J 8.0.33** — JDBC driver for MySQL.
- **Apache Commons CSV 1.11.0** — parsing the recipe dataset CSV.
- **Jackson Databind** — reading and writing recipe JSON data; brought in transitively by the Spring Boot web starter.
- **Font Awesome 5.15.3** — icon stylesheet loaded from cdnjs in the page header.
- **JUnit 3.8.1** — test dependency.
- **Qwen2.5-1.5B-Instruct (Q4_K_M)** — local language model used to interpret natural-language recipe searches and extract relevant keywords.
- **llama.cpp** — runs the language model locally through a Docker container and provides an HTTP endpoint for AI inference.
- **Java HTTP Client (`java.net.http`)** — built-in Java library used to communicate with the local AI server.
- **Docker** — used to run both the MySQL database and the local AI server.
