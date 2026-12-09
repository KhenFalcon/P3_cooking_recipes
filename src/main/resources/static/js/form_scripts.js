// Adds a new ingredient entry to the "new recipe" ingredient list
window.addIngredient = function () {
    var firstIngredient = document.querySelector(".ingredient-input");
    var addButton = document.querySelector(".ingredient-button");

    if (!firstIngredient || !addButton) {
        console.error("Could not find the ingredient row or add button.");
        return;
    }

    var newIngredient = firstIngredient.cloneNode(true);
    newIngredient.querySelectorAll("input").forEach(function(input) {
        input.value = "";
    });

    firstIngredient.parentElement.insertBefore(newIngredient, addButton);
}

// Removes the most recent (bottom) ingredient from the "new recipe" ingredient list
window.removeIngredient = function () {
    var ingredients = document.querySelectorAll(".ingredient-input");
    var ingredient = ingredients[ingredients.length - 1];
    var removeButton = document.querySelector(".ingredient-button");

    if (ingredients.length == 1) {
        alert("You must have at least one ingredient.");
        return;
    }

    if (!ingredient || !removeButton) {
        console.error("Could not find the ingredient row or remove button.");
        return;
    }

    ingredient.parentElement.removeChild(ingredient);
}