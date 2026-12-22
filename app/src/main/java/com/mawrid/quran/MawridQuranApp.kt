package com.mawrid.quran

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.util.Log
import com.mawrid.quran.audio.AudioController
import com.mawrid.quran.data.audio.ChapterAudioRepository
import com.mawrid.quran.data.db.ResourceDatabase
import com.mawrid.quran.data.mushaf.MadinahPack
import com.mawrid.quran.data.mushaf.OrnamentFonts
import com.mawrid.quran.data.db.QuranDatabase
import com.mawrid.quran.data.db.UserDatabase
import com.mawrid.quran.data.prefs.UserPrefsStore
import com.mawrid.quran.data.repository.QuranRepository
import com.mawrid.quran.data.tajweed.TajweedRepository

class MawridQuranApp : Application() {

    @Volatile
    var initError: String? = null
        private set

    lateinit var quranRepository: QuranRepository
        private set
    lateinit var prefsStore: UserPrefsStore
        private set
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
        get() = initError == null && ::quranRepository.isInitialized

    override fun onCreate() {
        super.onCreate()
        instance = this
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            try { java.io.File(filesDir, "last_crash.txt").writeText(e.stackTraceToString()) } catch (_: Throwable) {}
            previous?.uncaughtException(thread, e)
        }
        try {
            prefsStore = UserPrefsStore(this)
            chapterAudioRepository = ChapterAudioRepository(this)
            audioController = AudioController(this, chapterAudioRepository)
            madinahPack = MadinahPack(this, prefsStore)
            ornamentFonts = OrnamentFonts(this)

            val quranDb = QuranDatabase.getInstance(this)
            val userDb = UserDatabase.getInstance(this)
            // Force open so createFromAsset + schema validation run at startup
            val db = quranDb.openHelper.writableDatabase
            val cursor = db.query("SELECT COUNT(*) FROM surahs")
            cursor.moveToFirst()
            val n = cursor.getInt(0)
            cursor.close()
            if (n < 114) {
                throw IllegalStateException("quran_hafs.db has only $n surahs (expected 114). Asset missing or wrong file in APK.")
            }
            Log.i(TAG, "Quran DB open OK ($n surahs)")

            quranRepository = QuranRepository(
                context = this,
                surahDao = quranDb.surahDao(),
                ayahDao = quranDb.ayahDao(),
                bookmarkDao = userDb.bookmarkDao(),
                resourceDao = ResourceDatabase.getInstance(this).resourceDao()
            )
            createNotificationChannel()
        } catch (t: Throwable) {
            Log.e(TAG, "Startup failed", t)
            initError = t.message ?: t.javaClass.simpleName
        }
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
