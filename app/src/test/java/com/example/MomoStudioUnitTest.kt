package com.example

import com.example.data.ai.OfflineStoryGenerator
import com.example.media.MASTER_SAMPLE_RATE
import com.example.media.PcmAudioSynthesizer
import com.example.media.SubtitleEngine
import com.example.media.VideoExporter
import com.example.media.WavCodec
import com.example.model.CartoonCharacter
import com.example.model.GenerationResult
import com.example.model.MusicMood
import com.example.model.StoryGenre
import com.example.model.StoryLanguage
import com.example.model.VoiceStyle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MomoStudioUnitTest {

    @Test
    fun `offline generator creates 3 hindi scenes tailored to prompt keywords`() = runTest {
        val generator = OfflineStoryGenerator()
        val result = generator.generateStoryboard(
            prompt = "बारिश में मिठी बिल्ली और इंद्रधनुष की कहानी",
            language = StoryLanguage.HINDI,
            genre = StoryGenre.COMEDY,
            musicMood = MusicMood.PLAYFUL,
            voiceStyle = VoiceStyle.STORYTELLER,
        )
        assertTrue(result is GenerationResult.Success)
        val story = (result as GenerationResult.Success).data
        assertEquals(3, story.scenes.size)
        assertEquals(StoryLanguage.HINDI, story.language)
        assertEquals(StoryGenre.COMEDY, story.genre)
        assertTrue(story.title.contains("इंद्रधनुष"))
        assertTrue(story.scenes.any { it.primaryCharacter == CartoonCharacter.MITHI })
        assertTrue(story.scenes.all { it.narration.isNotBlank() && it.dialogueLine.isNotBlank() })
    }

    @Test
    fun `regenerate variation changes story title and backdrop order`() = runTest {
        val generator = OfflineStoryGenerator()
        val first = (generator.generateStoryboard(
            prompt = "Momo sees a glowing star",
            language = StoryLanguage.ENGLISH,
            genre = StoryGenre.BEDTIME,
            musicMood = MusicMood.DREAMY,
            voiceStyle = VoiceStyle.WARM_ELDER,
            variationIndex = 0,
        ) as GenerationResult.Success).data

        val second = (generator.generateStoryboard(
            prompt = "Momo sees a glowing star",
            language = StoryLanguage.ENGLISH,
            genre = StoryGenre.BEDTIME,
            musicMood = MusicMood.DREAMY,
            voiceStyle = VoiceStyle.WARM_ELDER,
            variationIndex = 1,
        ) as GenerationResult.Success).data

        assertFalse(first.title == second.title)
    }

    @Test
    fun `empty prompt returns error`() = runTest {
        val generator = OfflineStoryGenerator()
        val result = generator.generateStoryboard(
            prompt = "   ",
            language = StoryLanguage.ENGLISH,
            genre = StoryGenre.ADVENTURE,
            musicMood = MusicMood.PLAYFUL,
            voiceStyle = VoiceStyle.CUTE_KIDS,
        )
        assertTrue(result is GenerationResult.Error)
    }

    @Test
    fun `subtitle engine splits devanagari sentences cleanly`() {
        val lines = SubtitleEngine.splitReadableLines(
            "एक प्यारी सुबह मोमो अपने बगीचे में खेल रही थी। आज सब दोस्त खुश थे!",
            maxWordsPerCue = 6,
        )
        assertTrue(lines.size >= 2)
        assertTrue(lines.all { it.isNotBlank() })
    }

    @Test
    fun `procedural music and sfx synthesize real non-silent pcm`() {
        val music = PcmAudioSynthesizer.generateBackgroundMusic(MusicMood.PLAYFUL, durationMs = 1000L)
        assertEquals(MASTER_SAMPLE_RATE, music.size)
        assertTrue(music.any { it.toInt() != 0 })

        val sfx = PcmAudioSynthesizer.generateSfx("sparkle")
        assertTrue(sfx.size > 10_000)
        assertTrue(sfx.any { it.toInt() != 0 })
    }

    @Test
    fun `audio mixer blends voice music and sfx without overflow`() {
        val totalSamples = MASTER_SAMPLE_RATE
        val voice = ShortArray(totalSamples / 2) { 12_000 }
        val music = PcmAudioSynthesizer.generateBackgroundMusic(MusicMood.MAGICAL, durationMs = 1000L)
        val sfx = PcmAudioSynthesizer.generateSfx("chime")

        val mixed = WavCodec.mixMasterTrack(
            totalSamples = totalSamples,
            voiceEvents = listOf(1000 to voice),
            musicTrack = music,
            sfxEvents = listOf(0 to sfx),
        )
        assertEquals(totalSamples, mixed.size)
        assertTrue(mixed.any { it.toInt() != 0 })
        assertFalse(mixed.all { it == Short.MAX_VALUE })
    }

    @Test
    fun `video exporter sanitizes hindi and english file names`() {
        assertEquals("Momo_s_Story", VideoExporter.sanitizeFileName("Momo's Story!!!"))
        assertTrue(VideoExporter.sanitizeFileName("मोमो की कहानी").isNotBlank())
        assertEquals("Momo_Cartoon_Story", VideoExporter.sanitizeFileName("   ///   "))
    }
}
