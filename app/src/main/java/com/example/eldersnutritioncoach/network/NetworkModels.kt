package com.example.eldersnutritioncoach.network

// Network DTOs mirror the backend JSON schema.
data class DailyTipResponse(
    val id: String,
    val category: String,
    val tip: String,
    val source: String
)

data class RecipeSummaryDto(
    val id: String,
    val title: String,
    val tags: List<String>,
    val time_minutes: Int,
    val servings: Int
)

data class RecipeDetailDto(
    val id: String,
    val title: String,
    val tags: List<String>,
    val time_minutes: Int,
    val servings: Int,
    val ingredients: List<String>,
    val steps: List<String>,
    val notes: String?
)

data class ChatTurn(
    val role: String,
    val content: String
)

data class UserProfile(
    val age: Int?,
    val conditions: List<String>,
    val dietary_preferences: List<String>,
    val allergies: List<String>
)

data class ChatRequest(
    val prompt: String,
    val consent_acknowledged: Boolean,
    val profile: UserProfile?,
    val history: List<ChatTurn>
)

data class ChatResponse(
    val reply: String,
    val source: String,
    val safety_notes: String?
)
