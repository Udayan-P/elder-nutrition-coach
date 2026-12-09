package com.example.eldersnutritioncoach

import android.view.Gravity
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.recyclerview.widget.RecyclerView
import com.example.eldersnutritioncoach.databinding.ItemChatBubbleBinding
import com.example.eldersnutritioncoach.databinding.ItemChatRecipePromptBinding
import com.example.eldersnutritioncoach.network.ChatTurn
import com.example.eldersnutritioncoach.network.RecipeDetailDto

// View model types for the chat list.
sealed class ChatItem {
    data class Message(val turn: ChatTurn) : ChatItem()
    data class RecipePrompt(val recipes: List<RecipeDetailDto>) : ChatItem()
}

/**
 * Adapter for chat messages and recipe suggestion prompts.
 */
class ChatAdapter(
    private val onRecipeYes: () -> Unit,
    private val onRecipeNo: () -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
    private val items = mutableListOf<ChatItem>()

    fun submitList(list: List<ChatItem>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int {
        return when (items[position]) {
            is ChatItem.Message -> 0
            is ChatItem.RecipePrompt -> 1
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return when (viewType) {
            1 -> {
                val binding = ItemChatRecipePromptBinding.inflate(
                    LayoutInflater.from(parent.context),
                    parent,
                    false
                )
                RecipePromptViewHolder(binding, onRecipeYes, onRecipeNo)
            }
            else -> {
                val binding =
                    ItemChatBubbleBinding.inflate(LayoutInflater.from(parent.context), parent, false)
                ChatViewHolder(binding)
            }
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = items[position]) {
            is ChatItem.Message -> (holder as ChatViewHolder).bind(item.turn)
            is ChatItem.RecipePrompt -> (holder as RecipePromptViewHolder).bind(item.recipes)
        }
    }

    override fun getItemCount(): Int = items.size

    class ChatViewHolder(
        private val binding: ItemChatBubbleBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(turn: ChatTurn) {
            val isUser = turn.role == "user"
            binding.messageText.text = turn.content
            binding.messageText.setBackgroundResource(
                if (isUser) R.drawable.chat_bubble_user else R.drawable.chat_bubble_assistant
            )
            binding.messageText.setTextColor(
                if (isUser) 0xFFFFFFFF.toInt() else 0xFF1A1A1A.toInt()
            )

            val params = binding.messageText.layoutParams as FrameLayout.LayoutParams
            params.gravity = if (isUser) Gravity.END else Gravity.START
            binding.messageText.layoutParams = params
        }
    }

    class RecipePromptViewHolder(
        private val binding: ItemChatRecipePromptBinding,
        private val onRecipeYes: () -> Unit,
        private val onRecipeNo: () -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(recipes: List<RecipeDetailDto>) {
            val listText = recipes.mapIndexed { index, recipe ->
                "${index + 1}. ${recipe.title}"
            }.joinToString("\n")
            binding.recipePromptList.text = listText
            binding.recipePromptYes.setOnClickListener { onRecipeYes() }
            binding.recipePromptNo.setOnClickListener { onRecipeNo() }
        }
    }
}
