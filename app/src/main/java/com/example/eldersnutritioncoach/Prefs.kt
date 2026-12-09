package com.example.eldersnutritioncoach

import android.content.Context
import com.example.eldersnutritioncoach.network.ChatTurn
import com.example.eldersnutritioncoach.network.RecipeDetailDto
import org.json.JSONArray
import org.json.JSONObject

/**
 * Thin wrapper around SharedPreferences for app state and lightweight caching.
 */
class Prefs(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isOnboardingComplete(): Boolean = prefs.getBoolean(KEY_ONBOARDING_COMPLETE, false)

    fun setOnboardingComplete(value: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETE, value).apply()
    }

    fun getDietPref(): String? = getDietPrefs().firstOrNull()

    fun setDietPref(value: String?) {
        setDietPrefs(if (value == null) emptyList() else listOf(value))
    }

    fun getDietPrefs(): List<String> {
        val raw = prefs.getString(KEY_DIET_PREFS, "[]") ?: "[]"
        val array = JSONArray(raw)
        val result = mutableListOf<String>()
        for (i in 0 until array.length()) {
            val value = array.optString(i, "").trim()
            if (value.isNotEmpty()) result.add(value)
        }
        if (result.isEmpty()) {
            val legacy = prefs.getString(KEY_DIET_PREF, null)
            val mapped = when (legacy) {
                "diabetic", "diabetes_friendly" -> "diabetes_friendly"
                "low_sodium", "low_salt" -> "low_salt"
                "vegetarian" -> "vegetarian"
                "high_protein" -> "high_protein"
                "high_fiber" -> "high_fiber"
                "cholesterol_friendly" -> "cholesterol_friendly"
                "easy" -> "easy"
                else -> null
            }
            if (mapped != null) {
                setDietPrefs(listOf(mapped))
                return listOf(mapped)
            }
        }
        return result
    }

    fun setDietPrefs(values: List<String>) {
        val array = JSONArray()
        values.distinct().forEach { array.put(it) }
        prefs.edit().putString(KEY_DIET_PREFS, array.toString()).apply()
    }


    fun getHydrationReminder(): Boolean = prefs.getBoolean(KEY_HYDRATION_REMINDER, false)

    fun setHydrationReminder(value: Boolean) {
        prefs.edit().putBoolean(KEY_HYDRATION_REMINDER, value).apply()
    }

    fun getDailyTipReminder(): Boolean = prefs.getBoolean(KEY_DAILY_TIP_REMINDER, false)

    fun setDailyTipReminder(value: Boolean) {
        prefs.edit().putBoolean(KEY_DAILY_TIP_REMINDER, value).apply()
    }

    fun getDailyTipHour(): Int = prefs.getInt(KEY_DAILY_TIP_HOUR, 9)

    fun getDailyTipMinute(): Int = prefs.getInt(KEY_DAILY_TIP_MINUTE, 0)

    fun setDailyTipTime(hour: Int, minute: Int) {
        prefs.edit()
            .putInt(KEY_DAILY_TIP_HOUR, hour)
            .putInt(KEY_DAILY_TIP_MINUTE, minute)
            .apply()
    }

    fun getUserName(): String? = prefs.getString(KEY_USER_NAME, null)

    fun getLastTipIndex(): Int = prefs.getInt(KEY_LAST_TIP_INDEX, 0)

    fun setLastTipIndex(value: Int) {
        prefs.edit().putInt(KEY_LAST_TIP_INDEX, value).apply()
    }

    fun getLastTipText(): String? = prefs.getString(KEY_LAST_TIP_TEXT, null)

    fun setLastTipText(value: String?) {
        prefs.edit().apply {
            if (value == null) remove(KEY_LAST_TIP_TEXT) else putString(KEY_LAST_TIP_TEXT, value)
        }.apply()
    }

    fun getPreviousTipText(): String? = prefs.getString(KEY_PREVIOUS_TIP_TEXT, null)

    fun setPreviousTipText(value: String?) {
        prefs.edit().apply {
            if (value == null) remove(KEY_PREVIOUS_TIP_TEXT) else putString(
                KEY_PREVIOUS_TIP_TEXT,
                value
            )
        }.apply()
    }

    // Keeps a one-step history so "Last tip" differs from the current tip.
    fun updateTipHistory(newTip: String) {
        val current = getLastTipText()
        if (!current.isNullOrBlank() && current != newTip) {
            setPreviousTipText(current)
        }
        setLastTipText(newTip)
    }

    fun getLastViewedRecipeId(): String? = prefs.getString(KEY_LAST_RECIPE_ID, null)

    fun getLastViewedRecipeTitle(): String? = prefs.getString(KEY_LAST_RECIPE_TITLE, null)

    fun setLastViewedRecipe(id: String?, title: String?) {
        prefs.edit().apply {
            if (id.isNullOrBlank()) remove(KEY_LAST_RECIPE_ID) else putString(KEY_LAST_RECIPE_ID, id)
            if (title.isNullOrBlank()) {
                remove(KEY_LAST_RECIPE_TITLE)
            } else {
                putString(KEY_LAST_RECIPE_TITLE, title)
            }
        }.apply()
    }

    fun getLastChatPrompt(): String? = prefs.getString(KEY_LAST_CHAT_PROMPT, null)

    fun setLastChatPrompt(value: String?) {
        prefs.edit().apply {
            if (value.isNullOrBlank()) remove(KEY_LAST_CHAT_PROMPT) else putString(
                KEY_LAST_CHAT_PROMPT,
                value
            )
        }.apply()
    }

    fun getGroceryItems(): MutableList<GroceryItem> {
        val raw = prefs.getString(KEY_GROCERY_ITEMS, "[]") ?: "[]"
        val array = JSONArray(raw)
        val result = mutableListOf<GroceryItem>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            result.add(
                GroceryItem(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    isChecked = obj.getBoolean("isChecked")
                )
            )
        }
        return result
    }

    fun saveGroceryItems(items: List<GroceryItem>) {
        val array = JSONArray()
        items.forEach { item ->
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("name", item.name)
            obj.put("isChecked", item.isChecked)
            array.put(obj)
        }
        prefs.edit().putString(KEY_GROCERY_ITEMS, array.toString()).apply()
    }

    fun getGeneratedRecipes(): MutableList<RecipeDetailDto> {
        val raw = prefs.getString(KEY_GENERATED_RECIPES, "[]") ?: "[]"
        val array = JSONArray(raw)
        val result = mutableListOf<RecipeDetailDto>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("id", "")
            val title = obj.optString("title", "")
            if (id.isBlank() || title.isBlank()) continue
            val tags = jsonArrayToList(obj.optJSONArray("tags"))
            val ingredients = jsonArrayToList(obj.optJSONArray("ingredients"))
            val steps = jsonArrayToList(obj.optJSONArray("steps"))
            val notes = obj.optString("notes", "").trim().ifBlank { null }
            result.add(
                RecipeDetailDto(
                    id = id,
                    title = title,
                    tags = tags,
                    time_minutes = obj.optInt("time_minutes", 0),
                    servings = obj.optInt("servings", 1),
                    ingredients = ingredients,
                    steps = steps,
                    notes = notes
                )
            )
        }
        return result
    }

    fun addGeneratedRecipes(recipes: List<RecipeDetailDto>) {
        val existing = getGeneratedRecipes().toMutableList()
        val existingIds = existing.map { it.id }.toMutableSet()
        recipes.forEach { recipe ->
            if (existingIds.contains(recipe.id)) return@forEach
            existing.add(recipe)
        }
        val array = JSONArray()
        existing.forEach { recipe ->
            val obj = JSONObject()
            obj.put("id", recipe.id)
            obj.put("title", recipe.title)
            obj.put("tags", JSONArray(recipe.tags))
            obj.put("time_minutes", recipe.time_minutes)
            obj.put("servings", recipe.servings)
            obj.put("ingredients", JSONArray(recipe.ingredients))
            obj.put("steps", JSONArray(recipe.steps))
            obj.put("notes", recipe.notes)
            array.put(obj)
        }
        prefs.edit().putString(KEY_GENERATED_RECIPES, array.toString()).apply()
    }

    fun getChatHistory(): List<ChatTurn> {
        val raw = prefs.getString(KEY_CHAT_HISTORY, "[]") ?: "[]"
        val array = JSONArray(raw)
        val result = mutableListOf<ChatTurn>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val role = obj.optString("role", "")
            val content = obj.optString("content", "")
            if (role.isBlank() || content.isBlank()) continue
            result.add(ChatTurn(role = role, content = content))
        }
        return result
    }

    fun setChatHistory(history: List<ChatTurn>) {
        val array = JSONArray()
        history.forEach { turn ->
            val obj = JSONObject()
            obj.put("role", turn.role)
            obj.put("content", turn.content)
            array.put(obj)
        }
        prefs.edit().putString(KEY_CHAT_HISTORY, array.toString()).apply()
    }

    fun clearChatHistory() {
        prefs.edit().remove(KEY_CHAT_HISTORY).apply()
    }

    fun getFavoriteRecipeIds(): Set<String> {
        val raw = prefs.getString(KEY_FAVORITE_RECIPES, "[]") ?: "[]"
        val array = JSONArray(raw)
        val result = mutableSetOf<String>()
        for (i in 0 until array.length()) {
            val value = array.optString(i, "").trim()
            if (value.isNotEmpty()) result.add(value)
        }
        return result
    }

    fun setFavoriteRecipeIds(ids: Set<String>) {
        val array = JSONArray()
        ids.forEach { array.put(it) }
        prefs.edit().putString(KEY_FAVORITE_RECIPES, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "elder_prefs"
        private const val KEY_ONBOARDING_COMPLETE = "onboarding_complete"
        private const val KEY_DIET_PREF = "diet_pref"
        private const val KEY_DIET_PREFS = "diet_prefs"
        private const val KEY_GROCERY_ITEMS = "grocery_items"
        private const val KEY_LAST_TIP_INDEX = "last_tip_index"
        private const val KEY_HYDRATION_REMINDER = "hydration_reminder"
        private const val KEY_DAILY_TIP_REMINDER = "daily_tip_reminder"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_DAILY_TIP_HOUR = "daily_tip_hour"
        private const val KEY_DAILY_TIP_MINUTE = "daily_tip_minute"
        private const val KEY_LAST_TIP_TEXT = "last_tip_text"
        private const val KEY_PREVIOUS_TIP_TEXT = "previous_tip_text"
        private const val KEY_GENERATED_RECIPES = "generated_recipes"
        private const val KEY_LAST_RECIPE_ID = "last_recipe_id"
        private const val KEY_LAST_RECIPE_TITLE = "last_recipe_title"
        private const val KEY_LAST_CHAT_PROMPT = "last_chat_prompt"
        private const val KEY_FAVORITE_RECIPES = "favorite_recipes"
        private const val KEY_CHAT_HISTORY = "chat_history"
    }

    private fun jsonArrayToList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val result = mutableListOf<String>()
        for (i in 0 until array.length()) {
            val value = array.optString(i, "").trim()
            if (value.isNotEmpty()) result.add(value)
        }
        return result
    }
}
