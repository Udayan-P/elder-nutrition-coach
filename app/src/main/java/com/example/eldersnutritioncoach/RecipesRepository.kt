package com.example.eldersnutritioncoach

/**
 * Static seed recipes used as local content for the UI.
 */
object RecipesRepository {
    val recipes: List<Recipe> = listOf(
        Recipe(
            id = "oatmeal_fruit",
            title = "Warm Oatmeal with Fruit",
            subtitle = "Comforting breakfast with fiber",
            tags = listOf("diabetic", "low_sodium", "vegetarian"),
            ingredients = listOf(
                "1/2 cup rolled oats",
                "1 cup milk or fortified plant milk",
                "1/2 cup sliced berries",
                "1 tablespoon chopped nuts",
                "Cinnamon to taste"
            ),
            steps = listOf(
                "Simmer oats with milk until soft.",
                "Stir in cinnamon.",
                "Top with berries and nuts."
            ),
            description = "A simple bowl of oatmeal that is filling and easy to digest."
        ),
        Recipe(
            id = "lentil_soup",
            title = "Gentle Lentil Soup",
            subtitle = "Easy stovetop soup",
            tags = listOf("low_sodium", "vegetarian"),
            ingredients = listOf(
                "1 cup dried lentils",
                "1 small onion, chopped",
                "2 carrots, sliced",
                "4 cups low sodium broth",
                "1 teaspoon olive oil"
            ),
            steps = listOf(
                "Saute onion and carrots in olive oil.",
                "Add lentils and broth.",
                "Simmer until lentils are tender."
            ),
            description = "Soft lentils and vegetables make a soothing, balanced meal."
        ),
        Recipe(
            id = "baked_salmon",
            title = "Baked Salmon and Veggies",
            subtitle = "Simple tray bake",
            tags = listOf("diabetic", "low_sodium"),
            ingredients = listOf(
                "1 salmon fillet",
                "1 cup broccoli florets",
                "1 cup sliced zucchini",
                "1 teaspoon olive oil",
                "Lemon wedge"
            ),
            steps = listOf(
                "Place salmon and vegetables on a baking sheet.",
                "Drizzle with olive oil.",
                "Bake at 400F until salmon flakes and veggies are tender."
            ),
            description = "One pan meal with lean protein and vegetables."
        ),
        Recipe(
            id = "chicken_veggie_bowl",
            title = "Chicken and Veggie Bowl",
            subtitle = "Balanced lunch bowl",
            tags = listOf("diabetic", "low_sodium"),
            ingredients = listOf(
                "1 cup cooked chicken, chopped",
                "1 cup cooked brown rice",
                "1 cup mixed vegetables",
                "1 teaspoon olive oil"
            ),
            steps = listOf(
                "Warm rice and vegetables.",
                "Add chicken on top.",
                "Drizzle with olive oil."
            ),
            description = "A gentle, filling bowl with protein, fiber, and color."
        ),
        Recipe(
            id = "veggie_omelet",
            title = "Vegetable Omelet",
            subtitle = "Quick and protein rich",
            tags = listOf("diabetic", "low_sodium", "vegetarian"),
            ingredients = listOf(
                "2 eggs",
                "1/4 cup chopped spinach",
                "1/4 cup diced tomatoes",
                "1 teaspoon olive oil"
            ),
            steps = listOf(
                "Whisk eggs and pour into a warm pan.",
                "Add vegetables on one side.",
                "Fold and cook until set."
            ),
            description = "A quick omelet with vegetables for a simple meal."
        ),
        Recipe(
            id = "yogurt_parfait",
            title = "Yogurt Parfait",
            subtitle = "No cook snack",
            tags = listOf("diabetic", "vegetarian"),
            ingredients = listOf(
                "1 cup plain yogurt",
                "1/2 cup sliced fruit",
                "2 tablespoons granola"
            ),
            steps = listOf(
                "Spoon yogurt into a bowl.",
                "Layer fruit and granola on top.",
                "Serve chilled."
            ),
            description = "A simple snack with protein and natural sweetness."
        )
    )

    fun getRecipeById(id: String): Recipe? = recipes.firstOrNull { it.id == id }
}
