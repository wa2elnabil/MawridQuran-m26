package com.mawrid.quran.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AppThemeConfigurationTest {

    @Test
    fun onlyFourSupportedThemesAreExposed() {
        assertEquals(
            listOf(
                AppTheme.MANUSCRIPT,
                AppTheme.EMERALD_NIGHT,
                AppTheme.SLATE_DARK,
                AppTheme.AMOLED_BLACK
            ),
            AppTheme.entries
        )
    }
}
