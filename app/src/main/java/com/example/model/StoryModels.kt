package com.example.model

import androidx.annotation.DrawableRes
import com.example.R
import com.squareup.moshi.JsonClass

enum class StoryLanguage(val label: String, val nativeLabel: String, val localeTag: String) {
    HINDI("Hindi", "हिंदी", "hi-IN"),
    ENGLISH("English", "English", "en-IN"),
    BILINGUAL("Hinglish / Mix", "हिंदी + EN", "hi-IN"),
}

enum class StoryGenre(val label: String, val hindiLabel: String) {
    ADVENTURE("Adventure", "रोमांच"),
    MORAL("Moral Story", "सीख वाली"),
    COMEDY("Funny", "मज़ेदार"),
    BEDTIME("Bedtime", "लोरी/नींद"),
}

enum class MusicMood(val label: String, val description: String) {
    PLAYFUL("Playful", "Bright cartoon marimba & chimes"),
    DREAMY("Dreamy", "Soft starry bedtime lullaby"),
    ADVENTURE("Adventure", "Upbeat cheerful melody & pops"),
    MAGICAL("Magical", "Twinkling harp sparkles"),
}

enum class VoiceStyle(val label: String, val speechRate: Float, val basePitch: Float) {
    STORYTELLER("Storyteller", 0.94f, 1.02f),
    CUTE_KIDS("Playful Kid", 1.0f, 1.24f),
    WARM_ELDER("Warm Narrator", 0.88f, 0.90f),
}

enum class SceneBackdrop(
    val label: String,
    @DrawableRes val drawableRes: Int,
) {
    MEADOW("Sunny Meadow", R.drawable.img_scene_meadow),
    NIGHT("Starry Village", R.drawable.img_scene_night),
    PALACE("Palace Garden", R.drawable.img_scene_palace),
}

enum class CartoonCharacter(
    val displayName: String,
    val primaryColorHex: Long,
    val accentColorHex: Long,
    val pitchMultiplier: Float,
) {
    MOMO("Momo", 0xFFF472B6, 0xFF7C3AED, 1.18f),
    TARA("Tara", 0xFFA855F7, 0xFFFBBF24, 1.28f),
    BHOLU("Bholu", 0xFF8B5CF6, 0xFFFB7185, 0.85f),
    MITHI("Mithi", 0xFFEC4899, 0xFF34D399, 1.32f),
}

@JsonClass(generateAdapter = true)
data class StoryScene(
    val sceneNumber: Int,
    val title: String,
    val visualDescription: String,
    val narration: String,
    val dialogueSpeaker: String,
    val dialogueLine: String,
    val subtitleText: String,
    val backdropName: String = SceneBackdrop.MEADOW.name,
    val primaryCharacterName: String = CartoonCharacter.MOMO.name,
    val secondaryCharacterName: String = CartoonCharacter.TARA.name,
    val sfxCue: String = "sparkle",
    val estimatedDurationSec: Int = 5,
) {
    val backdrop: SceneBackdrop
        get() = SceneBackdrop.entries.firstOrNull { it.name == backdropName } ?: SceneBackdrop.MEADOW

    val primaryCharacter: CartoonCharacter
        get() = CartoonCharacter.entries.firstOrNull { it.name == primaryCharacterName }
            ?: CartoonCharacter.MOMO

    val secondaryCharacter: CartoonCharacter
        get() = CartoonCharacter.entries.firstOrNull { it.name == secondaryCharacterName }
            ?: CartoonCharacter.TARA
}

data class CartoonStory(
    val id: String,
    val title: String,
    val prompt: String,
    val language: StoryLanguage,
    val genre: StoryGenre = StoryGenre.ADVENTURE,
    val musicMood: MusicMood,
    val voiceStyle: VoiceStyle,
    val scenes: List<StoryScene>,
    val sourceLabel: String = "Offline Studio Engine",
    val showCaptions: Boolean = true,
    val enableMusic: Boolean = true,
    val enableSfx: Boolean = true,
    val renderedVideoPath: String? = null,
    val renderedDurationMs: Long = 0L,
    val renderedFileSizeBytes: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis(),
)

data class SubtitleCue(
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val speaker: String? = null,
)

data class RenderProgress(
    val isActive: Boolean = false,
    val stageLabel: String = "",
    val fraction: Float = 0f,
    val detailText: String = "",
)

enum class StudioTab(val label: String) {
    CREATE("Create"),
    STUDIO("Studio"),
    LIBRARY("Library"),
}

sealed interface GenerationResult<out T> {
    data class Success<T>(val data: T) : GenerationResult<T>
    data class Error(val message: String) : GenerationResult<Nothing>
}
