package io.github.yuxiximyxx.quizcoach.ui.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseVersionTest {
    @Test
    fun comparesSemanticVersionsProperly() {
        assertTrue(isNewerRelease("v1.0.1", "1.0.0"))
        assertTrue(isNewerRelease("1.2.0", "1.1.9"))
        assertFalse(isNewerRelease("v1.0.0", "1.0.0"))
        assertFalse(isNewerRelease("0.9.9", "1.0.0"))
    }
}
