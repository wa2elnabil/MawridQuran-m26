package com.mawrid.quran

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import com.mawrid.quran.audio.AudioController
import com.mawrid.quran.diagnostics.DiagnosticsLog
import com.mawrid.quran.data.audio.ChapterAudioRepository
import com.mawrid.quran.data.db.ResourceDatabase
import com.mawrid.quran.data.db.QuranDatabase
import com.mawrid.quran.data.db.UserDatabase
import com.mawrid.quran.data.mushaf.MadinahPack
import com.mawrid.quran.data.mushaf.OrnamentFonts
import com.mawrid.quran.data.prefs.UserPrefsStore
import com.mawrid.quran.data.repository.QuranRepository
import com.mawrid.quran.data.tajweed.TajweedRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MawridQuranApp : Application() {

    enum class StartupState { LOADING, READY, FAILED }

    private val startupScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _startupState = MutableStateFlow(StartupState.LOADING)
    val startupState: StateFlow<StartupState> = _startupState.asStateFlow()

    @Volatile
    var initError: String? = null
        private set

    @Volatile
    var initStage: String = "Application startup"
        private set

    lateinit var quranRepository: QuranRepository
        private set
    lateinit var prefsStore: UserPrefsStore
        private set
    @androidx.media3.common.util.UnstableApi
    lateinit var audioController: AudioController
        private set
    lateinit var chapterAudioRepository: ChapterAudioRepository
        private set
    lateinit var madinahPack: MadinahPack
        private set
    lateinit var ornamentFonts: OrnamentFonts
        private set

    /** Lazy: never blocks or crashes Application.onCreate. */
    val tajweedRepository: TajweedRepository by lazy {
        try {
            TajweedRepository(this)
        } catch (t: Throwable) {
            Log.e(TAG, "Tajweed load failed; colors disabled", t)
            TajweedRepository.empty()
        }
    }

    val isReady: Boolean
        get() = startupState.value == StartupState.READY

    @androidx.media3.common.util.UnstableApi
    override fun onCreate() {
        super.onCreate()
        instance = this
        DiagnosticsLog.initialize(this)
        DiagnosticsLog.record("app", "Application process created")
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            try {
                java.io.File(filesDir, "last_crash.txt").writeText(e.stackTraceToString())
                DiagnosticsLog.record("crash", "Uncaught exception on ${thread.name}", e)
            } catch (_: Throwable) {}
            previous?.uncaughtException(thread, e)
        }

        try {
            initializeComponents()
        } catch (t: Throwable) {
            failStartup(t)
            return
        }

        initializeRepositories()
    }

    /** Retry transient failures without recreating initialized app components. */
    @androidx.media3.common.util.UnstableApi
    fun retryStartup() {
        if (_startupState.value == StartupState.LOADING) return

        _startupState.value = StartupState.LOADING
        initError = null
        initStage = "Retrying application startup"
        DiagnosticsLog.record("startup", "Manual startup retry requested")

        try {
            initializeComponents()
            initializeRepositories()
        } catch (t: Throwable) {
            failStartup(t)
        }
    }

    @androidx.media3.common.util.UnstableApi
    private fun initializeComponents() {
        // These objects are application-scoped and their constructors are
        // lightweight; MediaController connection remains lazy.
        if (!this::prefsStore.isInitialized) {
            prefsStore = UserPrefsStore(this)
        }
        if (!this::chapterAudioRepository.isInitialized) {
            chapterAudioRepository = ChapterAudioRepository(this)
        }
        if (!this::audioController.isInitialized) {
            audioController = AudioController(this, chapterAudioRepository)
        }
        if (!this::madinahPack.isInitialized) {
            madinahPack = MadinahPack(this, prefsStore)
        }
        if (!this::ornamentFonts.isInitialized) {
            ornamentFonts = OrnamentFonts(this)
        }
        createNotificationChannel()
    }

    private fun initializeRepositories() {
        val startupStarted = SystemClock.elapsedRealtime()
        var stage = "Opening databases"
        initStage = stage
        DiagnosticsLog.record("startup", "Startup initialization started")
        // Room opening, asset validation, and repository wiring can involve
        // disk I/O. Keep all of it off the main thread and publish READY only
        // after every required repository has been constructed.
        startupScope.launch(Dispatchers.IO) {
            try {
                val databaseStarted = SystemClock.elapsedRealtime()
                android.os.Trace.beginSection("Mawrid.OpenDatabases")
                val quranDb = QuranDatabase.getInstance(this@MawridQuranApp)
                val userDb = UserDatabase.getInstance(this@MawridQuranApp)
                val resourceDb = ResourceDatabase.getInstance(this@MawridQuranApp)
                android.os.Trace.endSection()
                DiagnosticsLog.record("performance", "Room database open: ${SystemClock.elapsedRealtime() - databaseStarted} ms")
                stage = "Validating canonical Quran database"
                initStage = stage
                DiagnosticsLog.record("startup", stage)
                android.os.Trace.beginSection("Mawrid.ValidateQuranDatabase")

                // Validate the user database before publishing READY;
                // bookmark migration errors must not surface later as a
                // seemingly unrelated screen failure. Optional resource
                // content remains lazy so it cannot block the Mushaf.
                userDb.openHelper.writableDatabase

                val database = quranDb.openHelper.writableDatabase

                val surahStats = database.query(
                    "SELECT COUNT(*), MIN(id), MAX(id), COALESCE(SUM(ayah_count), 0) FROM surahs"
                ).use { cursor ->
                    check(cursor.moveToFirst()) {
                        "quran_hafs.db has no surah metadata"
                    }
                    LongArray(4) { column -> cursor.getLong(column) }
                }

                check(
                    surahStats[0] == 114L &&
                        surahStats[1] == 1L &&
                        surahStats[2] == 114L &&
                        surahStats[3] == 6236L
                ) {
                    "quran_hafs.db surah metadata is incomplete or inconsistent: " +
                        "count=${surahStats[0]}, ids=${surahStats[1]}..${surahStats[2]}, " +
                        "ayah total=${surahStats[3]} (expected 114 surahs and 6236 ayahs)"
                }

                val ayahStats = database.query(
                    "SELECT COUNT(*), " +
                        "COUNT(DISTINCT surah_id || ':' || ayah_number), " +
                        "MIN(page), MAX(page), " +
                        "SUM(CASE WHEN text_uthmani IS NULL OR TRIM(text_uthmani) = '' " +
                        "THEN 1 ELSE 0 END) FROM ayahs"
                ).use { cursor ->
                    check(cursor.moveToFirst()) {
                        "quran_hafs.db has no ayah data"
                    }
                    LongArray(5) { column -> cursor.getLong(column) }
                }

                check(
                    ayahStats[0] == 6236L &&
                        ayahStats[1] == 6236L &&
                        ayahStats[2] == 1L &&
                        ayahStats[3] == 604L &&
                        ayahStats[4] == 0L
                ) {
                    "quran_hafs.db failed canonical integrity checks: " +
                        "ayahs=${ayahStats[0]}, unique=${ayahStats[1]}, " +
                        "pages=${ayahStats[2]}..${ayahStats[3]}, " +
                        "empty texts=${ayahStats[4]}"
                }

                android.os.Trace.endSection()
                DiagnosticsLog.record("integrity", "Canonical Quran database validated: 114 surahs, 6,236 ayahs, 604 pages")
                DiagnosticsLog.record("performance", "Database open + validation: ${SystemClock.elapsedRealtime() - databaseStarted} ms")
                Log.i(TAG, "Quran DB integrity OK (114 surahs, 6236 ayahs, 604 pages)")
                stage = "Connecting repositories"
                initStage = stage
                DiagnosticsLog.record("startup", stage)

                val repository = QuranRepository(
                    context = this@MawridQuranApp,
                    surahDao = quranDb.surahDao(),
                    ayahDao = quranDb.ayahDao(),
                    bookmarkDao = userDb.bookmarkDao(),
                    resourceDao = resourceDb.resourceDao()
                )

                quranRepository = repository
                initStage = "Ready"
                DiagnosticsLog.record("performance", "Total startup initialization: ${SystemClock.elapsedRealtime() - startupStarted} ms")
                DiagnosticsLog.record("startup", "Startup completed successfully")
                _startupState.value = StartupState.READY
            } catch (t: Throwable) {
                Log.e(TAG, "Startup failed during $stage", t)
                initStage = stage
                DiagnosticsLog.record("startup", "Startup failed during $stage", t)
                initError = "${t.javaClass.simpleName}: ${t.message ?: "No detail supplied"}"
                _startupState.value = StartupState.FAILED
            }
        }
    }

    private fun failStartup(error: Throwable) {
        Log.e(TAG, "Startup component creation failed", error)
        initStage = "Creating application components"
        DiagnosticsLog.record("startup", "Startup component creation failed", error)
        initError = "${error.javaClass.simpleName}: ${error.message ?: "No detail supplied"}"
        _startupState.value = StartupState.FAILED
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.playback_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.playback_channel_desc)
            }
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    companion object {
        private const val TAG = "MawridQuranApp"
        const val CHANNEL_ID = "mawrid_playback"
        lateinit var instance: MawridQuranApp
            private set
    }
}
