package com.example.eldersnutritioncoach

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.eldersnutritioncoach.databinding.FragmentGroceryListBinding
import com.google.android.material.snackbar.Snackbar

/**
 * Manages the grocery list screen: add items, toggle completion, and swipe actions.
 */
class GroceryListFragment : Fragment() {
    private var _binding: FragmentGroceryListBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: GroceryAdapter
    private lateinit var prefs: Prefs

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentGroceryListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.backButton.setOnClickListener {
            findNavController().navigateUp()
        }
        prefs = Prefs(requireContext())
        adapter = GroceryAdapter { item, isChecked ->
            val items = prefs.getGroceryItems().toMutableList()
            val index = items.indexOfFirst { it.id == item.id }
            if (index != -1) {
                items[index] = items[index].copy(isChecked = isChecked)
                prefs.saveGroceryItems(items)
                adapter.submitList(items)
            }
        }

        binding.groceryList.layoutManager = LinearLayoutManager(requireContext())
        binding.groceryList.adapter = adapter
        attachSwipeActions()

        binding.addButton.setOnClickListener {
            val name = binding.addItemEdit.text?.toString()?.trim().orEmpty()
            if (name.isEmpty()) {
                Toast.makeText(requireContext(), "Please enter an item", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val items = prefs.getGroceryItems().toMutableList()
            items.add(
                GroceryItem(
                    id = System.currentTimeMillis().toString(),
                    name = name,
                    isChecked = false
                )
            )
            prefs.saveGroceryItems(items)
            binding.addItemEdit.setText("")
            adapter.submitList(items)
        }

        binding.clearCheckedButton.setOnClickListener {
            val items = prefs.getGroceryItems().filter { !it.isChecked }
            prefs.saveGroceryItems(items)
            adapter.submitList(items)
        }
    }

    override fun onResume() {
        super.onResume()
        adapter.submitList(prefs.getGroceryItems())
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    // Swipe left deletes with undo; swipe right toggles completion.
    private fun attachSwipeActions() {
        val swipeCallback = object : ItemTouchHelper.SimpleCallback(
            0,
            ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT
        ) {
            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean = false

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val position = viewHolder.bindingAdapterPosition
                val item = adapter.getItem(position)
                if (item == null) {
                    adapter.notifyItemChanged(position)
                    return
                }
                val items = prefs.getGroceryItems().toMutableList()
                val index = items.indexOfFirst { it.id == item.id }
                if (index == -1) {
                    adapter.notifyItemChanged(position)
                    return
                }

                if (direction == ItemTouchHelper.LEFT) {
                    val removed = items.removeAt(index)
                    prefs.saveGroceryItems(items)
                    adapter.submitList(items)
                    Snackbar.make(binding.root, "Item removed", Snackbar.LENGTH_LONG)
                        .setAction("Undo") {
                            items.add(index, removed)
                            prefs.saveGroceryItems(items)
                            adapter.submitList(items)
                        }
                        .show()
                } else {
                    val updated = item.copy(isChecked = !item.isChecked)
                    items[index] = updated
                    prefs.saveGroceryItems(items)
                    adapter.submitList(items)
                    Snackbar.make(
                        binding.root,
                        if (updated.isChecked) "Marked as done" else "Marked as not done",
                        Snackbar.LENGTH_SHORT
                    ).show()
                }
            }
        }

        ItemTouchHelper(swipeCallback).attachToRecyclerView(binding.groceryList)
    }
}
