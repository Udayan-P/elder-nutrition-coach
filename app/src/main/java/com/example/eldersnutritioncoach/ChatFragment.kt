package com.example.eldersnutritioncoach

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.eldersnutritioncoach.databinding.FragmentChatBinding
import com.example.eldersnutritioncoach.network.ChatRequest
import com.example.eldersnutritioncoach.network.ChatTurn
import com.example.eldersnutritioncoach.network.NetworkModule
import com.example.eldersnutritioncoach.network.UserProfile
import kotlinx.coroutines.launch

/**
 * Chat UI that sends user prompts to the backend and renders responses.
 */
class ChatFragment : Fragment() {
    private var _binding: FragmentChatBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: ChatAdapter
    private lateinit var prefs: Prefs
    private val history = mutableListOf<ChatTurn>()
    private val items = mutableListOf<ChatItem>()
    private val pendingSuggestions = mutableListOf<com.example.eldersnutritioncoach.network.RecipeDetailDto>()
    private var pendingSourceMessage: String? = null
    private val lastSuggestedTitles = mutableSetOf<String>()

    private val disclaimerText =
        "Note: This app provides general nutrition guidance only.\n" +
            "It is not a medical tool and does not replace professional medical advice.\n" +
            "Please consult your doctor or a qualified healthcare professional for personal health concerns."

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentChatBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        prefs = Prefs(requireContext())
        binding.backButton.setOnClickListener {
            findNavController().navigateUp()
        }
        adapter = ChatAdapter(
            onRecipeYes = { onRecipeYes() },
            onRecipeNo = { onRecipeNo() }
        )
        binding.chatList.layoutManager = LinearLayoutManager(requireContext()).apply {
            stackFromEnd = true
        }
        binding.chatList.adapter = adapter
        val resumeChat = arguments?.getBoolean("resume_chat", false) ?: false
        if (resumeChat) {
            loadChatHistory()
        } else {
            clearChatHistoryUi()
        }

        binding.sendButton.setOnClickListener {
            sendMessage()
        }
    }

    private fun sendMessage() {
        val message = binding.messageInput.text?.toString()?.trim().orEmpty()
        if (message.isEmpty()) {
            return
        }

        clearPendingPrompt()

        val requestHistory = history.toList()
        history.add(ChatTurn(role = "user", content = message))
        items.add(ChatItem.Message(ChatTurn(role = "user", content = message)))
        persistHistory()
        adapter.submitList(items)
        scrollToBottom()
        binding.messageInput.setText("")
        binding.chatSafetyNotes.visibility = View.GONE
        binding.sendButton.isEnabled = false

        prefs.setLastChatPrompt(message)
        if (shouldGenerateRecipesFromUserMessage(message)) {
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    val suggestions = requestRecipeSuggestions(message, prefs, message)
                    if (suggestions.isNotEmpty()) {
                        pendingSuggestions.clear()
                        pendingSuggestions.addAll(suggestions)
                        pendingSourceMessage = message
                        rememberSuggestedTitles(suggestions)
                        val intro = buildRecipeIntroMessage(suggestions)
                        val assistantTurn = ChatTurn(
                            role = "assistant",
                            content = appendDisclaimer(intro)
                        )
                        history.add(assistantTurn)
                        items.add(ChatItem.Message(assistantTurn))
                        persistHistory()
                        addOrReplacePrompt(suggestions)
                        adapter.submitList(items)
                        scrollToBottom()
                    } else {
                        val fallback = ChatTurn(
                            role = "assistant",
                            content = appendDisclaimer(
                                "Sorry, I couldn’t generate recipe ideas right now."
                            )
                        )
                        history.add(fallback)
                        items.add(ChatItem.Message(fallback))
                        persistHistory()
                        adapter.submitList(items)
                        scrollToBottom()
                    }
                } catch (e: Exception) {
                    val errorTurn = ChatTurn(
                        role = "assistant",
                        content = appendDisclaimer(
                            "Sorry, I couldn’t reach NutriMate. Please try again."
                        )
                    )
                    history.add(errorTurn)
                    items.add(ChatItem.Message(errorTurn))
                    persistHistory()
                    adapter.submitList(items)
                    scrollToBottom()
                } finally {
                    binding.sendButton.isEnabled = true
                }
            }
            return
        }

        val profile = buildUserProfile(prefs)
        val request = ChatRequest(
            prompt = message,
            consent_acknowledged = prefs.isOnboardingComplete(),
            profile = profile,
            history = requestHistory
        )

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val response = NetworkModule.api.chat(request)
                val assistantTurn = ChatTurn(
                    role = "assistant",
                    content = appendDisclaimer(response.reply)
                )
                history.add(assistantTurn)
                items.add(ChatItem.Message(assistantTurn))
                persistHistory()
                adapter.submitList(items)
                scrollToBottom()
                if (!response.safety_notes.isNullOrBlank()) {
                    binding.chatSafetyNotes.text = response.safety_notes
                    binding.chatSafetyNotes.visibility = View.VISIBLE
                }
                if (response.source != "blocked" && shouldShowPromptFromReply(response.reply)) {
                    val suggestions = requestRecipeSuggestions(message, prefs, message)
                    if (suggestions.isNotEmpty()) {
                        pendingSuggestions.clear()
                        pendingSuggestions.addAll(suggestions)
                        pendingSourceMessage = message
                        rememberSuggestedTitles(suggestions)
                        val intro = buildRecipeIntroMessage(suggestions)
                        val followUp = ChatTurn(
                            role = "assistant",
                            content = appendDisclaimer(intro)
                        )
                        history.add(followUp)
                        items.add(ChatItem.Message(followUp))
                        persistHistory()
                        addOrReplacePrompt(suggestions)
                        adapter.submitList(items)
                        scrollToBottom()
                    }
                }
            } catch (e: Exception) {
                val errorTurn = ChatTurn(
                    role = "assistant",
                    content = appendDisclaimer(
                        "Sorry, I couldn’t reach NutriMate. Please try again."
                    )
                )
                history.add(errorTurn)
                items.add(ChatItem.Message(errorTurn))
                persistHistory()
                adapter.submitList(items)
                scrollToBottom()
                Toast.makeText(
                    requireContext(),
                    "Chat is unavailable right now.",
                    Toast.LENGTH_SHORT
                ).show()
            } finally {
                binding.sendButton.isEnabled = true
            }
        }
    }

    // Restores chat history so "Continue chat" feels stateful.
    private fun loadChatHistory() {
        history.clear()
        items.clear()
        history.addAll(prefs.getChatHistory())
        history.forEach { turn ->
            items.add(ChatItem.Message(turn))
        }
        adapter.submitList(items)
        scrollToBottom()
    }

    private fun clearChatHistoryUi() {
        history.clear()
        items.clear()
        adapter.submitList(items)
        binding.chatSafetyNotes.visibility = View.GONE
    }

    // Persist turns to allow quick resume from Home.
    private fun persistHistory() {
        prefs.setChatHistory(history)
    }

    private fun buildUserProfile(prefs: Prefs): UserProfile? {
        val dietPrefs = prefs.getDietPrefs()
        if (dietPrefs.isEmpty()) return null
        return UserProfile(
            age = null,
            conditions = emptyList(),
            dietary_preferences = dietPrefs,
            allergies = emptyList()
        )
    }

    private fun scrollToBottom() {
        if (adapter.itemCount > 0) {
            binding.chatList.scrollToPosition(adapter.itemCount - 1)
        }
    }

    private fun appendDisclaimer(text: String): String {
        return text.trimEnd() + "\n\n" + disclaimerText
    }

    private fun isDietOrMedical(message: String): Boolean {
        val text = message.lowercase()
        val keywords = listOf(
            "diet", "nutrition", "diabetes", "blood pressure", "cholesterol", "heart",
            "sugar", "salt", "sodium", "protein", "fiber", "vegetarian", "veg", "vegetable",
            "plant", "weight", "meal", "recipe", "recipes", "food", "eat", "options",
            "iron", "anemia"
        )
        return keywords.any { text.contains(it) }
    }

    private fun shouldGenerateRecipesFromUserMessage(message: String): Boolean {
        val text = message.lowercase()
        val triggers = listOf(
            "recipe", "recipes", "meal", "meals", "food", "eat", "options",
            "suggest", "recommend", "give me", "what can i eat", "food options",
            "vegetarian", "non vegetarian", "non-vegetarian", "non veg", "non-veg", "veg",
            "recipie", "recipies", "make a recipe", "make me", "cook", "cooking"
        )
        return triggers.any { text.contains(it) }
    }

    private fun shouldShowPromptFromReply(reply: String): Boolean {
        val text = reply.lowercase()
        val indicators = listOf(
            "recipe", "recipes", "ingredients", "steps", "option 1", "option 2",
            "here are", "food options", "meal idea", "meal ideas"
        )
        return indicators.any { text.contains(it) }
    }

    private suspend fun requestRecipeSuggestions(
        userMessage: String,
        prefs: Prefs,
        contextMessage: String
    ): List<com.example.eldersnutritioncoach.network.RecipeDetailDto> {
        val dietOverride = detectDietOverride(contextMessage)
        val prompt = buildRecipePrompt(
            userMessage,
            excludeTitles = lastSuggestedTitles,
            dietOverride = dietOverride
        )
        val response = NetworkModule.api.chat(
            ChatRequest(
                prompt = prompt,
                consent_acknowledged = prefs.isOnboardingComplete(),
                profile = applyDietOverride(buildUserProfile(prefs), dietOverride),
                history = emptyList()
            )
        )
        val parsed = parseRecipeSuggestions(response.reply)
        val filteredParsed = parsed.filter { it.title !in lastSuggestedTitles }
        if (filteredParsed.isNotEmpty()) return filteredParsed.take(2)

        val first = requestSingleRecipe(
            "$userMessage\nOption A",
            prefs,
            lastSuggestedTitles,
            dietOverride
        )
        val second = requestSingleRecipe(
            "$userMessage\nOption B",
            prefs,
            lastSuggestedTitles,
            dietOverride
        )
        val results = mutableListOf<com.example.eldersnutritioncoach.network.RecipeDetailDto>()
        if (first != null) results.add(first)
        if (second != null && (first == null || second.title != first.title)) {
            results.add(second)
        }
        return results.take(2)
    }

    private fun buildRecipePrompt(
        userMessage: String,
        single: Boolean = false,
        excludeTitles: Set<String> = emptySet(),
        dietOverride: DietOverride = DietOverride.NONE
    ): String {
        val countText = if (single) "1" else "2"
        val excludeLine = if (excludeTitles.isEmpty()) {
            ""
        } else {
            "Avoid repeating these recipe titles: ${excludeTitles.joinToString(", ")}.\n"
        }
        val dietLine = when (dietOverride) {
            DietOverride.NON_VEGETARIAN ->
                "Include non-vegetarian options (meat, fish, eggs). Avoid vegetarian-only recipes.\n"
            DietOverride.VEGETARIAN ->
                "Vegetarian only.\n"
            DietOverride.NONE -> ""
        }
        return "User request: \"$userMessage\"\n" +
            "Please suggest exactly $countText simple, senior-friendly recipes. " +
            dietLine +
            excludeLine +
            "Return ONLY valid JSON array, no markdown. Each item must have: " +
            "title (string), tags (array of strings), time_minutes (int), " +
            "servings (int), ingredients (array of strings, max 4 items), " +
            "steps (array of strings, max 4 items), notes (string or null). " +
            "Keep each ingredient and step short. " +
            "Allowed tags: diabetes_friendly, low_salt, vegetarian, high_protein, " +
            "high_fiber, cholesterol_friendly, easy, breakfast, lunch, dinner, snack."
    }

    private fun parseRecipeSuggestions(
        text: String
    ): List<com.example.eldersnutritioncoach.network.RecipeDetailDto> {
        val cleaned = text
            .replace("```json", "", ignoreCase = true)
            .replace("```", "")
            .trim()
        val start = cleaned.indexOf('[')
        val end = cleaned.lastIndexOf(']')
        if (start == -1 || end == -1 || end <= start) return emptyList()
        val jsonText = cleaned.substring(start, end + 1)
        return try {
            val array = org.json.JSONArray(jsonText)
            val results = mutableListOf<com.example.eldersnutritioncoach.network.RecipeDetailDto>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val title = obj.optString("title", "").trim()
                if (title.isEmpty()) continue
                val tags = jsonArrayToList(obj.optJSONArray("tags"))
                val ingredients = jsonArrayToList(obj.optJSONArray("ingredients"))
                val steps = jsonArrayToList(obj.optJSONArray("steps"))
                val notes = obj.optString("notes", "").trim().ifBlank { null }
                val id = "local_${System.currentTimeMillis()}_$i"
                results.add(
                    com.example.eldersnutritioncoach.network.RecipeDetailDto(
                        id = id,
                        title = title,
                        tags = tags,
                        time_minutes = obj.optInt("time_minutes", 10),
                        servings = obj.optInt("servings", 1),
                        ingredients = ingredients,
                        steps = steps,
                        notes = notes
                    )
                )
            }
            results
        } catch (e: Exception) {
            emptyList()
        }
    }

    private suspend fun requestSingleRecipe(
        userMessage: String,
        prefs: Prefs,
        excludeTitles: Set<String>,
        dietOverride: DietOverride
    ): com.example.eldersnutritioncoach.network.RecipeDetailDto? {
        val prompt = buildRecipePrompt(
            userMessage,
            single = true,
            excludeTitles = excludeTitles,
            dietOverride = dietOverride
        )
        val response = NetworkModule.api.chat(
            ChatRequest(
                prompt = prompt,
                consent_acknowledged = prefs.isOnboardingComplete(),
                profile = applyDietOverride(buildUserProfile(prefs), dietOverride),
                history = emptyList()
            )
        )
        return parseRecipeSuggestions(response.reply).firstOrNull()
    }

    private fun jsonArrayToList(array: org.json.JSONArray?): List<String> {
        if (array == null) return emptyList()
        val result = mutableListOf<String>()
        for (i in 0 until array.length()) {
            val value = array.optString(i, "").trim()
            if (value.isNotEmpty()) result.add(value)
        }
        return result
    }

    private fun addOrReplacePrompt(recipes: List<com.example.eldersnutritioncoach.network.RecipeDetailDto>) {
        val index = items.indexOfFirst { it is ChatItem.RecipePrompt }
        if (index != -1) {
            items.removeAt(index)
        }
        items.add(ChatItem.RecipePrompt(recipes))
    }

    private fun buildRecipeIntroMessage(
        recipes: List<com.example.eldersnutritioncoach.network.RecipeDetailDto>
    ): String {
        val lines = mutableListOf<String>()
        lines.add("Here are two recipe ideas based on what you shared:")
        recipes.take(2).forEachIndexed { index, recipe ->
            lines.add("${index + 1}. ${recipe.title}")
        }
        lines.add("Tap \"Yes, add\" to save them, or \"No, show more\" for different options.")
        return lines.joinToString("\n")
    }

    private fun rememberSuggestedTitles(
        recipes: List<com.example.eldersnutritioncoach.network.RecipeDetailDto>
    ) {
        recipes.forEach { recipe ->
            if (recipe.title.isNotBlank()) lastSuggestedTitles.add(recipe.title)
        }
    }

    private fun detectDietOverride(message: String): DietOverride {
        val text = message.lowercase()
        return when {
            text.contains("non veg") || text.contains("non-veg") ||
                text.contains("non vegetarian") || text.contains("non-vegetarian") ||
                text.contains("meat") || text.contains("chicken") || text.contains("fish") ||
                text.contains("eggs") -> DietOverride.NON_VEGETARIAN
            text.contains("vegetarian") || text.contains("veg") -> DietOverride.VEGETARIAN
            else -> DietOverride.NONE
        }
    }

    private fun applyDietOverride(
        profile: UserProfile?,
        override: DietOverride
    ): UserProfile? {
        if (override == DietOverride.NONE) return profile
        return when (override) {
            DietOverride.NON_VEGETARIAN -> null
            DietOverride.VEGETARIAN -> {
                if (profile == null) {
                    UserProfile(
                        age = null,
                        conditions = emptyList(),
                        dietary_preferences = listOf("vegetarian"),
                        allergies = emptyList()
                    )
                } else {
                    profile.copy(dietary_preferences = listOf("vegetarian"))
                }
            }
            DietOverride.NONE -> profile
        }
    }

    private enum class DietOverride {
        NONE,
        VEGETARIAN,
        NON_VEGETARIAN
    }

    private fun onRecipeYes() {
        if (pendingSuggestions.isEmpty()) return
        prefs.addGeneratedRecipes(pendingSuggestions)
        val addedReply =
            "Added the recipe suggestions to your Recipes list. " +
                "Please check the Recipes tab."
        val assistantTurn = ChatTurn(role = "assistant", content = appendDisclaimer(addedReply))
        history.add(assistantTurn)
        items.add(ChatItem.Message(assistantTurn))
        persistHistory()
        pendingSuggestions.clear()
        pendingSourceMessage = null
        removePrompt()
        adapter.submitList(items)
        scrollToBottom()
    }

    private fun onRecipeNo() {
        if (pendingSourceMessage.isNullOrBlank()) return
        binding.sendButton.isEnabled = false
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val suggestions = requestRecipeSuggestions(
                    "${pendingSourceMessage}\nPlease suggest different options.",
                    prefs,
                    pendingSourceMessage ?: ""
                )
                if (suggestions.isNotEmpty()) {
                    pendingSuggestions.clear()
                    pendingSuggestions.addAll(suggestions)
                    rememberSuggestedTitles(suggestions)
                    val intro = buildRecipeIntroMessage(suggestions)
                    val assistantTurn = ChatTurn(
                        role = "assistant",
                        content = appendDisclaimer(intro)
                    )
                    history.add(assistantTurn)
                    items.add(ChatItem.Message(assistantTurn))
                    persistHistory()
                    addOrReplacePrompt(suggestions)
                    adapter.submitList(items)
                    scrollToBottom()
                } else {
                    val fallback = ChatTurn(
                        role = "assistant",
                        content = appendDisclaimer(
                            "Sorry, I couldn’t generate new options right now."
                        )
                    )
                    history.add(fallback)
                    items.add(ChatItem.Message(fallback))
                    persistHistory()
                    adapter.submitList(items)
                    scrollToBottom()
                }
            } catch (e: Exception) {
                val errorTurn = ChatTurn(
                    role = "assistant",
                    content = appendDisclaimer(
                        "Sorry, I couldn’t reach NutriMate. Please try again."
                    )
                )
                history.add(errorTurn)
                items.add(ChatItem.Message(errorTurn))
                persistHistory()
                adapter.submitList(items)
                scrollToBottom()
            } finally {
                binding.sendButton.isEnabled = true
            }
        }
    }

    private fun removePrompt() {
        val index = items.indexOfFirst { it is ChatItem.RecipePrompt }
        if (index != -1) {
            items.removeAt(index)
        }
    }

    private fun clearPendingPrompt() {
        if (pendingSuggestions.isEmpty()) return
        pendingSuggestions.clear()
        pendingSourceMessage = null
        removePrompt()
        adapter.submitList(items)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
