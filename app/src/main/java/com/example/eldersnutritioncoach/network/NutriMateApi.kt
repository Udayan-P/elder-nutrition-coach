package com.example.eldersnutritioncoach.network

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Retrofit contract for backend endpoints.
 */
interface NutriMateApi {
    @GET("daily-tip")
    suspend fun getDailyTip(): DailyTipResponse

    @GET("daily-tip/random")
    suspend fun getRandomDailyTip(): DailyTipResponse

    @GET("recipes")
    suspend fun getRecipes(
        @Query("tag") tag: String? = null,
        @Query("q") q: String? = null
    ): List<RecipeSummaryDto>

    @GET("recipes/{id}")
    suspend fun getRecipe(@Path("id") id: String): RecipeDetailDto

    @POST("chat")
    suspend fun chat(@Body request: ChatRequest): ChatResponse
}
