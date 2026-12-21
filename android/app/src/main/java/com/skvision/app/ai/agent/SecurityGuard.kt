package com.skvision.app.ai.agent

object SecurityGuard {
    private val sensitiveWords = listOf(
        "password", "otp", "one time", "verification code", "cvv", "card number",
        "pin ", "ssn", "bank account", "upi pin"
    )

    fun looksSensitiveRequest(text: String): Boolean {
        val t = text.lowercase()
        return sensitiveWords.any { t.contains(it) }
    }

    fun blockSensitiveTypeAction(fieldHint: String?): Boolean {
        if (fieldHint == null) return false
        val h = fieldHint.lowercase()
        return h.contains("password") || h.contains("otp") || h.contains("cvv") || h.contains("pin")
    }

    fun sanitizeSnapshotJson(json: String): String {
        // Snapshot JS already redacts values; strip accidental password-looking tokens in text
        return json.replace(Regex("(?i)password\\s*[:=]\\s*\\S+"), "password:[redacted]")
    }
}
