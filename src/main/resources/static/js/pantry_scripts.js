window.toEditForm = function (event, editButton) {
    event.preventDefault();

    var item = editButton.closest(".item-framed");
    var quantityDisplay = item && item.querySelector(".pantry-quantity");
    var removeButton = item && item.querySelector(".pantry-remove-button");

    if (!item || !quantityDisplay || !removeButton) {
        console.error("Could not find the pantry item controls to edit.");
        return;
    }

    var form = document.createElement("form");
    form.className = "pantry-edit-form";
    form.method = "post";
    form.action = "/pantry/edit";

    var quantityInput = document.createElement("input");
    quantityInput.type = "number";
    quantityInput.name = "quantity";
    quantityInput.step = "any";
    quantityInput.min = "0";
    quantityInput.required = true;
    quantityInput.value = item.dataset.quantity;
    quantityInput.setAttribute("aria-label", "Quantity");

    var unitInput = document.createElement("input");
    unitInput.type = "text";
    unitInput.name = "quantityUnit";
    unitInput.required = true;
    unitInput.value = item.dataset.quantityUnit;
    unitInput.setAttribute("aria-label", "Quantity unit");

    [
        ["userId", item.dataset.userId],
        ["ingredientId", item.dataset.ingredientId]
    ].forEach(function (parameter) {
        var hiddenInput = document.createElement("input");
        hiddenInput.type = "hidden";
        hiddenInput.name = parameter[0];
        hiddenInput.value = parameter[1];
        form.appendChild(hiddenInput);
    });

    form.appendChild(quantityInput);
    form.appendChild(unitInput);
    editButton.type = "submit";
    editButton.textContent = "Save";
    editButton.removeAttribute("onclick");
    editButton.classList.add("pantry-edit-button");
    form.appendChild(editButton);

    quantityDisplay.replaceWith(form);
    removeButton.setAttribute("onclick", "cancelEdit(this)");
};

window.cancelEdit = function (cancelButton) {
    var item = cancelButton.closest(".item-framed");
    var form = item && item.querySelector(".pantry-edit-form");
    var editButton = form && form.querySelector(".pantry-edit-button");

    if (!item || !form || !editButton) {
        console.error("Could not find the pantry edit form to cancel.");
        return;
    }

    var quantityDisplay = document.createElement("span");
    quantityDisplay.className = "pantry-quantity";
    quantityDisplay.textContent = " " + item.dataset.quantity + " " + item.dataset.quantityUnit + " ";
    form.replaceWith(quantityDisplay);

    editButton.type = "button";
    editButton.textContent = "Edit";
    editButton.setAttribute("onclick", "toEditForm(event, this)");
    quantityDisplay.insertAdjacentElement("afterend", editButton);
    cancelButton.setAttribute("onclick", "removeItem(this)");
};

window.removeItem = function (removeButton) {
    var item = removeButton.closest(".item-framed");
    if (!item) {
        console.error("Could not find the pantry item to remove.");
        return;
    }

    var parameters = new URLSearchParams({
        userId: item.dataset.userId,
        ingredientId: item.dataset.ingredientId,
        ingredientName: item.dataset.ingredientName,
        quantity: item.dataset.quantity,
        quantityUnit: item.dataset.quantityUnit
    });

    fetch("/pantry/remove", {
        method: "POST",
        headers: {
            "Content-Type": "application/x-www-form-urlencoded;charset=UTF-8"
        },
        body: parameters.toString()
    }).then(function (response) {
        if (!response.ok) {
            throw new Error("Pantry removal failed with status " + response.status);
        }
        location.reload();
    }).catch(function (error) {
        console.error("Could not remove pantry item.", error);
    });
};