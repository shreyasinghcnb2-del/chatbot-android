package com.example.chatbot.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class OllamaResponse(
    @SerialName("response") val response: String? = null,
    @SerialName("done") val done: Boolean? = null
)