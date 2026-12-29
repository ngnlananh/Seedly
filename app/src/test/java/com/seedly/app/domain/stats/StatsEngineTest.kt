package com.seedly.app.domain.stats

import org.junit.Assert.assertEquals
import org.junit.Test

class StatsEngineTest {

    @Test
    fun heatmapLevelCalculatesGradualIntensityBasedOnCompletedCount() {
        assertEquals(0, heatmapLevel(due = 1, done = 0))
        assertEquals(1, heatmapLevel(due = 1, done = 1))
        assertEquals(2, heatmapLevel(due = 2, done = 2))
        assertEquals(3, heatmapLevel(due = 3, done = 3))
        assertEquals(4, heatmapLevel(due = 4, done = 4))
        assertEquals(4, heatmapLevel(due = 10, done = 5))
    }
}
