package com.example.chatbot.userI

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.filled.Mic
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.chatbot.model.ChatMode
import com.example.chatbot.viewmodel.ChatViewModel
import kotlinx.coroutines.delay
import com.example.chatbot.model.ChatMessage
import com.example.chatbot.userI.screens.AnalyticsScreen
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.example.chatbot.repository.ModelDownloadManager
import androidx.compose.material3.LinearProgressIndicator
import com.example.chatbot.model.BusinessSubMode
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize()
                ) {
                    AppNavigation()
                }
            }
        }
    }
}

@Composable
fun AppNavigation() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var modelReady by remember {
        mutableStateOf(ModelDownloadManager.isModelDownloaded(context))
    }
    val isLowRam = remember { ModelDownloadManager.isLowRamDevice(context) }
    var downloadProgress by remember { mutableStateOf(0) }
    var downloadError by remember { mutableStateOf<String?>(null) }
    var isDownloading by remember { mutableStateOf(false) }

    var username by remember { mutableStateOf<String?>(null) }
    var selectedMode by remember { mutableStateOf<ChatMode?>(null) }
    var selectedBusinessSubMode by remember { mutableStateOf<BusinessSubMode?>(null) }
    var showAnalytics by remember { mutableStateOf(false) }
    var analyticsData by remember { mutableStateOf<Map<String, Any>?>(null) }

    val viewModel: ChatViewModel = viewModel()
    val scope = rememberCoroutineScope()

    // Show download screen if model not found
    if (!modelReady) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "AI Model Required",
                style = MaterialTheme.typography.headlineMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "The AI model needs to be downloaded once (~800MB). Please connect to WiFi.",
                style = MaterialTheme.typography.bodyMedium
            )

            // NEW: low-RAM warning
            if (isLowRam) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    "⚠️ Your device has limited RAM — local AI may run slowly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            if (isDownloading) {
                Text("Downloading... $downloadProgress%")
                Spacer(modifier = Modifier.height(16.dp))
                LinearProgressIndicator(
                    progress = { downloadProgress / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
            } else if (downloadError != null) {
                Text(
                    downloadError!!,
                    color = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        // NEW: storage check
                        if (!ModelDownloadManager.hasEnoughStorage(context)) {
                            downloadError = "Not enough storage. Please free up at least 900MB and try again."
                            return@Button
                        }

                        // NEW: warn on mobile data instead of blocking (you can make this a dialog later)
                        if (ModelDownloadManager.isOnMeteredConnection(context)) {
                            downloadError = "You're on mobile data. This will use ~250MB. Connect to WiFi or tap Retry to continue anyway."
                            return@Button
                        }

                        isDownloading = true
                        scope.launch {
                            ModelDownloadManager.downloadModel(
                                context,
                                onProgress = { downloadProgress = it },
                                onComplete = { modelReady = true },
                                onError = {
                                    downloadError = it
                                    isDownloading = false
                                }
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Download AI Model")
                }
            } else {
                Button(
                    onClick = {
                        isDownloading = true
                        scope.launch {
                            ModelDownloadManager.downloadModel(
                                context,
                                onProgress = { downloadProgress = it },
                                onComplete = { modelReady = true },
                                onError = {
                                    downloadError = it
                                    isDownloading = false
                                }
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Download AI Model")
                }
            }
        }
        return
    }

    if (username == null) {
        LoginScreen(onLogin = { name ->
            username = name
            viewModel.setUsername(name)
        })
    } else if (showAnalytics) {
        AnalyticsScreen(
            summary = analyticsData ?: emptyMap(),
            onBack = { showAnalytics = false }
        )
    } else if (selectedMode == null) {
        ModeSelectionScreen(
            onModeSelected = { selectedMode = it },
            username = username!!,
            onShowMetrics = {
                viewModel.getUsageSummary { summary ->
                    analyticsData = summary
                    showAnalytics = true
                }
            },
            onBack = { username = null }
        )
    } else if (selectedMode == ChatMode.BUSINESS && selectedBusinessSubMode == null) {
        BusinessSubModeSelectionScreen(
            onSubModeSelected = { selectedBusinessSubMode = it },
            onBack = { selectedMode = null }
        )
    } else {
        ChatScreen(
            startMode = selectedMode!!,
            businessSubMode = selectedBusinessSubMode,
            username = username!!,
            onBackToModeSelection = {
                selectedMode = null
                selectedBusinessSubMode = null
            }
        )
    }
}

@Composable
fun LoginScreen(onLogin: (String) -> Unit) {
    var text by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Welcome", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Enter Username") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = { if (text.isNotBlank()) onLogin(text.trim().lowercase()) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Login")
        }
    }
}

@Composable
fun ModeSelectionScreen(
    onModeSelected: (ChatMode) -> Unit,
    username: String,
    onShowMetrics: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Welcome, $username", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(16.dp))
        Text("Choose Chat Mode", style = MaterialTheme.typography.bodyLarge)
        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = { onModeSelected(ChatMode.PERSONAL) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Personal Chat")
        }
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = { onModeSelected(ChatMode.BUSINESS) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Business Chat")
        }
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedButton(
            onClick = onShowMetrics,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("View Analytics")
        }
    }
}

@Composable
fun BusinessSubModeSelectionScreen(
    onSubModeSelected: (BusinessSubMode) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Business Chat", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(16.dp))
        Text("Choose a Department", style = MaterialTheme.typography.bodyLarge)
        Spacer(modifier = Modifier.height(32.dp))

        Button(onClick = { onSubModeSelected(BusinessSubMode.HR) }, modifier = Modifier.fillMaxWidth()) {
            Text("HR")
        }
        Spacer(modifier = Modifier.height(16.dp))

        Button(onClick = { onSubModeSelected(BusinessSubMode.FINANCE) }, modifier = Modifier.fillMaxWidth()) {
            Text("Finance")
        }
        Spacer(modifier = Modifier.height(16.dp))

        Button(onClick = { onSubModeSelected(BusinessSubMode.IT_SUPPORT) }, modifier = Modifier.fillMaxWidth()) {
            Text("IT Support")
        }
    }
}
@Composable
fun ChatScreen(
    startMode: ChatMode,
    businessSubMode: BusinessSubMode? = null,   // NEW
    username: String,
    onBackToModeSelection: () -> Unit,
    vm: ChatViewModel = viewModel()
) {
    LaunchedEffect(username) {
        vm.setUsername(username)
        vm.setMode(startMode)
        businessSubMode?.let { vm.setBusinessSubMode(it) }
    }
    BackHandler { onBackToModeSelection() }

    var inputText by remember { mutableStateOf("") }
    var showHistory by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val showScrollbar = remember { mutableStateOf(false) }

    LaunchedEffect(listState.isScrollInProgress) {
        showScrollbar.value = listState.isScrollInProgress
        if (listState.isScrollInProgress) {
            delay(1000)
            showScrollbar.value = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        if (vm.currentMode == ChatMode.BUSINESS && vm.currentBusinessSubMode != null) {
            Text(
                "Department: ${vm.currentBusinessSubMode!!.name.replace("_", " ")}",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        // Top buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    vm.saveCurrentChat()
                    vm.messages.clear()
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Clear Chat")
            }
            Button(
                onClick = { showHistory = true },
                modifier = Modifier.weight(1f)
            ) {
                Text("History")
            }
        }

        // Add Document button (UI only, functionality pending)
        if (vm.currentMode == ChatMode.PERSONAL) {
            Button(
                onClick = { /* Document upload - pending implementation */ },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Text("Add Document")
            }
        }

        // Chat messages
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize()
            ) {
                items(
                    items = vm.messages,
                    key = { it.hashCode() }
                ) { message ->
                    ChatBubble(message)
                }
            }
            if (showScrollbar.value) {
                val totalItems = vm.messages.size
                val firstVisible = listState.firstVisibleItemIndex
                val thumbHeight = if (totalItems > 0) 1f / totalItems else 1f
                val scrollProgress = if (totalItems > 0) firstVisible.toFloat() / totalItems else 0f
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 2.dp)
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(Color.Black.copy(alpha = 0.15f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(thumbHeight)
                            .offset(y = (scrollProgress * 400).dp)
                            .background(Color.Gray)
                    )
                }
            }
        }

        // Input row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextField(
                value = inputText,
                onValueChange = { inputText = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Ask something...") }
            )
            IconButton(onClick = { /* mic - pending */ }) {
                Icon(Icons.Default.Mic, contentDescription = "Mic")
            }
            IconButton(
                onClick = {
                    vm.sendPrompt(inputText)
                    inputText = ""
                }
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
            }
        }
    }

    // Chat History Dialog
    if (showHistory) {
        AlertDialog(
            onDismissRequest = { showHistory = false },
            confirmButton = {
                TextButton(onClick = { showHistory = false }) {
                    Text("Close")
                }
            },
            title = { Text("Chat History") },
            text = {
                if (vm.chatHistory.isEmpty()) {
                    Text("No history available.")
                } else {
                    LazyColumn {
                        items(vm.chatHistory.size) { index ->
                            val chat = vm.chatHistory[index]
                            Text(
                                text = "Chat ${index + 1}: ${chat.firstOrNull()?.content ?: "Empty"}",
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        )
    }
}