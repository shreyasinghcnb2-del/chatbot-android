package com.example.chatbot.repository.providers

import com.example.chatbot.repository.NetworkClient
import com.example.chatbot.BuildConfig
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.serialization.json.*

class OllamaProvider : AIProvider {
    override suspend fun getResponse(prompt: String): String {
        val cleanedText = prompt
            .replace("\n", " ")
            .replace("\r", " ")
            .replace("\"", "'")
            .trim()

        val response = NetworkClient.client.post(
            "${BuildConfig.OLLAMA_BASE_URL}/api/generate"
        ) {
            contentType(ContentType.Application.Json)
            setBody(
                """
                {
                    "model": "gemma:2b",
                    "prompt": "$cleanedText",
                    "stream": false,
                    "options": {
                        "num_predict": 100,
                        "temperature": 0.7
                    }
                }
                """.trimIndent()
            )
        }

        val responseText = response.bodyAsText()

        val json = Json.parseToJsonElement(responseText).jsonObject

        return json["response"]
            ?.jsonPrimitive
            ?.content
            ?: throw Exception("Empty or unexpected response from Ollama: $responseText")
    }
}