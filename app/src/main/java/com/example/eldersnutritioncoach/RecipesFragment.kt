package com.example.eldersnutritioncoach

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.addTextChangedListener
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.eldersnutritioncoach.databinding.FragmentRecipesBinding
import com.example.eldersnutritioncoach.network.NetworkModule
import com.example.eldersnutritioncoach.network.RecipeSummaryDto
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.launch

/**
 * Coordinates recipe discovery: search, filters, favorites, and navigation to detail.
 */
class RecipesFragment : Fragment() {
    private var _binding: FragmentRecipesBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: RecipeAdapter
    private lateinit var prefs: Prefs
    private val allRecipes = mutableListOf<RecipeSummaryDto>()
    private val remoteRecipes = mutableListOf<RecipeSummaryDto>()
    private var selectedTabPosition = 0
    private var searchQuery = ""
    private var selectedTimeFilter = 0
    private var selectedServingsFilter = 0
    private val favoriteIds = mutableSetOf<String>()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRecipesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        prefs = Prefs(requireContext())
        favoriteIds.clear()
        favoriteIds.addAll(prefs.getFavoriteRecipeIds())
        binding.backButton.setOnClickListener {
            findNavController().navigateUp()
        }
        binding.recipeSearch.addTextChangedListener { text ->
            searchQuery = text?.toString().orEmpty()
            applyFilterForTab(selectedTabPosition)
        }
        // Map chip selection to filter buckets for simpler predicate logic.
        binding.timeFilterGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            selectedTimeFilter = when (checkedIds.firstOrNull()) {
                R.id.time_under_20 -> 1
                R.id.time_under_40 -> 2
                else -> 0
            }
            applyFilterForTab(selectedTabPosition)
        }
        binding.servingsFilterGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            selectedServingsFilter = when (checkedIds.firstOrNull()) {
                R.id.servings_one_two -> 1
                R.id.servings_three_plus -> 2
                else -> 0
            }
            applyFilterForTab(selectedTabPosition)
        }
        adapter = RecipeAdapter(
            onClick = { recipe ->
            val args = bundleOf("recipe_id" to recipe.id)
            findNavController().navigate(R.id.action_recipes_to_recipeDetail, args)
            },
            onFavoriteToggle = { recipe ->
                toggleFavorite(recipe)
            },
            isFavorite = { id ->
                favoriteIds.contains(id)
            }
        )
        binding.recipesList.layoutManager = LinearLayoutManager(requireContext())
        binding.recipesList.adapter = adapter

        setupTabs()
        fetchRecipes()
    }

    private fun setupTabs() {
        binding.filterTabs.apply {
            addTab(newTab().setText("Favorites"))
            addTab(newTab().setText("My diet"))
            addTab(newTab().setText("Diabetic friendly"))
            addTab(newTab().setText("Low sodium"))
            addTab(newTab().setText("Vegetarian"))
            addTab(newTab().setText("Protein"))
            addTab(newTab().setText("Fiber"))
            addTab(newTab().setText("Cholesterol"))
            addTab(newTab().setText("Easy"))

            addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
                override fun onTabSelected(tab: TabLayout.Tab) {
                    this@RecipesFragment.selectedTabPosition = tab.position
                    applyFilterForTab(tab.position)
                }

                override fun onTabUnselected(tab: TabLayout.Tab) = Unit

                override fun onTabReselected(tab: TabLayout.Tab) {
                    this@RecipesFragment.selectedTabPosition = tab.position
                    applyFilterForTab(tab.position)
                }
            })

            getTabAt(1)?.select()
        }
    }

    private fun fetchRecipes() {
        binding.recipesError.visibility = View.GONE
        binding.recipesProgress.visibility = View.VISIBLE
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val results = NetworkModule.api.getRecipes()
                remoteRecipes.clear()
                remoteRecipes.addAll(results)
                refreshRecipeList()
                applyFilterForTab(selectedTabPosition)
            } catch (e: Exception) {
                binding.recipesError.text =
                    "Recipes are not available right now. Please try again later."
                binding.recipesError.visibility = View.VISIBLE
            } finally {
                binding.recipesProgress.visibility = View.GONE
            }
        }
    }

    private fun applyFilterForTab(position: Int) {
        val selectedTags = prefs.getDietPrefs()
        val baseList = if (position == 0) {
            allRecipes
        } else {
            applyTagsFilter(selectedTags)
        }
        val filtered = when (position) {
            0 -> baseList.filter { favoriteIds.contains(it.id) }
            2 -> applyFilter("diabetes_friendly", baseList)
            3 -> applyFilter("low_salt", baseList)
            4 -> applyFilter("vegetarian", baseList)
            5 -> applyFilter("high_protein", baseList)
            6 -> applyFilter("high_fiber", baseList)
            7 -> applyFilter("cholesterol_friendly", baseList)
            8 -> applyFilter("easy", baseList)
            else -> baseList
        }
        val timeFiltered = applyTimeFilter(filtered)
        val servingsFiltered = applyServingsFilter(timeFiltered)
        val query = searchQuery.trim()
        val searchFiltered = if (query.isBlank()) {
            servingsFiltered
        } else {
            servingsFiltered.filter { recipe ->
                recipe.title.contains(query, ignoreCase = true)
            }
        }
        adapter.submitList(searchFiltered)
    }

    private fun applyTimeFilter(source: List<RecipeSummaryDto>): List<RecipeSummaryDto> {
        return when (selectedTimeFilter) {
            1 -> source.filter { it.time_minutes in 1..20 }
            2 -> source.filter { it.time_minutes in 1..40 }
            else -> source
        }
    }

    private fun applyServingsFilter(source: List<RecipeSummaryDto>): List<RecipeSummaryDto> {
        return when (selectedServingsFilter) {
            1 -> source.filter { it.servings in 1..2 }
            2 -> source.filter { it.servings >= 3 }
            else -> source
        }
    }

    private fun toggleFavorite(recipe: RecipeSummaryDto) {
        if (favoriteIds.contains(recipe.id)) {
            favoriteIds.remove(recipe.id)
        } else {
            favoriteIds.add(recipe.id)
        }
        prefs.setFavoriteRecipeIds(favoriteIds)
        applyFilterForTab(selectedTabPosition)
    }

    private fun refreshRecipeList() {
        val prefs = Prefs(requireContext())
        val localRecipes = prefs.getGeneratedRecipes()
        val localSummaries = localRecipes.map {
            RecipeSummaryDto(
                id = it.id,
                title = it.title,
                tags = it.tags,
                time_minutes = it.time_minutes,
                servings = it.servings
            )
        }
        allRecipes.clear()
        allRecipes.addAll(remoteRecipes)
        allRecipes.addAll(localSummaries)
    }

    private fun applyFilter(
        tag: String?,
        source: List<RecipeSummaryDto> = allRecipes
    ): List<RecipeSummaryDto> {
        if (tag.isNullOrBlank()) return source
        return source.filter { recipe ->
            recipe.tags.any { it.equals(tag, ignoreCase = true) }
        }
    }

    private fun applyTagsFilter(tags: List<String>): List<RecipeSummaryDto> {
        if (tags.isEmpty()) return allRecipes
        return allRecipes.filter { recipe ->
            val tagsMatch = tags.all { tag ->
                recipe.tags.any { it.equals(tag, ignoreCase = true) }
            }
            tagsMatch
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    override fun onResume() {
        super.onResume()
        if (remoteRecipes.isNotEmpty()) {
            favoriteIds.clear()
            favoriteIds.addAll(prefs.getFavoriteRecipeIds())
            refreshRecipeList()
            applyFilterForTab(selectedTabPosition)
        }
    }
}
