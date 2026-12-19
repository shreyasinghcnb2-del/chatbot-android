package com.example.chatbot.network.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AzureTableRequest<T>(val value: List<T>)

@Serializable
data class AzureMetricEntity(
    @SerialName("PartitionKey") val PartitionKey: String, // Groups analytics by AI provider
    @SerialName("RowKey") val RowKey: String,             // Unique ID: timestamp_sessionId
    val eventType: String,
    val chatMode: String,
    val sessionId: String,
    val responseTimeMs: Long = 0L,
    val isError: Boolean = false,
    val timestamp: Long
)

@Serializable
data class AzureChatEntity(
    @SerialName("PartitionKey") val PartitionKey: String,
    @SerialName("RowKey") val RowKey: String,
    val username: String,
    val content: String,
    val isUser: Boolean,
    val provider: String,
    val chatMode: String,
    val timestamp: Long
)