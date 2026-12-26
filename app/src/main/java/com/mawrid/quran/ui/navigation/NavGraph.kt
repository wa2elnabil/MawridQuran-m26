package com.mawrid.quran.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mawrid.quran.audio.AudioController
import com.mawrid.quran.data.mushaf.MadinahPack
import com.mawrid.quran.data.mushaf.OrnamentFonts
import com.mawrid.quran.data.prefs.UserPrefsStore
import com.mawrid.quran.data.repository.QuranRepository
import com.mawrid.quran.data.tajweed.TajweedRepository
import com.mawrid.quran.ui.screens.bookmarks.BookmarksScreen
import com.mawrid.quran.ui.screens.downloads.DownloadsScreen
import com.mawrid.quran.ui.screens.home.HomeScreen
import com.mawrid.quran.ui.screens.search.SearchScreen
import com.mawrid.quran.ui.screens.reader.ReaderScreen
import com.mawrid.quran.ui.screens.settings.SettingsScreen

object Routes {
    const val HOME = "home"
    const val READER = "reader/{surahId}/{ayah}"
    const val SEARCH = "search"
    const val DOWNLOADS = "downloads"
    const val BOOKMARKS = "bookmarks"
    const val SETTINGS = "settings"

    fun reader(surahId: Int, ayah: Int = 1) = "reader/$surahId/$ayah"
}

@Composable
fun MawridNavGraph(
    repository: QuranRepository,
    prefsStore: UserPrefsStore,
    audioController: AudioController,
    tajweedRepository: TajweedRepository,
    madinahPack: MadinahPack,
    ornamentFonts: OrnamentFonts
) {
    val navController = rememberNavController()

    // lastPosition is null until the user has actually saved a reading
    // position. The Home screen is the start destination in that case;
    // the saved position is opened once it becomes available.
    val lastPosition by prefsStore.lastPosition.collectAsState(initial = null)

    var openedLast by remember { mutableStateOf(false) }

    NavHost(
        navController = navController,
        startDestination = Routes.HOME
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                repository = repository,
                prefsStore = prefsStore,
                audioController = audioController,
                onOpenSurah = { surahId, ayah ->
                    navController.navigate(Routes.reader(surahId, ayah)) {
                        launchSingleTop = true
                    }
                },
                onOpenBookmarks = {
                    navController.navigate(Routes.BOOKMARKS)
                },
                onOpenDownloads = {
                    navController.navigate(Routes.DOWNLOADS)
                },
                onOpenSettings = {
                    navController.navigate(Routes.SETTINGS)
                },
                onOpenSearch = {
                    navController.navigate(Routes.SEARCH)
                }
            )
        }

        composable(
            route = Routes.READER,
            arguments = listOf(
                navArgument("surahId") { type = NavType.IntType },
                navArgument("ayah") {
                    type = NavType.IntType
                    defaultValue = 1
                }
            )
        ) { entry ->
            val surahId = entry.arguments?.getInt("surahId") ?: 1
            val ayah = entry.arguments?.getInt("ayah") ?: 1

            // Restore scroll position after Search/back. Nav arguments remain
            // the original open target, while SavedStateHandle tracks the anchor.
            val restoredSurah =
                entry.savedStateHandle.get<Int>("anchorSurah") ?: surahId
            val restoredAyah =
                entry.savedStateHandle.get<Int>("anchorAyah") ?: ayah

            ReaderScreen(
                surahId = restoredSurah,
                initialAyah = restoredAyah,
                onAnchorPersist = { s, a ->
                    entry.savedStateHandle["anchorSurah"] = s
                    entry.savedStateHandle["anchorAyah"] = a
                },
                showPlayer = false,
                repository = repository,
                prefsStore = prefsStore,
                audioController = audioController,
                tajweedRepository = tajweedRepository,
                madinahPack = madinahPack,
                ornamentFonts = ornamentFonts,
                onBack = { navController.popBackStack() },
                onOpenSearch = {
                    navController.navigate(Routes.SEARCH)
                },
                onOpenSettings = {
                    navController.navigate(Routes.SETTINGS)
                }
            )
        }

        composable(Routes.SEARCH) {
            SearchScreen(
                repository = repository,
                onOpen = { s, a ->
                    navController.navigate(Routes.reader(s, a)) {
                        launchSingleTop = true
                    }
                },
                onBack = { navController.popBackStack() },
                onOpenSettings = {
                    navController.navigate(Routes.SETTINGS)
                }
            )
        }

        composable(Routes.DOWNLOADS) {
            DownloadsScreen(
                repository = repository,
                prefsStore = prefsStore,
                audioController = audioController,
                onBack = { navController.popBackStack() },
                onOpenSettings = {
                    navController.navigate(Routes.SETTINGS)
                }
            )
        }

        composable(Routes.BOOKMARKS) {
            BookmarksScreen(
                repository = repository,
                onOpenAyah = { s, a ->
                    navController.navigate(Routes.reader(s, a)) {
                        popUpTo(Routes.HOME)
                    }
                },
                onBack = { navController.popBackStack() },
                onOpenSettings = {
                    navController.navigate(Routes.SETTINGS)
                }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                prefsStore = prefsStore,
                repository = repository,
                madinahPack = madinahPack,
                onOpenDownloads = {
                    navController.navigate(Routes.DOWNLOADS)
                },
                onBack = { navController.popBackStack() }
            )
        }
    }

    // Open the saved location once, after NavHost has been created.
    // openedLast prevents a later DataStore update from navigating again.
    LaunchedEffect(lastPosition) {
        val saved = lastPosition ?: return@LaunchedEffect

        if (!openedLast) {
            openedLast = true

            if (saved.surah in 1..114 && saved.ayah >= 1) {
                navController.navigate(Routes.reader(saved.surah, saved.ayah)) {
                    launchSingleTop = true
                }
            }
        }
    }
}