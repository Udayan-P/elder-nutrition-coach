package com.example.eldersnutritioncoach

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.eldersnutritioncoach.databinding.FragmentRecipeDetailBinding
import com.example.eldersnutritioncoach.network.NetworkModule
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

/**
 * Detail view for a single recipe, including ingredients and steps.
 */
class RecipeDetailFragment : Fragment() {
    private var _binding: FragmentRecipeDetailBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRecipeDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.backButton.setOnClickListener {
            findNavController().navigateUp()
        }
        val recipeId = arguments?.getString("recipe_id") ?: return
        if (recipeId.startsWith("local_")) {
            loadLocalRecipe(recipeId)
        } else {
            loadRecipe(recipeId)
        }
    }

    private fun loadLocalRecipe(recipeId: String) {
        val prefs = Prefs(requireContext())
        val recipe = prefs.getGeneratedRecipes().firstOrNull { it.id == recipeId }
        if (recipe == null) {
            binding.recipeError.text =
                "Recipe details are not available right now. Please try again later."
            binding.recipeError.visibility = View.VISIBLE
            return
        }

        binding.recipeTitle.text = recipe.title
        prefs.setLastViewedRecipe(recipe.id, recipe.title)
        binding.recipeDescription.text = recipe.notes
            ?: "Ready in ${recipe.time_minutes} minutes. Serves ${recipe.servings}."

        binding.ingredientsContainer.removeAllViews()
        recipe.ingredients.forEach { ingredient ->
            val textView = LayoutInflater.from(requireContext())
                .inflate(
                    R.layout.item_bullet_text,
                    binding.ingredientsContainer,
                    false
                ) as TextView
            textView.text = "- $ingredient"
            binding.ingredientsContainer.addView(textView)
        }

        binding.stepsContainer.removeAllViews()
        recipe.steps.forEachIndexed { index, step ->
            val textView = LayoutInflater.from(requireContext())
                .inflate(R.layout.item_bullet_text, binding.stepsContainer, false) as TextView
            textView.text = "${index + 1}. $step"
            binding.stepsContainer.addView(textView)
        }

        // Confirm before copying all ingredients into the grocery list.
        binding.addToGroceryButton.setOnClickListener {
            Snackbar.make(binding.root, R.string.confirm_add_ingredients, Snackbar.LENGTH_LONG)
                .setAction(R.string.confirm_add) {
                    val current = prefs.getGroceryItems()
                    val existing = current.map { it.name.lowercase() }.toMutableSet()
                    var changed = false
                    recipe.ingredients.forEach { ingredient ->
                        if (!existing.contains(ingredient.lowercase())) {
                            current.add(
                                GroceryItem(
                                    id = System.currentTimeMillis().toString() +
                                        ingredient.hashCode(),
                                    name = ingredient,
                                    isChecked = false
                                )
                            )
                            changed = true
                        }
                    }
                    if (changed) {
                        prefs.saveGroceryItems(current)
                    }
                    Snackbar.make(
                        binding.root,
                        "Ingredients added to your grocery list",
                        Snackbar.LENGTH_SHORT
                    ).show()
                }
                .show()
        }
    }

    private fun loadRecipe(recipeId: String) {
        binding.recipeError.visibility = View.GONE
        binding.recipeProgress.visibility = View.VISIBLE

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val prefs = Prefs(requireContext())
                val recipe = NetworkModule.api.getRecipe(recipeId)
                binding.recipeTitle.text = recipe.title
                prefs.setLastViewedRecipe(recipe.id, recipe.title)
                binding.recipeDescription.text = recipe.notes
                    ?: "Ready in ${recipe.time_minutes} minutes. Serves ${recipe.servings}."

                binding.ingredientsContainer.removeAllViews()
                recipe.ingredients.forEach { ingredient ->
                    val textView = LayoutInflater.from(requireContext())
                        .inflate(
                            R.layout.item_bullet_text,
                            binding.ingredientsContainer,
                            false
                        ) as TextView
                    textView.text = "- $ingredient"
                    binding.ingredientsContainer.addView(textView)
                }

                binding.stepsContainer.removeAllViews()
                recipe.steps.forEachIndexed { index, step ->
                    val textView = LayoutInflater.from(requireContext())
                        .inflate(R.layout.item_bullet_text, binding.stepsContainer, false) as TextView
                    textView.text = "${index + 1}. $step"
                    binding.stepsContainer.addView(textView)
                }

                binding.addToGroceryButton.setOnClickListener {
                    Snackbar.make(binding.root, R.string.confirm_add_ingredients, Snackbar.LENGTH_LONG)
                        .setAction(R.string.confirm_add) {
                            val current = prefs.getGroceryItems()
                            val existing = current.map { it.name.lowercase() }.toMutableSet()
                            var changed = false
                            recipe.ingredients.forEach { ingredient ->
                                if (!existing.contains(ingredient.lowercase())) {
                                    current.add(
                                        GroceryItem(
                                            id = System.currentTimeMillis().toString() +
                                                ingredient.hashCode(),
                                            name = ingredient,
                                            isChecked = false
                                        )
                                    )
                                    changed = true
                                }
                            }
                            if (changed) {
                                prefs.saveGroceryItems(current)
                            }
                            Snackbar.make(
                                binding.root,
                                "Ingredients added to your grocery list",
                                Snackbar.LENGTH_SHORT
                            ).show()
                        }
                        .show()
                }
            } catch (e: Exception) {
                binding.recipeError.text =
                    "Recipe details are not available right now. Please try again later."
                binding.recipeError.visibility = View.VISIBLE
            } finally {
                binding.recipeProgress.visibility = View.GONE
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
