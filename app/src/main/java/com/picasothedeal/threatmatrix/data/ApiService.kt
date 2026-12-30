package com.picasothedeal.threatmatrix.data

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

interface ApiService {
    @GET("api/feed")
    suspend fun getFeed(@Header("Cache-Control") cacheControl: String? = null): Response<Feed>

    @POST("api/signup")
    suspend fun signup(@Body request: AuthRequest): Response<Session>

    @POST("api/login")
    suspend fun login(@Body request: AuthRequest): Response<Session>

    @POST("api/logout")
    suspend fun logout(): Response<SuccessResponse>

    @POST("api/account/delete")
    suspend fun deleteAccount(@Body request: DeleteAccountRequest): Response<SuccessResponse>

    @GET("api/parameters")
    suspend fun getTopics(): Response<Topics>

    @POST("api/parameters")
    suspend fun saveTopics(@Body topics: Topics): Response<Topics>

    @GET("api/interactions")
    suspend fun getSummary(): Response<InteractionSummary>

    @GET("api/comments")
    suspend fun getInteraction(@Query("id") id: String): Response<Interaction>

    @POST("api/interact")
    suspend fun interact(@Body request: InteractionRequest): Response<InteractionResponse>
}
