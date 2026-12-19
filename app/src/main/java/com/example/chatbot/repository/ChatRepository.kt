package com.example.chatbot.repository

import android.content.Context
import android.util.Log
import com.example.chatbot.database.dao.ChatDao
import com.example.chatbot.database.entities.ChatMessageEntity
import com.example.chatbot.database.entities.UsageMetricEntity
import com.example.chatbot.network.AzureTableClient
import com.example.chatbot.network.models.AzureChatEntity
import com.example.chatbot.network.models.AzureMetricEntity
import com.example.chatbot.repository.providers.AIProvider
import com.example.chatbot.repository.providers.ApiProvider
import com.example.chatbot.repository.providers.GeminiProvider
import com.example.chatbot.repository.providers.OllamaProvider
import com.example.chatbot.repository.providers.LocalLlamaProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.chatbot.repository.ModelDownloadManager
import com.example.chatbot.model.BusinessSubMode
import com.example.chatbot.BuildConfig
data class BotResponse(
    val text: String,
    val usedFallback: Boolean = false,
    val actualProvider: ApiProvider = ApiProvider.GEMINI
)

object ChatRepository {

    private var currentProvider: AIProvider? = null
    private var appContext: Context? = null

    fun initialize(context: Context) {
        appContext = context.applicationContext
        if (currentProvider == null) {
            Log.d("CHAT_REPO", "Starting with GeminiProvider as primary")
            currentProvider = GeminiProvider()
        }
    }

    fun switchProvider(provider: ApiProvider) {
        currentProvider = when (provider) {
            ApiProvider.OLLAMA -> OllamaProvider()
            ApiProvider.GEMINI -> GeminiProvider()
            ApiProvider.LOCAL_LLAMA -> LocalLlamaProvider(appContext!!)
        }
    }

    private fun getApiKeyForBusinessMode(subMode: BusinessSubMode?): String {
        return when (subMode) {
            BusinessSubMode.HR -> BuildConfig.GEMINI_API_KEY_HR
            BusinessSubMode.FINANCE -> BuildConfig.GEMINI_API_KEY_FINANCE
            BusinessSubMode.IT_SUPPORT -> BuildConfig.GEMINI_API_KEY_IT
            null -> BuildConfig.GEMINI_API_KEY
        }
    }
    suspend fun getBotResponse(
        chatDao: ChatDao,
        sessionId: String,
        userText: String,
        businessSubMode: BusinessSubMode? = null   // NEW
    ): BotResponse = withContext(Dispatchers.IO) {

        val provider = currentProvider
            ?: return@withContext BotResponse(
                text = "Error: ChatRepository not initialized.",
                actualProvider = ApiProvider.GEMINI
            )

        // Build prompt differently based on provider
        val isLocalProvider = provider is LocalLlamaProvider

        val fullContextPrompt = if (isLocalProvider) {
            // Local Gemma — only current message, no history
            // History causes context overflow and severe slowdown
            Log.d("CHAT_REPO", "Local provider detected — using single message prompt")
            "<start_of_turn>user\n${userText.trim()}<end_of_turn>\n<start_of_turn>model\n"
        } else {
            // Cloud providers — full history is fine
            val historicalMessages = chatDao
                .getRecentMessagesForSession(sessionId, limit = 6)
                .reversed()

            val promptBuilder = StringBuilder()
            historicalMessages.forEach { msg ->
                val role = if (msg.isUser) "user" else "model"
                val cleanContent = msg.content
                    .trim()
                    .replace("<end_of_turn>", "")
                    .replace("<start_of_turn>", "")
                    .trim()
                promptBuilder.append("<start_of_turn>$role\n$cleanContent<end_of_turn>\n")
            }
            promptBuilder.append("<start_of_turn>user\n${userText.trim()}<end_of_turn>\n<start_of_turn>model\n")
            promptBuilder.toString()
        }

        try {
            // Try primary provider (Gemini)
            val response = if (provider is GeminiProvider) {
                provider.getResponse(fullContextPrompt, getApiKeyForBusinessMode(businessSubMode))
            } else {
                provider.getResponse(fullContextPrompt)
            }
            return@withContext BotResponse(
                text = response,
                usedFallback = false,
                actualProvider = ApiProvider.GEMINI
            )

        } catch (e: Exception) {
            Log.e("CHAT_REPO", "Primary provider failed: ${e.localizedMessage}")

            // Fallback to Local Gemma
            val context = appContext
            if (context != null && ModelDownloadManager.isModelDownloaded(context)) {
                Log.d("CHAT_REPO", "Falling back to Local Gemma...")
                return@withContext try {
                    val localProvider = LocalLlamaProvider(context)
                    // Fallback also uses single message only — no history
                    val localPrompt = "<start_of_turn>user\n${userText.trim()}<end_of_turn>\n<start_of_turn>model\n"
                    val response = localProvider.getResponse(localPrompt)
                    BotResponse(
                        text = "⚠️ Cloud AI unavailable, switched to Local Gemma.\n\n$response",
                        usedFallback = true,
                        actualProvider = ApiProvider.LOCAL_LLAMA
                    )
                } catch (fallbackError: Exception) {
                    Log.e("CHAT_REPO", "Local fallback also failed: ${fallbackError.localizedMessage}")
                    BotResponse(
                        text = "Error: Both cloud and local AI failed. Please check your connection.",
                        usedFallback = false,
                        actualProvider = ApiProvider.GEMINI
                    )
                }
            }

            return@withContext BotResponse(
                text = "Error: ${e.localizedMessage}",
                usedFallback = false,
                actualProvider = ApiProvider.GEMINI
            )
        }
    }

    /**
     * Usage Metrics: Maps and pushes a telemetry metric record up to Azure Storage
     */
    suspend fun syncMetricToCloud(localMetric: UsageMetricEntity) = withContext(Dispatchers.IO) {
        val azureMetric = AzureMetricEntity(
            PartitionKey = localMetric.provider ?: "UNKNOWN",
            RowKey = "${localMetric.timestamp}_${localMetric.sessionId}",
            eventType = localMetric.eventType ?: "UNKNOWN",
            chatMode = localMetric.chatMode ?: "UNKNOWN",
            sessionId = localMetric.sessionId ?: "UNKNOWN",
            responseTimeMs = localMetric.responseTimeMs ?: 0L,
            isError = localMetric.isError ?: false,
            timestamp = localMetric.timestamp ?: System.currentTimeMillis()
        )
        AzureTableClient.uploadMetric(azureMetric)
    }

    /**
     * Cloud Backup: Forwards a conversation message row up to Azure Storage
     */
    suspend fun backupMessageToCloud(message: ChatMessageEntity) = withContext(Dispatchers.IO) {
        val azureChat = AzureChatEntity(
            PartitionKey = message.sessionId,
            RowKey = message.timestamp.toString(),
            username = message.username,
            content = message.content,
            isUser = message.isUser,
            provider = message.provider,
            chatMode = message.chatMode,
            timestamp = message.timestamp
        )
        val isSuccessful = AzureTableClient.uploadChatMessage(azureChat)
        if (isSuccessful) {
            Log.d("AZURE_TEST", "Successfully uploaded message to Azure Table storage!")
        } else {
            Log.e("AZURE_TEST", "ERROR! Failed to store message in Azure. Check internet or SAS token.")
        }
    }

    /**
     * Database Restoration: Downloads records matching a sessionId partition from Azure
     * and maps them right back into your local Room database.
     */
    suspend fun restoreDatabaseSessionFromCloud(
        chatDao: ChatDao,
        sessionId: String,
        username: String
    ): Boolean = withContext(Dispatchers.IO) {
        val cloudMessages = AzureTableClient.fetchChatHistoryBySession(sessionId)
        if (cloudMessages.isNotEmpty()) {
            val localEntities = cloudMessages.map { cloudMsg ->
                ChatMessageEntity(
                    sessionId = cloudMsg.PartitionKey,
                    username = username,
                    content = cloudMsg.content,
                    isUser = cloudMsg.isUser,
                    provider = cloudMsg.provider,
                    chatMode = cloudMsg.chatMode,
                    timestamp = cloudMsg.timestamp
                )
            }
            chatDao.insertMessages(localEntities)
            true
        } else {
            false
        }
    }
}