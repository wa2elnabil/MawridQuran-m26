package com.mawrid.quran.audio
import com.mawrid.quran.domain.model.RepeatScope
import com.mawrid.quran.domain.model.RepeatMode
import com.mawrid.quran.domain.model.RepeatSettings
import org.junit.Assert.assertEquals
import org.junit.Test
class PlayRequestTest {
    private fun req(scope: RepeatScope, mode: RepeatMode=RepeatMode.OFF, count: Int=3,
        tapped: Int=4, ayahCount: Int=10, from: Int=2, to: Int=6, speed: Float=1f) =
        PlayRequest(2,"Al-Baqarah",ayahCount,"test",tapped,
            RepeatSettings(scope,mode,count,0,from,to),speed)
    @Test fun defaultPlaybackScopeIsCurrentSurah() {
        val r = PlayRequest(2, "Al-Baqarah", 10, "test", 4).resolved()
        assertEquals(1, r.startAyah)
        assertEquals(10, r.endAyah)
    }
    @Test fun ayahScopeUsesTappedAyah() {
        val r=req(RepeatScope.AYAH).resolved()
        assertEquals(4,r.startAyah); assertEquals(4,r.endAyah); assertEquals(1,r.plays)
    }
    @Test fun rangeIsClamped() {
        val r=req(RepeatScope.RANGE,from=-5,to=99).resolved()
        assertEquals(1,r.startAyah); assertEquals(10,r.endAyah)
    }
    @Test fun rangeEndCannotPrecedeStart() {
        val r=req(RepeatScope.RANGE,from=7,to=3).resolved()
        assertEquals(7,r.startAyah); assertEquals(7,r.endAyah)
    }
    @Test fun surahStartsAtFirstAyah() {
        val r=req(RepeatScope.SURAH,tapped=8).resolved()
        assertEquals(1,r.startAyah); assertEquals(10,r.endAyah)
    }
    @Test fun juzKeepsCrossSurahPlaylist() {
        val items=listOf(PlaybackAyah(2,141,"Al-Baqarah",286),PlaybackAyah(3,1,"Ali Imran",200))
        val r=req(RepeatScope.JUZ).copy(playlist=items).resolved()
        assertEquals(items,r.playlist); assertEquals(141,r.startAyah)
    }
    @Test fun repeatPolicyIsIndependentOfScope() {
        assertEquals(1,req(RepeatScope.SURAH).plays)
        assertEquals(3,req(RepeatScope.SURAH,RepeatMode.CURRENT_SCOPE).plays)
        assertEquals(3,req(RepeatScope.RANGE,RepeatMode.EACH_AYAH).plays)
    }
    @Test fun infiniteRepeatIsPreserved() {
        assertEquals(RepeatSettings.INFINITE,req(RepeatScope.AYAH,RepeatMode.EACH_AYAH,RepeatSettings.INFINITE).plays)
    }
    @Test fun speedIsClamped() {
        assertEquals(0.5f,req(RepeatScope.AYAH,speed=0.1f).resolved().speed)
        assertEquals(2f,req(RepeatScope.AYAH,speed=3f).resolved().speed)
    }
}
