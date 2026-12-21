package com.skvision.app.ai.agent

class ClarificationManager {
    var pending: PendingClarification? = null
        private set

    fun ask(taskId: String, original: String, intent: String, options: List<String>): PendingClarification {
        val p = PendingClarification(taskId, original, intent, options)
        pending = p
        return p
    }

    fun resolveShortAnswer(answer: String): String? {
        val p = pending ?: return null
        if (System.currentTimeMillis() - p.createdAt > 90_000) {
            pending = null
            return null
        }
        val a = answer.trim().lowercase()
        if (a in listOf("cancel", "stop", "never mind", "nevermind", "रद्द")) {
            pending = null
            return "__cancel__"
        }
        // Match option by name fragment
        for (opt in p.options) {
            if (a.contains(opt.lowercase()) || opt.lowercase().contains(a)) {
                pending = null
                return opt
            }
        }
        // ordinal
        when {
            a.contains("first") || a.contains("1") || a.contains("left") -> {
                pending = null
                return p.options.getOrNull(0)
            }
            a.contains("second") || a.contains("2") -> {
                pending = null
                return p.options.getOrNull(1)
            }
            a.contains("third") || a.contains("3") || a.contains("right") -> {
                pending = null
                return p.options.getOrNull(2)
            }
            a.contains("current") || a.contains("this") -> {
                pending = null
                return p.options.firstOrNull()
            }
        }
        return null
    }

    fun clear() { pending = null }
}
