
@file:androidx.media3.common.util.UnstableApi

package com.mawrid.quran.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mawrid.quran.MawridQuranApp
import com.mawrid.quran.domain.model.AppTheme
import com.mawrid.quran.ui.navigation.MawridNavGraph
import com.mawrid.quran.ui.theme.MawridQuranTheme

val LocalAppLanguage = staticCompositionLocalOf { "ar" }
val LocalAppTheme = staticCompositionLocalOf { AppTheme.MADINAH_CREAM }

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as MawridQuranApp

        if (
            android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                1001
            )
        }

        setContent {
            val startupState by app.startupState.collectAsStateWithLifecycle()
            if (startupState != MawridQuranApp.StartupState.READY) {
                if (startupState == MawridQuranApp.StartupState.LOADING) {
                    CompositionLocalProvider(
                        LocalLayoutDirection provides LayoutDirection.Rtl
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("جاري تجهيز المصحف...", fontSize = 18.sp)
                        }
                    }
                } else CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = buildString {
                                append("تعذر تشغيل التطبيق\n")
                                append("Startup error\n")
                                append("Stage: ")
                                append(app.initStage)
                                append("\n\n")
                                append(app.initError ?: "Unknown error")
                                append("\n\n")
                                append(
                                    "تأكد من وجود قاعدة بيانات القرآن " +
                                        "وتوافق مخطط Room مع إصدار التطبيق."
                                )
                                append("\n")
                                append(
                                    "Check that quran_hafs.db is packaged " +
                                        "in the APK and that its Room schema " +
                                        "matches the app version."
                                )
                            },
                            fontSize = 14.sp
                        )
                        TextButton(onClick = app::retryStartup) {
                            Text("إعادة المحاولة / Retry")
                        }
                    }
                }
            } else {
                var crash by remember {
                    mutableStateOf(
                        java.io.File(filesDir, "last_crash.txt")
                            .takeIf { it.exists() }
                            ?.readText()
                    )
                }

                val theme by app.prefsStore.theme.collectAsStateWithLifecycle(
                    initialValue = AppTheme.MADINAH_CREAM
                )

                val language by app.prefsStore.language.collectAsStateWithLifecycle(
                    initialValue = "ar"
                )
                val allowDeviceRotation by app.prefsStore.allowDeviceRotation.collectAsStateWithLifecycle(
                    initialValue = true
                )

                val isArabic = language.lowercase().startsWith("ar")

                // Arabic is RTL; other languages use LTR.
                val appLayoutDirection = remember(language) {
                    if (isArabic) {
                        LayoutDirection.Rtl
                    } else {
                        LayoutDirection.Ltr
                    }
                }

                val localizedContext = LocaleHelper.wrap(
                    LocalContext.current,
                    language
                )

                CompositionLocalProvider(
                    LocalAppLanguage provides language,
                    LocalAppTheme provides theme,
                    LocalContext provides localizedContext,
                    LocalLayoutDirection provides appLayoutDirection
                ) {
                    MawridQuranTheme(appTheme = theme) {
                        // Keep system-bar icons legible over the edge-to-edge
                        // app surfaces as the user switches between themes.
                        SideEffect {
                            val useDarkSystemBarIcons =
                                theme == AppTheme.MADINAH_CREAM ||
                                    theme == AppTheme.CLASSIC_WHITE ||
                                    theme == AppTheme.SEPIA

                            val insetsController =
                                WindowCompat.getInsetsController(
                                    window,
                                    window.decorView
                                )

                            insetsController.isAppearanceLightStatusBars =
                                useDarkSystemBarIcons

                            insetsController.isAppearanceLightNavigationBars =
                                useDarkSystemBarIcons

                            val desiredOrientation = if (allowDeviceRotation) {
                                android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
                            } else {
                                android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                            }
                            if (requestedOrientation != desiredOrientation) {
                                requestedOrientation = desiredOrientation
                            }
                        }

                        crash?.let { crashText ->
                            AlertDialog(
                                onDismissRequest = { },
                                title = {
                                    Text(
                                        if (isArabic) {
                                            "تعذر تشغيل التطبيق بشكل صحيح"
                                        } else {
                                            "The app crashed last time"
                                        }
                                    )
                                },
                                text = {
                                    Text(
                                        crashText.take(3500),
                                        fontSize = 10.sp,
                                        modifier = Modifier.verticalScroll(
                                            rememberScrollState()
                                        )
                                    )
                                },
                                confirmButton = {
                                    TextButton(
                                        onClick = {
                                            val clipboard =
                                                getSystemService(
                                                    Context.CLIPBOARD_SERVICE
                                                ) as android.content.ClipboardManager

                                            clipboard.setPrimaryClip(
                                                android.content.ClipData.newPlainText(
                                                    "crash",
                                                    crashText
                                                )
                                            )
                                        }
                                    ) {
                                        Text(
                                            if (isArabic) {
                                                "نسخ تفاصيل الخطأ"
                                            } else {
                                                "Copy error details"
                                            }
                                        )
                                    }
                                },
                                dismissButton = {
                                    TextButton(
                                        onClick = {
                                            java.io.File(
                                                filesDir,
                                                "last_crash.txt"
                                            ).delete()
                                            crash = null
                                        }
                                    ) {
                                        Text(
                                            if (isArabic) {
                                                "إغلاق"
                                            } else {
                                                "Close"
                                            }
                                        )
                                    }
                                }
                            )
                        }

                        Box(modifier = Modifier.fillMaxSize()) {
                            MawridNavGraph(
                                repository = app.quranRepository,
                                prefsStore = app.prefsStore,
                                audioController = app.audioController,
                                tajweedRepository = app.tajweedRepository,
                                madinahPack = app.madinahPack,
                                ornamentFonts = app.ornamentFonts
                            )
                        }
                    }
                }
            }
        }
    }

    /*
     * Deliberately do not release app.audioController from Activity.onDestroy().
     *
     * MainActivity can be destroyed during rotation, locale changes, or other
     * configuration changes while the application and MediaSession continue
     * running. AudioController is application-scoped and must outlive this
     * Activity. Its process lifetime is managed by Android.
     */
}
