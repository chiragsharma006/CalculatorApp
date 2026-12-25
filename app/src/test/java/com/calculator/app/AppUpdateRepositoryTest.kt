package com.calculator.app

import com.calculator.app.data.repository.AppUpdateRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateRepositoryTest {

    @Test
    fun `normalizeVersionTag strips prefixes and suffixes`() {
        assertEquals("1.5.0", AppUpdateRepository.normalizeVersionTag("v1.5.0"))
        assertEquals("1.5.1", AppUpdateRepository.normalizeVersionTag("V1.5.1"))
        assertEquals("1.5.0", AppUpdateRepository.normalizeVersionTag("v.1.5.0"))
        assertEquals("2.0.0", AppUpdateRepository.normalizeVersionTag(" 2.0.0-rc1 "))
    }

    @Test
    fun `isNewerVersion detects patch minor and major updates accurately`() {
        assertTrue(AppUpdateRepository.isNewerVersion("v1.5.1", "1.5.0"))
        assertTrue(AppUpdateRepository.isNewerVersion("v1.6.0", "1.5.9"))
        assertTrue(AppUpdateRepository.isNewerVersion("v1.10.0", "1.9.5"))
        assertTrue(AppUpdateRepository.isNewerVersion("v2.0", "1.9.9"))
        assertTrue(AppUpdateRepository.isNewerVersion("v.1.5.1", "1.5.0"))
    }

    @Test
    fun `isNewerVersion returns false for equal or older versions`() {
        assertFalse(AppUpdateRepository.isNewerVersion("v1.5.0", "1.5.0"))
        assertFalse(AppUpdateRepository.isNewerVersion("1.5", "1.5.0"))
        assertFalse(AppUpdateRepository.isNewerVersion("v1.4.9", "1.5.0"))
        assertFalse(AppUpdateRepository.isNewerVersion("invalid", "1.5.0"))
    }

    @Test
    fun `formatReleaseNotes cleans markdown headings and bullet points`() {
        val raw = """
            ## What's New
            - Smoother animations
            * Searchable unit picker
            
            ### Bug Fixes
            - Fixed landscape dropdown
        """.trimIndent()

        val expected = """
            What's New
            • Smoother animations
            • Searchable unit picker
            Bug Fixes
            • Fixed landscape dropdown
        """.trimIndent()

        assertEquals(expected, AppUpdateRepository.formatReleaseNotes(raw))
    }
}
