package com.example.eldersnutritioncoach

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.eldersnutritioncoach.databinding.ItemRecipeBinding
import com.example.eldersnutritioncoach.network.RecipeSummaryDto

/**
 * RecyclerView adapter for recipe summaries with favorite toggles.
 */
class RecipeAdapter(
    private val onClick: (RecipeSummaryDto) -> Unit,
    private val onFavoriteToggle: (RecipeSummaryDto) -> Unit,
    private val isFavorite: (String) -> Boolean
) : RecyclerView.Adapter<RecipeAdapter.RecipeViewHolder>() {

    private val items = mutableListOf<RecipeSummaryDto>()

    fun submitList(recipes: List<RecipeSummaryDto>) {
        items.clear()
        items.addAll(recipes)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecipeViewHolder {
        val binding = ItemRecipeBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return RecipeViewHolder(binding, onClick, onFavoriteToggle, isFavorite)
    }

    override fun onBindViewHolder(holder: RecipeViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    class RecipeViewHolder(
        private val binding: ItemRecipeBinding,
        private val onClick: (RecipeSummaryDto) -> Unit,
        private val onFavoriteToggle: (RecipeSummaryDto) -> Unit,
        private val isFavorite: (String) -> Boolean
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(recipe: RecipeSummaryDto) {
            binding.recipeTitle.text = recipe.title
            binding.recipeSubtitle.text =
                "${recipe.time_minutes} min • ${recipe.servings} serving" +
                    if (recipe.servings == 1) "" else "s"
            // Favoriting is local-only, so we resolve state via the injected callback.
            val favorited = isFavorite(recipe.id)
            binding.favoriteButton.setImageResource(
                if (favorited) R.drawable.ic_star_filled else R.drawable.ic_star_outline
            )
            binding.favoriteButton.contentDescription = binding.root.context.getString(
                if (favorited) R.string.remove_from_favorites else R.string.add_to_favorites
            )
            binding.favoriteButton.setOnClickListener { onFavoriteToggle(recipe) }
            binding.tagContainer.removeAllViews()
            recipe.tags.forEach { tag ->
                val tagView = LayoutInflater.from(binding.root.context)
                    .inflate(R.layout.item_recipe_tag, binding.tagContainer, false) as TextView
                tagView.text = tag.replace('_', ' ')
                binding.tagContainer.addView(tagView)
            }
            binding.root.setOnClickListener { onClick(recipe) }
        }
    }
}
