# Android Chatbot

An Android chatbot app that answers with Google Gemini when online and switches automatically to an on-device Gemma model when the cloud is unavailable. Built with Kotlin and Jetpack Compose during a software development internship (April to July 2026).

Author: Shreya Singh

## What it does

- Gemini 2.5 Flash is the main AI. If it fails (no internet, rate limit, error), the app falls back to a local Gemma 3 1B model and shows a notice in the chat.
- Personal chat mode, and Business chat mode with HR, Finance and IT Support departments. Each department keeps its own conversation thread and uses its own API key.
- Chat history is saved on the phone with a Room database.
- A per-user analytics screen shows messages, sessions, provider usage and average response time.
- The local model (about 845 MB) downloads automatically on first launch, with checks for free storage, mobile data and low-RAM devices.

## Measured results

Tested on a Samsung Galaxy M-series (Android 13) and A-series (Android 12). Response time came from the in-app analytics, and RAM and CPU came from Android Studio Profiler.

| | Gemini (cloud, on WiFi) | Gemma 3 1B Q4 (on-device) |
|---|---|---|
| Average response time | about 2.2 s | about 11 s |
| RAM | about 166 MB | about 1.4 GB |
| CPU | about 4% | about 50% |
| Storage | about 38 MB | about 845 MB |

The APK is about 25.6 MB. The local model only gets the current message and no chat history, because adding history made it slow and overflowed its context window. Gemini receives the last 6 messages.

## Tech

Kotlin, Jetpack Compose, MVVM, Ktor, Room, kotlinx.serialization, llama-kotlin-android 0.1.3, Gemini API.

## Run it

1. Open the project in Android Studio and let Gradle sync.
2. Copy local.properties.example to a new file named local.properties and add your own Gemini API keys.
3. Run the app on a real phone. Local AI is switched off on emulators because it is unreliable there.
4. On first launch the app asks to download the local model. Use WiFi.

## Not finished

- Document upload and the mic button are interface only. Nothing happens yet.
- Azure cloud backup is partly built: the metrics upload makes a real call but needs credentials, and chat backup and restore are placeholders.
- No screen yet for switching AI provider.
- The local model has no memory of earlier messages.
- The app can crash when many messages are sent very quickly on low-RAM phones.
