package com.yash.futureyou.data.remote

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST

data class ChatRequest(
    val message: String,
    val sessionId: String = "android-default"
)

data class ChatResponse(
    val reply: String? = null,
    val response: String? = null,
    val error: String? = null
)

interface FutureYouApiService {
    @GET("/")
    suspend fun healthCheck(): Response<String>

    @POST("/api/chat")
    suspend fun sendChatMessage(
        @Header("Authorization") bearerToken: String,
        @Body request: ChatRequest
    ): Response<ChatResponse>
}
