package com.example.chatbot.repository.providers

import com.example.chatbot.repository.NetworkClient
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.serialization.json.*
import com.example.chatbot.BuildConfig
import android.util.Log

class GeminiProvider : AIProvider {

    override suspend fun getResponse(prompt: String): String {
        return getResponse(prompt, apiKey = BuildConfig.GEMINI_API_KEY)
    }

    // NEW: overload used for Business sub-modes, takes a specific department's key
    suspend fun getResponse(prompt: String, apiKey: String): String {
        val response = NetworkClient.client.post(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
        ) {
            contentType(ContentType.Application.Json)
            setBody(
                """
                {
                  "contents": [
                    {
                      "parts": [
                        {"text": "${prompt.replace("\"", "\\\"").replace("\n", "\\n")}"}
                      ]
                    }
                  ]
                }
                """.trimIndent()
            )
        }

        val responseText = response.bodyAsText()
        Log.d("GEMINI", "Raw response: $responseText")

        val json = Json.parseToJsonElement(responseText).jsonObject
        return json["candidates"]
            ?.jsonArray
            ?.firstOrNull()
            ?.jsonObject
            ?.get("content")
            ?.jsonObject
            ?.get("parts")
            ?.jsonArray
            ?.firstOrNull()
            ?.jsonObject
            ?.get("text")
            ?.jsonPrimitive
            ?.content
            ?: throw Exception("Empty response from Gemini: $responseText")
    }
}