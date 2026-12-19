package com.example.chatbot.viewmodel

import android.app.Application
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.chatbot.database.ChatDatabase
import com.example.chatbot.database.entities.ChatMessageEntity
import com.example.chatbot.database.entities.UsageMetricEntity
import com.example.chatbot.model.ChatMessage
import com.example.chatbot.model.ChatMode
import com.example.chatbot.model.DocumentData
import com.example.chatbot.model.MetricEvent
import com.example.chatbot.repository.ChatRepository
import com.example.chatbot.repository.providers.ApiProvider
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import java.util.UUID
import com.example.chatbot.repository.ModelDownloadManager
import com.example.chatbot.model.BusinessSubMode
class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val db: ChatDatabase? = try { ChatDatabase.getInstance(application) } catch (e: Exception) { null }
    private val chatDao = db?.chatDao()
    private val metricsDao = db?.metricsDao()

    private val messagesByMode = mutableMapOf<String, MutableList<ChatMessage>>()

    val messages: MutableList<ChatMessage>
        get() = messagesByMode.getOrPut(currentModeKey) { mutableStateListOf() }

    private val currentModeKey: String
        get() = if (currentMode == ChatMode.BUSINESS && currentBusinessSubMode != null)
            "${currentMode.name}_${currentBusinessSubMode!!.name}"
        else
            currentMode.name
    val chatHistory = mutableStateListOf<List<ChatMessage>>()
    var currentMode by mutableStateOf(ChatMode.PERSONAL)
    var currentBusinessSubMode by mutableStateOf<BusinessSubMode?>(null)
    var currentProvider by mutableStateOf(ApiProvider.GEMINI)
    var sessionId: String = UUID.randomUUID().toString()
    var currentUsername by mutableStateOf("")
        private set

    fun setUsername(username: String) {
        this.currentUsername = username
        loadChatHistory()  // ← back here
        viewModelScope.launch(Dispatchers.IO) {
     metricsDao?.insertMetric(
                UsageMetricEntity(
                    eventType = MetricEvent.SESSION_STARTED.name,
                    provider = currentProvider.name,
                    chatMode = currentModeKey,
                    sessionId = sessionId,
                    username = username,
                    responseTimeMs = 0L,
                    isError = false,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    init {
        ChatRepository.initialize(getApplication())
    }

    private fun loadChatHistory() {
        if (currentUsername.isBlank()) return
        viewModelScope.launch {
            chatHistory.clear()
            val sessionIds = withContext(Dispatchers.IO) {
                chatDao?.getSessionIdsForUser(currentUsername) ?: emptyList()
            }
            sessionIds.forEach { id ->
                val msgs = withContext(Dispatchers.IO) {
                    chatDao?.getMessagesForSession(id) ?: emptyList()
                }
                if (msgs.isNotEmpty()) chatHistory.add(msgs.map { ChatMessage(it.content, it.isUser) })
            }
        }
    }

    fun setBusinessSubMode(subMode: BusinessSubMode) {
        currentBusinessSubMode = subMode
    }
    fun setMode(mode: ChatMode) {
        currentMode = mode
        viewModelScope.launch(Dispatchers.IO) {
            metricsDao?.insertMetric(
                UsageMetricEntity(
                    eventType = MetricEvent.MODE_SWITCHED.name,
                    provider = currentProvider.name,
                    chatMode = mode.name,
                    sessionId = sessionId,
                    username = currentUsername,
                    responseTimeMs = 0L,
                    isError = false,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    fun switchProvider(provider: ApiProvider) {
        currentProvider = provider
        ChatRepository.switchProvider(provider)
        viewModelScope.launch(Dispatchers.IO) {
            metricsDao?.insertMetric(
                UsageMetricEntity(
                    eventType = MetricEvent.PROVIDER_SWITCHED.name,
                    provider = provider.name,
                    chatMode = currentModeKey,
                    sessionId = sessionId,
                    username = currentUsername,
                    responseTimeMs = 0L,
                    isError = false,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    fun saveCurrentChat() {
        if (messages.isNotEmpty()) chatHistory.add(messages.toList())
        viewModelScope.launch(Dispatchers.IO) {
            metricsDao?.insertMetric(
                UsageMetricEntity(
                    eventType = MetricEvent.SESSION_CLEARED.name,
                    provider = currentProvider.name,
                    chatMode = currentModeKey,
                    sessionId = sessionId,
                    username = currentUsername,
                    responseTimeMs = 0L,
                    isError = false,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
        messages.clear()
        sessionId = UUID.randomUUID().toString()
    }

    fun sendPrompt(text: String) {
        if (text.isBlank()) return
        messages.add(ChatMessage(text, true))

        viewModelScope.launch(Dispatchers.IO) {
            val userMessage = ChatMessageEntity(
                username = currentUsername,
                content = text,
                isUser = true,
                sessionId = sessionId,
                provider = currentProvider.name,
                chatMode = currentModeKey  // ← now stores BUSINESS_FINANCE etc.
            )
            chatDao?.insertMessage(userMessage)
            ChatRepository.backupMessageToCloud(userMessage)

            val metric = UsageMetricEntity(
                eventType = MetricEvent.MESSAGE_SENT.name,
                provider = currentProvider.name,
                chatMode = currentModeKey,
                sessionId = sessionId,
                username = currentUsername,
                responseTimeMs = 0L,
                isError = false,
                timestamp = System.currentTimeMillis()
            )
            metricsDao?.insertMetric(metric)
            ChatRepository.syncMetricToCloud(metric)
        }

        viewModelScope.launch {
            val startTime = System.currentTimeMillis()
            try {
                val activeDao = chatDao
                    ?: throw IllegalStateException("Database ChatDao context is null.")

                val botResponse = ChatRepository.getBotResponse(
                    activeDao,
                    sessionId,
                    text,
                    businessSubMode = if (currentMode == ChatMode.BUSINESS) currentBusinessSubMode else null
                )
                val responseTime = System.currentTimeMillis() - startTime
                val actualProviderName = botResponse.actualProvider.name

                // Show full message with warning to user
                messages.add(ChatMessage(botResponse.text, false))

                withContext(Dispatchers.IO) {
                    // Strip warning prefix before saving to DB
                    // so history passed to model is clean
                    val cleanBotContent = botResponse.text
                        .replace("⚠️ Cloud AI unavailable, switched to Local Gemma.\n\n", "")
                        .trim()

                    val botMessage = ChatMessageEntity(
                        username = currentUsername,
                        content = cleanBotContent,  // ← clean content saved to DB
                        isUser = false,
                        sessionId = sessionId,
                        provider = actualProviderName,
                        chatMode = currentModeKey
                    )
                    chatDao?.insertMessage(botMessage)
                    ChatRepository.backupMessageToCloud(botMessage)

                    val metric = UsageMetricEntity(
                        eventType = MetricEvent.RESPONSE_RECEIVED.name,
                        provider = actualProviderName,
                        chatMode = currentModeKey,
                        sessionId = sessionId,
                        username = currentUsername,
                        responseTimeMs = responseTime,
                        isError = false,
                        timestamp = System.currentTimeMillis()
                    )
                    metricsDao?.insertMetric(metric)
                    ChatRepository.syncMetricToCloud(metric)
                }

            } catch (e: Exception) {
                val responseTime = System.currentTimeMillis() - startTime
                messages.add(ChatMessage("Error: ${e.localizedMessage}", false))
                withContext(Dispatchers.IO) {
                    val errorMetric = UsageMetricEntity(
                        eventType = MetricEvent.RESPONSE_ERROR.name,
                        provider = currentProvider.name,
                        chatMode = currentModeKey,
                        sessionId = sessionId,
                        username = currentUsername,
                        responseTimeMs = responseTime,
                        isError = true,
                        timestamp = System.currentTimeMillis()
                    )
                    metricsDao?.insertMetric(errorMetric)
                    ChatRepository.syncMetricToCloud(errorMetric)
                }
            }
        }
    }
    fun getUsageSummary(callback: (Map<String, Any>) -> Unit) {
        viewModelScope.launch {
            val summary = withContext(Dispatchers.IO) {
                mapOf(
                    "totalMessages" to (chatDao?.getTotalMessageCountForUser(currentUsername) ?: 0),
                    "totalSessions" to (metricsDao?.getTotalSessionsForUser(currentUsername) ?: 0),
                    "totalDocuments" to (metricsDao?.getTotalDocumentsUploadedForUser(currentUsername) ?: 0),
                   // "ollamaUsage" to (metricsDao?.getUsageCountByProviderForUser("OLLAMA", currentUsername) ?: 0),
                    "geminiUsage" to (metricsDao?.getUsageCountByProviderForUser("GEMINI", currentUsername) ?: 0),
                    "localLlamaUsage" to (metricsDao?.getUsageCountByProviderForUser("LOCAL_LLAMA", currentUsername) ?: 0),
                   // "avgOllamaResponseMs" to (metricsDao?.getAvgResponseTimeByProviderForUser("OLLAMA", currentUsername) ?: 0.0),
                    "avgGeminiResponseMs" to (metricsDao?.getAvgResponseTimeByProviderForUser("GEMINI", currentUsername) ?: 0.0),
                    "avgLocalLlamaResponseMs" to (metricsDao?.getAvgResponseTimeByProviderForUser("LOCAL_LLAMA", currentUsername) ?: 0.0),
                    "personalUsage" to (metricsDao?.getUsageByModeForUser("PERSONAL", currentUsername) ?: 0),
                    "businessUsage" to (metricsDao?.getUsageByModeForUser("BUSINESS", currentUsername) ?: 0)
                     )
            }
            callback(summary)
        }
    }
}