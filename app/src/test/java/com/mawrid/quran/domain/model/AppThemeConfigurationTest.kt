package com.mawrid.quran.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AppThemeConfigurationTest {

    @Test
    fun onlyFourSupportedThemesAreExposed() {
        assertEquals(
            listOf(
                AppTheme.MANUSCRIPT,
                AppTheme.GARDEN_NIGHT,
                AppTheme.MIDNIGHT,
                AppTheme.OBSIDIAN
            ),
            AppTheme.entries
        )
    }
}
