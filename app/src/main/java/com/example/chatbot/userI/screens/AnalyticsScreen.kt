package com.example.chatbot.userI.screens

import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.activity.compose.BackHandler

@Composable
fun AnalyticsScreen(summary: Map<String, Any>, onBack: () -> Unit) {
    BackHandler {
        onBack()
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()) // Allow scrolling for many metrics
    ) {
        Text("Usage Analytics", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(24.dp))

        // 1. General Stats
        MetricCard("Total Messages", summary["totalMessages"].toString())
        MetricCard("Total Sessions", summary["totalSessions"].toString())
        MetricCard("Documents Uploaded", summary["totalDocuments"].toString())

        Spacer(modifier = Modifier.height(16.dp))
        Text("Provider Usage", style = MaterialTheme.typography.titleMedium)

        // 2. Provider Breakdown
        //MetricRow("Ollama", summary["ollamaUsage"].toString(), "${summary["avgOllamaResponseMs"]} ms")
        MetricRow("Gemini", summary["geminiUsage"].toString(), "${summary["avgGeminiResponseMs"]} ms")
        MetricRow("Local Gemma", summary["localLlamaUsage"].toString(), "${summary["avgLocalLlamaResponseMs"]} ms")

        Spacer(modifier = Modifier.height(16.dp))
        Text("Mode Usage", style = MaterialTheme.typography.titleMedium)

        // 3. Mode Breakdown - Updated to map personalUsage and businessUsage keys
        MetricCard("Personal Mode Messages", (summary["personalUsage"] ?: 0).toString())
        MetricCard("Business Mode Messages", (summary["businessUsage"] ?: 0).toString())
    }
}

@Composable
fun MetricCard(label: String, value: String) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label)
            Text(value, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun MetricRow(name: String, count: String, avgTime: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(name, fontWeight = FontWeight.SemiBold)
        Text("Calls: $count | Avg: $avgTime")
    }
}