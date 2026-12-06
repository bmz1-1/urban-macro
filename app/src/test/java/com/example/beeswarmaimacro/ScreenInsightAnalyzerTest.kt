package com.example.beeswarmaimacro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenInsightAnalyzerTest {
    @Test
    fun findsQuestAndUpgradeCandidatesAfterConversion() {
        val insights = ScreenInsightAnalyzer.analyze(
            """
                Collect 10,000 pollen from the Sunflower Field
                Upgrade capacity - 250,000 Honey
                Honey: 1,000,000
            """.trimIndent()
        )

        assertEquals(
            listOf("Collect 10,000 pollen from the Sunflower Field"),
            insights.questCandidates
        )
        assertEquals(
            listOf("Upgrade capacity - 250,000 Honey"),
            insights.upgradeCandidates
        )
        assertTrue(insights.asSummary().contains("purchases remain manual", ignoreCase = true))
    }

    @Test
    fun ignoresFloatingPanelLabelsAndDoesNotInventCandidates() {
        val insights = ScreenInsightAnalyzer.analyze(
            """
                Bee Swarm • drag here
                Join Bee Swarm
                Emergency Stop
                Honey: 1,000,000
            """.trimIndent()
        )

        assertTrue(insights.questCandidates.isEmpty())
        assertTrue(insights.upgradeCandidates.isEmpty())
    }

    @Test
    fun retainsUniqueCandidatesAcrossScans() {
        val accumulated = ScreenInsightAnalyzer.mergeCandidates(
            previous = "Collect pollen\nUpgrade capacity",
            current = listOf("collect POLLEN", "Talk to the quest giver")
        )

        assertEquals(
            listOf("collect POLLEN", "Upgrade capacity", "Talk to the quest giver"),
            accumulated
        )
    }

    @Test
    fun classifiesBlackFramesWithoutTreatingThemAsTaskResults() {
        assertTrue(ScreenFrameQuality.isLikelyBlack(IntArray(64) { 0 }))
        assertTrue(!ScreenFrameQuality.isLikelyBlack(IntArray(64) { 0 }.also { it[0] = 255 }))
        assertTrue(!ScreenFrameQuality.isLikelyBlack(intArrayOf()))
    }
}
