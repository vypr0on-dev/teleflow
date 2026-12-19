package com.example.data

import com.example.BuildConfig

data class TelegramCredentials(
    val apiId: Int,
    val apiHash: String,
    val isConfigured: Boolean,
)

object TelegramCredentialsProvider {
    private const val PLACEHOLDER_ID = "YOUR_TELEGRAM_API_ID"
    private const val PLACEHOLDER_HASH = "YOUR_TELEGRAM_API_HASH"

    fun load(): TelegramCredentials {
        val rawId = BuildConfig.TELEGRAM_API_ID.trim()
        val rawHash = BuildConfig.TELEGRAM_API_HASH.trim()

        val parsedId = if (rawId.isNotEmpty() && rawId != PLACEHOLDER_ID) {
            rawId.toIntOrNull() ?: 0
        } else {
            0
        }

        val validHash = rawHash.isNotEmpty() &&
            rawHash != PLACEHOLDER_HASH &&
            rawHash.length >= 16

        return TelegramCredentials(
            apiId = parsedId,
            apiHash = if (validHash) rawHash else "",
            isConfigured = parsedId > 0 && validHash,
        )
    }
}
