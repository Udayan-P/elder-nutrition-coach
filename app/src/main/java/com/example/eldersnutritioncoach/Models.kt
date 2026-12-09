package com.example.eldersnutritioncoach

// Local UI models used for in-app state and persistence.
data class Recipe(
    val id: String,
    val title: String,
    val subtitle: String,
    val tags: List<String>,
    val ingredients: List<String>,
    val steps: List<String>,
    val description: String
)

data class GroceryItem(
    val id: String,
    val name: String,
    val isChecked: Boolean
)
