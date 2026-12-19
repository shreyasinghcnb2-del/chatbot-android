package com.example.chatbot.repository.providers

interface AIProvider {
    suspend fun getResponse(prompt: String): String
}