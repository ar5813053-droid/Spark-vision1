package com.skvision.app.ai.agent

enum class AgentState {
    IDLE, LISTENING, UNDERSTANDING, RESOLVING_WINDOW, WAITING_FOR_CLARIFICATION,
    READING_PAGE, PLANNING, EXECUTING, VERIFYING, WAITING_FOR_USER,
    COMPLETED, FAILED, CANCELLED
}

data class WindowInfo(
    val id: String,
    val app: String,
    val title: String,
    val url: String = "",
    val focused: Boolean = false,
    val visible: Boolean = true
)

data class PendingClarification(
    val taskId: String,
    val originalText: String,
    val intent: String,
    val options: List<String>,
    val createdAt: Long = System.currentTimeMillis()
)

data class AgentTask(
    val id: String,
    val raw: String,
    val steps: MutableList<String> = mutableListOf(),
    var stepIndex: Int = 0,
    var status: String = "running"
)
