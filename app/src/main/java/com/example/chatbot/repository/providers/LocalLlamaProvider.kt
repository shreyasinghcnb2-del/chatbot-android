package com.example.chatbot.repository.providers

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.codeshipping.llamakotlin.LlamaModel
import java.io.File

class LocalLlamaProvider(private val context: Context) : AIProvider {

    private val modelFile = File(context.getExternalFilesDir(null), "gemma-3-1b-it-Q4_K_M.gguf")
    private val modelPath = modelFile.absolutePath
    private var llamaModel: LlamaModel? = null

    private val executionMutex = Mutex()

    override suspend fun getResponse(prompt: String): String = withContext(Dispatchers.Default) {

        // Disable local model on emulator — crashes due to threading limitations
        if (android.os.Build.FINGERPRINT.contains("generic") ||
            android.os.Build.FINGERPRINT.contains("emulator")) {
            return@withContext "Local AI is not supported on emulator. Please test on a real device."
        }

        if (!modelFile.exists()) {
            return@withContext "Error: Model file NOT found at secure path: $modelPath"
        }
        executionMutex.withLock {
            try {
                if (llamaModel == null) {
                    Log.d("LLAMA", "Initializing model from secure path: $modelPath...")

                    // Disable OpenMP CPU affinity pinning — prevents SIGABRT crash on some devices/emulator
                    try {
                        android.system.Os.setenv("KMP_AFFINITY", "disabled", true)
                    } catch (e: Exception) {
                        Log.e("LLAMA", "Could not set KMP_AFFINITY: ${e.message}")
                    }

                    llamaModel = LlamaModel.load(modelPath) {
                        contextSize = 1024      // slightly more room than 270M's 512, still safe
                        batchSize = 256
                        // Use optimal thread count based on available cores
                        val optimalThreads = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 4)
                        threads = optimalThreads
                        threadsBatch = optimalThreads

                        temperature = 1.0f
                        topP = 0.95f
                        topK = 64
                        repeatPenalty = 1.0f

                        maxTokens = 200

                        useMmap = true
                        useMlock = false

                        stopSequences = listOf("<end_of_turn>", "\n\n\n")
                    }
                    Log.d("LLAMA", "Model loaded successfully!")
                }

                // Clean the prompt but preserve structure
                val cleanedPrompt = prompt
                    .replace("\r\n", "\n")
                    .replace("\r", "\n")
                    .replace("\t", " ")
                    .trim()

// Build Gemma formatted prompt with system instruction
                val gemmaPrompt =
                    "<start_of_turn>user\nYou are a helpful assistant. Always respond in English only. Keep responses concise and always complete your sentences — never leave a response mid-sentence. Maximum 2-3 short paragraphs.\n\n${cleanedPrompt}<end_of_turn>\n<start_of_turn>model\n"
                Log.d("LLAMA", "Prompt length: ${gemmaPrompt.length} chars")
                Log.d("LLAMA", "Starting token generation...")
                val response =
                    llamaModel?.generate(gemmaPrompt) ?: "Error: Local engine failed to start."

                // Clean the response
                val cleanedResponse = response
                    .trim()
                    .replace("<end_of_turn>", "")
                    .replace("<start_of_turn>", "")
                    .trim()

                val finalResponse = cleanedResponse

                Log.d("LLAMA", "Final response length: ${finalResponse.length} chars")

                finalResponse

            } catch (e: Exception) {
                Log.e("LLAMA", "Inference error: ${e.localizedMessage}")
                "Error during local generation: ${e.localizedMessage}"
            }
        }
    }
}