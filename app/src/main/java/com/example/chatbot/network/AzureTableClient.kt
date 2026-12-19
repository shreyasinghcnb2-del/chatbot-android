package com.example.chatbot.network

import com.example.chatbot.network.models.AzureChatEntity
import com.example.chatbot.network.models.AzureMetricEntity
import com.example.chatbot.network.models.AzureTableRequest
import io.ktor.client.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json

object AzureTableClient {
    private const val STORAGE_ACCOUNT = "your_storage_account_name"
    private const val BASE_URL = "https://$STORAGE_ACCOUNT.table.core.windows.net"
    private const val SAS_TOKEN = "?your_sas_token_here"

    val client = HttpClient {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
    }

    suspend fun uploadChatMessage(chat: AzureChatEntity): Boolean {
        return try {
            // Ktor POST implementation here
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun fetchChatHistoryBySession(sessionId: String): List<AzureChatEntity> {
        return try {
            //  Ktor GET implementation here
            emptyList()
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun uploadMetric(metric: AzureMetricEntity): Boolean {
        return try {
            // Construct the URL for your specific Table
            // Format: https://<account>.table.core.windows.net/<table>
            val url = "$BASE_URL/MetricsTable$SAS_TOKEN"

            val response = client.post(url) {
                contentType(ContentType.Application.Json)
                setBody(metric)
            }

            // Return true if the API returns a 200 or 201 success code
            response.status.isSuccess()
        } catch (e: Exception) {
            android.util.Log.e("AZURE_ERROR", "Failed to upload metric: ${e.message}")
            false
        }
    }
}