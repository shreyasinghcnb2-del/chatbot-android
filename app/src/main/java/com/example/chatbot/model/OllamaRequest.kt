package com.example.chatbot.model

import kotlinx.serialization.Serializable

@Serializable
data class OllamaRequest(

    val model: String = "gemma:2b",

    val prompt: String,

    val stream: Boolean = false
)