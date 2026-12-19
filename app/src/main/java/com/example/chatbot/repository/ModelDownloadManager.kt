package com.example.chatbot.repository

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

object ModelDownloadManager {

    // --- CHANGED: pointing at the smaller 270M model instead of 2B ---
    private const val MODEL_FILENAME = "gemma-3-1b-it-Q4_K_M.gguf"
    private const val DOWNLOAD_URL =
        "https://huggingface.co/unsloth/gemma-3-1b-it-GGUF/resolve/main/gemma-3-1b-it-Q4_K_M.gguf"
    fun isModelDownloaded(context: Context): Boolean {
        val modelFile = File(context.getExternalFilesDir(null), MODEL_FILENAME)
        return modelFile.exists() && modelFile.length() > 0
    }

    fun getModelPath(context: Context): String {
        return File(context.getExternalFilesDir(null), MODEL_FILENAME).absolutePath
    }

    // --- check free storage before downloading ---
    fun hasEnoughStorage(context: Context, requiredBytes: Long = 900_000_000L): Boolean {
        val availableBytes = context.getExternalFilesDir(null)?.freeSpace ?: 0L
        return availableBytes > requiredBytes
    }

    // --- check if user is on mobile data (not WiFi) ---
    fun isOnMeteredConnection(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        return cm.isActiveNetworkMetered
    }

    // --- check if device is officially "low RAM" per Android ---
    fun isLowRamDevice(context: Context): Boolean {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return am.isLowRamDevice
    }

    suspend fun downloadModel(
        context: Context,
        onProgress: (Int) -> Unit,
        onComplete: () -> Unit,
        onError: (String) -> Unit
    ) = withContext(Dispatchers.IO) {
        try {
            val modelFile = File(context.getExternalFilesDir(null), MODEL_FILENAME)

            val connection = URL(DOWNLOAD_URL).openConnection() as HttpURLConnection
            connection.instanceFollowRedirects = true
            connection.connect()

            val fileSize = connection.contentLengthLong
            Log.d("DOWNLOAD", "File size: $fileSize bytes")

            val inputStream = connection.inputStream
            val outputStream = FileOutputStream(modelFile)
            val buffer = ByteArray(8192)
            var bytesRead: Int
            var totalBytesRead = 0L

            while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                outputStream.write(buffer, 0, bytesRead)
                totalBytesRead += bytesRead
                if (fileSize > 0) {
                    val progress = ((totalBytesRead * 100) / fileSize).toInt()
                    withContext(Dispatchers.Main) { onProgress(progress) }
                }
            }

            outputStream.flush()
            outputStream.close()
            inputStream.close()
            connection.disconnect()

            Log.d("DOWNLOAD", "Download complete!")
            withContext(Dispatchers.Main) { onComplete() }

        } catch (e: Exception) {
            Log.e("DOWNLOAD", "Download failed: ${e.message}")
            withContext(Dispatchers.Main) {
                onError("Download failed: ${e.localizedMessage}")
            }
        }
    }
}
