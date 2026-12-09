package com.example.eldersnutritioncoach

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.eldersnutritioncoach.databinding.ItemGroceryBinding

/**
 * Adapter for grocery items with a checkbox for completion state.
 */
class GroceryAdapter(
    private val onCheckedChange: (GroceryItem, Boolean) -> Unit
) : RecyclerView.Adapter<GroceryAdapter.GroceryViewHolder>() {

    private val items = mutableListOf<GroceryItem>()

    fun submitList(newItems: List<GroceryItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    fun getItem(position: Int): GroceryItem? {
        if (position < 0 || position >= items.size) return null
        return items[position]
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GroceryViewHolder {
        val binding = ItemGroceryBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return GroceryViewHolder(binding, onCheckedChange)
    }

    override fun onBindViewHolder(holder: GroceryViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    class GroceryViewHolder(
        private val binding: ItemGroceryBinding,
        private val onCheckedChange: (GroceryItem, Boolean) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: GroceryItem) {
            binding.itemName.text = item.name
            binding.itemCheck.setOnCheckedChangeListener(null)
            binding.itemCheck.isChecked = item.isChecked
            binding.itemCheck.setOnCheckedChangeListener { _, isChecked ->
                onCheckedChange(item, isChecked)
            }
        }
    }
}
