package com.example.beeswarmaimacro

data class ScreenInsights(
    val questCandidates: List<String>,
    val upgradeCandidates: List<String>
) {
    fun asSummary(): String = buildString {
        append("Quest check: ")
        append(
            if (questCandidates.isEmpty()) {
                "no quest text visible in this scan; this does not mean none are available."
            } else {
                "possible task text was seen; verify it is current in game."
            }
        )
        if (questCandidates.isNotEmpty()) {
            append('\n')
            append(questCandidates.joinToString("\n") { "• $it" })
        }

        append("\nUpgrade check: ")
        append(
            if (upgradeCandidates.isEmpty()) {
                "no upgrade text visible in this scan; check the upgrade view manually."
            } else {
                "possible upgrade text was seen; verify it is current. Purchases remain manual."
            }
        )
        if (upgradeCandidates.isNotEmpty()) {
            append('\n')
            append(upgradeCandidates.joinToString("\n") { "• $it" })
        }
    }
}

object ScreenInsightAnalyzer {
    private val questKeywords = listOf(
        "quest", "collect", "deliver", "complete", "reward", "pollen", "defeat"
    )
    private val upgradeKeywords = listOf(
        "upgrade", "capacity", "backpack", "tool", "boots", "purchase", "buy"
    )
    private val overlayLines = listOf(
        "bee swarm drag here",
        "join bee swarm",
        "emergency stop",
        "close floating tab",
        "after convert check quest upgrade",
        "after conversion",
        "checking the screen for quest and upgrade",
        "quest and upgrade",
        "check tasks",
        "quest tracking",
        "screen scan",
        "macro settings",
        "game actions and purchases remain manual"
    )

    fun analyze(recognizedText: String): ScreenInsights {
        val lines = recognizedText
            .lineSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .filterNot { it.contains("planned", ignoreCase = true) }
            .filterNot { line ->
                overlayLines.any { overlayText ->
                    line.contains(overlayText, ignoreCase = true)
                }
            }
            .distinct()
            .toList()

        return ScreenInsights(
            questCandidates = lines
                .filter { line -> questKeywords.any { line.contains(it, ignoreCase = true) } }
                .take(3)
                .map { it.take(MAX_LINE_LENGTH) },
            upgradeCandidates = lines
                .filter { line -> upgradeKeywords.any { line.contains(it, ignoreCase = true) } }
                .take(3)
                .map { it.take(MAX_LINE_LENGTH) }
        )
    }

    fun mergeCandidates(previous: String?, current: List<String>): List<String> {
        val merged = LinkedHashMap<String, String>()
        previous.orEmpty()
            .lineSequence()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .forEach { merged[it.lowercase()] = it }
        current.forEach { candidate ->
            val cleaned = candidate.trim()
            if (cleaned.isNotEmpty()) merged[cleaned.lowercase()] = cleaned
        }
        return merged.values.toList().takeLast(MAX_STORED_CANDIDATES)
    }

    private const val MAX_LINE_LENGTH = 140
    private const val MAX_STORED_CANDIDATES = 20
}
