package com.example.eldersnutritioncoach

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.eldersnutritioncoach.databinding.FragmentHomeBinding

/**
 * Home hub that surfaces quick actions and recent context for returning users.
 */
class HomeFragment : Fragment() {
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var prefs: Prefs

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        prefs = Prefs(requireContext())
        binding.greetingText.text = "Home"
        bindContinueCards()

        binding.cardRecipes.setOnClickListener {
            findNavController().navigate(R.id.action_home_to_recipes)
        }
        binding.cardGrocery.setOnClickListener {
            findNavController().navigate(R.id.action_home_to_grocery)
        }
        binding.cardDailyTip.setOnClickListener {
            val args = bundleOf("show_last_tip" to false)
            findNavController().navigate(R.id.action_home_to_dailyTip, args)
        }
        binding.cardChat.setOnClickListener {
            val args = bundleOf("resume_chat" to false)
            findNavController().navigate(R.id.action_home_to_chat, args)
        }
        binding.cardSettings.setOnClickListener {
            findNavController().navigate(R.id.action_home_to_settings)
        }
    }

    override fun onResume() {
        super.onResume()
        if (::prefs.isInitialized) {
            bindContinueCards()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    // Pulls cached context so the cards reflect the user's last activity.
    private fun bindContinueCards() {
        val lastRecipeId = prefs.getLastViewedRecipeId()
        val lastRecipeTitle = prefs.getLastViewedRecipeTitle()
        if (!lastRecipeId.isNullOrBlank() && !lastRecipeTitle.isNullOrBlank()) {
            binding.cardContinueRecipe.visibility = View.VISIBLE
            binding.continueRecipeSubtitle.text = truncateText(lastRecipeTitle, 90)
            binding.cardContinueRecipe.setOnClickListener {
                val args = bundleOf("recipe_id" to lastRecipeId)
                findNavController().navigate(R.id.action_home_to_recipeDetail, args)
            }
        } else {
            binding.cardContinueRecipe.visibility = View.GONE
        }

        val lastTip = prefs.getPreviousTipText()
        if (!lastTip.isNullOrBlank()) {
            binding.cardContinueTip.visibility = View.VISIBLE
            binding.continueTipSubtitle.text = truncateText(lastTip, 90)
            binding.cardContinueTip.setOnClickListener {
                val args = bundleOf("show_last_tip" to true)
                findNavController().navigate(R.id.action_home_to_dailyTip, args)
            }
        } else {
            binding.cardContinueTip.visibility = View.GONE
        }

        val lastChatPrompt = prefs.getLastChatPrompt()
        if (!lastChatPrompt.isNullOrBlank()) {
            binding.continueChatSubtitle.text = truncateText(lastChatPrompt, 90)
        } else {
            binding.continueChatSubtitle.text = "Ask NutriMate another question"
        }
        binding.cardContinueChat.setOnClickListener {
            val args = bundleOf("resume_chat" to true)
            findNavController().navigate(R.id.action_home_to_chat, args)
        }
    }

    private fun truncateText(text: String, maxLength: Int): String {
        if (text.length <= maxLength) return text
        return text.take(maxLength - 3).trimEnd() + "..."
    }
}
