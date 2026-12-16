package com.skvision.app.ai

enum class CommandCategory {
    WINDOW, BROWSER, YOUTUBE, MEDIA, APP, VR, SETTINGS, SYSTEM
}

data class SparkCommand(
    val id: String,
    val category: CommandCategory,
    val displayName: String,
    val phrases: List<String>,
    val paramKeys: List<String> = emptyList(),
    val confirm: Boolean = false,
    val response: String,
    val jsAction: String
)

data class ParsedCommand(
    val command: SparkCommand,
    val params: Map<String, String> = emptyMap(),
    val confidence: Float = 1f
)
