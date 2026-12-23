package com.example.data.ai

import com.example.model.CartoonCharacter
import com.example.model.CartoonStory
import com.example.model.GenerationResult
import com.example.model.MusicMood
import com.example.model.SceneBackdrop
import com.example.model.StoryGenre
import com.example.model.StoryLanguage
import com.example.model.StoryScene
import com.example.model.VoiceStyle
import kotlinx.coroutines.delay
import java.util.UUID

/**
 * Contract for generating 3-scene Hindi/English cartoon storyboards.
 */
interface StoryGenerator {
    suspend fun generateStoryboard(
        prompt: String,
        language: StoryLanguage,
        genre: StoryGenre,
        musicMood: MusicMood,
        voiceStyle: VoiceStyle,
        variationIndex: Int = 0,
    ): GenerationResult<CartoonStory>
}

/**
 * Smart 100% offline prompt-aware storyboard builder.
 * Runs locally on device with zero internet, zero Firebase, and zero paid APIs.
 * It parses Hindi & English keywords from the user's prompt to select the setting,
 * cast, conflict, moral ending, SFX cues, and weaves the user's topic into all 3 scenes.
 */
class OfflineStoryGenerator : StoryGenerator {

    private enum class StoryTheme {
        FRIENDSHIP, MAGIC_GARDEN, STARRY_NIGHT, PALACE_FESTIVAL,
        JUNGLE_ANIMALS, RAIN_RAINBOW, SPACE_DREAM, KINDNESS_LESSON
    }

    override suspend fun generateStoryboard(
        prompt: String,
        language: StoryLanguage,
        genre: StoryGenre,
        musicMood: MusicMood,
        voiceStyle: VoiceStyle,
        variationIndex: Int,
    ): GenerationResult<CartoonStory> {
        val cleaned = prompt.trim()
        if (cleaned.isEmpty()) {
            return GenerationResult.Error("Please write a story idea in हिंदी or English first.")
        }

        delay(180)

        val theme = detectTheme(cleaned, variationIndex)
        val topic = extractShortTopic(cleaned)
        val cast = pickCast(cleaned, theme, variationIndex)

        val title = when (language) {
            StoryLanguage.HINDI -> buildHindiTitle(theme, genre, variationIndex)
            StoryLanguage.ENGLISH -> buildEnglishTitle(theme, genre, topic, variationIndex)
            StoryLanguage.BILINGUAL -> buildBilingualTitle(theme, genre, variationIndex)
        }

        val scenes = when (language) {
            StoryLanguage.HINDI -> buildHindiScenes(topic, theme, genre, cast, variationIndex)
            StoryLanguage.ENGLISH -> buildEnglishScenes(topic, theme, genre, cast, variationIndex)
            StoryLanguage.BILINGUAL -> buildBilingualScenes(topic, theme, genre, cast, variationIndex)
        }

        return GenerationResult.Success(
            CartoonStory(
                id = UUID.randomUUID().toString(),
                title = title,
                prompt = cleaned,
                language = language,
                genre = genre,
                musicMood = musicMood,
                voiceStyle = voiceStyle,
                scenes = scenes,
                sourceLabel = "Offline Studio • ${genre.label}",
            )
        )
    }

    private fun detectTheme(prompt: String, variationIndex: Int): StoryTheme {
        val p = prompt.lowercase()
        val matched = when {
            p.hasAny("बारिश", "इंद्रधनुष", "rain", "rainbow", "cloud", "बादल", "monsoon", "umbrella") ->
                StoryTheme.RAIN_RAINBOW
            p.hasAny("अंतरिक्ष", "रॉकेट", "चाँद", "space", "rocket", "moon", "planet", "astronaut") ->
                StoryTheme.SPACE_DREAM
            p.hasAny("तारा", "रात", "सपना", "star", "night", "dream", "sleep", "नींद", "firefly") ->
                StoryTheme.STARRY_NIGHT
            p.hasAny("महल", "राजा", "रानी", "त्योहार", "दिवाली", "palace", "king", "queen", "festival", "diwali", "party") ->
                StoryTheme.PALACE_FESTIVAL
            p.hasAny("जंगल", "शेर", "हाथी", "मोर", "बिल्ली", "खरगोश", "jungle", "forest", "lion", "bear", "rabbit", "cat", "animal") ->
                StoryTheme.JUNGLE_ANIMALS
            p.hasAny("जादू", "परी", "फूल", "बगीचा", "magic", "fairy", "garden", "flower", "secret") ->
                StoryTheme.MAGIC_GARDEN
            p.hasAny("सीख", "मदद", "सच्चाई", "दया", "help", "kind", "share", "moral", "lesson", "honest") ->
                StoryTheme.KINDNESS_LESSON
            else -> StoryTheme.FRIENDSHIP
        }
        if (variationIndex == 0) return matched
        val all = StoryTheme.entries
        return all[(matched.ordinal + variationIndex) % all.size]
    }

    private fun pickCast(prompt: String, theme: StoryTheme, variation: Int): List<CartoonCharacter> {
        val p = prompt.lowercase()
        val preferred = mutableListOf<CartoonCharacter>()
        if (p.hasAny("bholu", "भोलू", "भालू", "bear", "lion", "शेर")) preferred.add(CartoonCharacter.BHOLU)
        if (p.hasAny("mithi", "मिठी", "बिल्ली", "kitty", "cat", "pari", "परी")) preferred.add(CartoonCharacter.MITHI)
        if (p.hasAny("tara", "तारा", "चिड़िया", "bird", "star", "starlight")) preferred.add(CartoonCharacter.TARA)
        if (p.hasAny("momo", "मोमो", "खरगोश", "bunny", "rabbit")) preferred.add(CartoonCharacter.MOMO)

        val defaultPool = when (theme) {
            StoryTheme.PALACE_FESTIVAL -> listOf(CartoonCharacter.MITHI, CartoonCharacter.MOMO, CartoonCharacter.BHOLU)
            StoryTheme.STARRY_NIGHT, StoryTheme.SPACE_DREAM -> listOf(CartoonCharacter.MOMO, CartoonCharacter.TARA, CartoonCharacter.MITHI)
            StoryTheme.JUNGLE_ANIMALS -> listOf(CartoonCharacter.BHOLU, CartoonCharacter.MOMO, CartoonCharacter.TARA)
            else -> listOf(CartoonCharacter.MOMO, CartoonCharacter.TARA, CartoonCharacter.BHOLU, CartoonCharacter.MITHI)
        }
        val combined = (preferred + defaultPool).distinct()
        val shift = variation % combined.size
        return List(3) { idx -> combined[(idx + shift) % combined.size] }
    }

    private fun String.hasAny(vararg words: String): Boolean = words.any { this.contains(it) }

    private fun extractShortTopic(prompt: String): String {
        val words = prompt.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return if (words.size <= 6) words.joinToString(" ") else words.take(6).joinToString(" ")
    }

    private fun buildHindiTitle(theme: StoryTheme, genre: StoryGenre, v: Int): String {
        val suffix = if (v > 0) " • भाग ${v + 1}" else ""
        val base = when (theme) {
            StoryTheme.RAIN_RAINBOW -> "इंद्रधनुष और मीठी बारिश"
            StoryTheme.SPACE_DREAM -> "चाँद-तारों की सैर"
            StoryTheme.STARRY_NIGHT -> "टिमटिमाते तारे की मुराद"
            StoryTheme.PALACE_FESTIVAL -> "गुलाबी महल का उत्सव"
            StoryTheme.JUNGLE_ANIMALS -> "जादुई जंगल के दोस्त"
            StoryTheme.MAGIC_GARDEN -> "फूलों वाले जादुई बगीचे में"
            StoryTheme.KINDNESS_LESSON -> "दयालु दिल की जीत"
            StoryTheme.FRIENDSHIP -> "मोमो की प्यारी दोस्ती"
        }
        return if (genre == StoryGenre.COMEDY && v == 0) "मज़ेदार: $base" else "$base$suffix"
    }

    private fun buildEnglishTitle(theme: StoryTheme, genre: StoryGenre, topic: String, v: Int): String {
        val suffix = if (v > 0) " #${v + 1}" else ""
        val base = when (theme) {
            StoryTheme.RAIN_RAINBOW -> "Chasing the Pink Rainbow"
            StoryTheme.SPACE_DREAM -> "Trip to the Purple Moon"
            StoryTheme.STARRY_NIGHT -> "Starlight Wish"
            StoryTheme.PALACE_FESTIVAL -> "Festival at Pink Palace"
            StoryTheme.JUNGLE_ANIMALS -> "Tales of Happy Valley"
            StoryTheme.MAGIC_GARDEN -> "The Singing Flower Garden"
            StoryTheme.KINDNESS_LESSON -> "The Power of Kindness"
            StoryTheme.FRIENDSHIP -> "Sunny Adventure: ${topic.take(18)}"
        }
        return if (genre == StoryGenre.COMEDY && v == 0) "Silly $base" else "$base$suffix"
    }

    private fun buildBilingualTitle(theme: StoryTheme, genre: StoryGenre, v: Int): String {
        val suffix = if (v > 0) " v${v + 1}" else ""
        val base = when (theme) {
            StoryTheme.RAIN_RAINBOW -> "Rainbow और Cute Baarish"
            StoryTheme.SPACE_DREAM -> "Chaand पर Space Masti"
            StoryTheme.STARRY_NIGHT -> "Starry Night का Sapna"
            StoryTheme.PALACE_FESTIVAL -> "Pink Palace की Party"
            StoryTheme.JUNGLE_ANIMALS -> "Happy Jungle के Friends"
            StoryTheme.MAGIC_GARDEN -> "जादुई Magic Garden"
            StoryTheme.KINDNESS_LESSON -> "Kind Dil की Jeet"
            StoryTheme.FRIENDSHIP -> "Momo & Friends ki Dosti"
        }
        return if (genre == StoryGenre.BEDTIME) "$base 🌙$suffix" else "$base$suffix"
    }

    private fun backdropOrder(theme: StoryTheme, genre: StoryGenre, v: Int): List<SceneBackdrop> {
        val base = when {
            genre == StoryGenre.BEDTIME || theme == StoryTheme.STARRY_NIGHT || theme == StoryTheme.SPACE_DREAM ->
                listOf(SceneBackdrop.NIGHT, SceneBackdrop.PALACE, SceneBackdrop.NIGHT)
            theme == StoryTheme.PALACE_FESTIVAL ->
                listOf(SceneBackdrop.PALACE, SceneBackdrop.MEADOW, SceneBackdrop.NIGHT)
            theme == StoryTheme.MAGIC_GARDEN || theme == StoryTheme.RAIN_RAINBOW ->
                listOf(SceneBackdrop.MEADOW, SceneBackdrop.PALACE, SceneBackdrop.MEADOW)
            else ->
                listOf(SceneBackdrop.MEADOW, SceneBackdrop.PALACE, SceneBackdrop.NIGHT)
        }
        return if (v % 2 == 1) base.reversed() else base
    }

    private fun buildHindiScenes(
        topic: String,
        theme: StoryTheme,
        genre: StoryGenre,
        cast: List<CartoonCharacter>,
        v: Int,
    ): List<StoryScene> {
        val bgs = backdropOrder(theme, genre, v)
        val c1 = cast[0]
        val c2 = cast[1]
        val c3 = cast[2]

        val toneLine = when (genre) {
            StoryGenre.COMEDY -> "सब हँसते-हँसते लोटपोट हो गए!"
            StoryGenre.MORAL -> "अच्छी सोच और मदद से हर काम आसान होता है।"
            StoryGenre.BEDTIME -> "धीमी चाँदनी में सबके दिल शांत और खुश थे।"
            StoryGenre.ADVENTURE -> "इस रोमांचक सफ़र में हर पल एक नया सरप्राइज़ था!"
        }

        val moralLine = when (genre) {
            StoryGenre.COMEDY -> "वाह! आज की हँसी सबसे मज़ेदार थी।"
            StoryGenre.MORAL -> "सच्ची दोस्ती और दया ही सबसे बड़ी ताकत है।"
            StoryGenre.BEDTIME -> "अब मीठे सपनों के साथ शुभ रात्रि दोस्तों!"
            StoryGenre.ADVENTURE -> "हिम्मत और टीमवर्क से हम हर सपना जीत सकते हैं!"
        }

        return listOf(
            StoryScene(
                sceneNumber = 1,
                title = "प्यारी शुरुआत",
                visualDescription = "Animated cartoon opening scene in ${bgs[0].label} featuring ${c1.displayName} and ${c2.displayName}.",
                narration = "एक सुंदर दिन ${c1.displayName} और ${c2.displayName} ने सोचा—चलो आज एक कहानी बनाएँ: $topic।",
                dialogueSpeaker = c1.displayName,
                dialogueLine = "अरे सुनो ${c2.displayName}! आज कुछ नया और जादुई करते हैं!",
                subtitleText = "${c1.displayName} ने एक प्यारी नई कहानी की शुरुआत की।",
                backdropName = bgs[0].name,
                primaryCharacterName = c1.name,
                secondaryCharacterName = c2.name,
                sfxCue = if (genre == StoryGenre.COMEDY) "pop" else "sparkle",
                estimatedDurationSec = 6,
            ),
            StoryScene(
                sceneNumber = 2,
                title = "रोमांचक मोड़",
                visualDescription = "Mid-story animated surprise in ${bgs[1].label} with ${c3.displayName} joining ${c1.displayName}.",
                narration = "तभी ${c3.displayName} मुस्कराते हुए आया। $toneLine",
                dialogueSpeaker = c3.displayName,
                dialogueLine = if (genre == StoryGenre.COMEDY) {
                    "ओहो! मेरी टोपी हवा में उड़कर बादलों पर पहुँच गई!"
                } else {
                    "चलो सब मिलकर इस प्यारे सपने को सच बनाएँ!"
                },
                subtitleText = "${c3.displayName} के साथ मिलकर कहानी में जादुई मोड़ आया।",
                backdropName = bgs[1].name,
                primaryCharacterName = c3.name,
                secondaryCharacterName = c1.name,
                sfxCue = "chime",
                estimatedDurationSec = 6,
            ),
            StoryScene(
                sceneNumber = 3,
                title = "खुशियों भरा अंत",
                visualDescription = "Happy ending celebration in ${bgs[2].label} with warm lights and sparkles.",
                narration = "आख़िर में सभी दोस्त साथ झूम उठे। $moralLine",
                dialogueSpeaker = c2.displayName,
                dialogueLine = if (genre == StoryGenre.BEDTIME) {
                    "शुभ रात्रि प्यारे दोस्तों, कल फिर मिलेंगे!"
                } else {
                    "हुर्रे! हमारी कहानी सबको बहुत पसंद आएगी!"
                },
                subtitleText = moralLine,
                backdropName = bgs[2].name,
                primaryCharacterName = c2.name,
                secondaryCharacterName = c1.name,
                sfxCue = "celebrate",
                estimatedDurationSec = 6,
            ),
        )
    }

    private fun buildEnglishScenes(
        topic: String,
        theme: StoryTheme,
        genre: StoryGenre,
        cast: List<CartoonCharacter>,
        v: Int,
    ): List<StoryScene> {
        val bgs = backdropOrder(theme, genre, v)
        val c1 = cast[0]
        val c2 = cast[1]
        val c3 = cast[2]

        val closing = when (genre) {
            StoryGenre.COMEDY -> "Everyone giggled under the bright sparkles!"
            StoryGenre.MORAL -> "Kindness and sharing made the whole valley smile."
            StoryGenre.BEDTIME -> "Soft moonlight tucked the sleepy friends into sweet dreams."
            StoryGenre.ADVENTURE -> "Teamwork and courage turned their big dream into magic!"
        }

        return listOf(
            StoryScene(
                sceneNumber = 1,
                title = "A Bright Start",
                visualDescription = "Opening cartoon scene in ${bgs[0].label} with ${c1.displayName} and ${c2.displayName}.",
                narration = "Once upon a sunny time, ${c1.displayName} told ${c2.displayName} an idea about $topic.",
                dialogueSpeaker = c1.displayName,
                dialogueLine = "Come on ${c2.displayName}! Let us make today a bright adventure.",
                subtitleText = "${c1.displayName} started an exciting cartoon journey.",
                backdropName = bgs[0].name,
                primaryCharacterName = c1.name,
                secondaryCharacterName = c2.name,
                sfxCue = "pop",
                estimatedDurationSec = 6,
            ),
            StoryScene(
                sceneNumber = 2,
                title = "The Fun Twist",
                visualDescription = "Playful mid-scene in ${bgs[1].label} where ${c3.displayName} joins the friends.",
                narration = "Right then, ${c3.displayName} arrived with twinkling music and a clever clue.",
                dialogueSpeaker = c3.displayName,
                dialogueLine = if (genre == StoryGenre.COMEDY) {
                    "Whoa! Who taught the clouds how to tickle my nose?"
                } else {
                    "If we work together, nothing can stop our dream!"
                },
                subtitleText = "${c3.displayName} brought a joyful twist to the story.",
                backdropName = bgs[1].name,
                primaryCharacterName = c3.name,
                secondaryCharacterName = c1.name,
                sfxCue = "sparkle",
                estimatedDurationSec = 6,
            ),
            StoryScene(
                sceneNumber = 3,
                title = "Sweet Ending",
                visualDescription = "Cheerful finale in ${bgs[2].label} under glowing skies.",
                narration = closing,
                dialogueSpeaker = c2.displayName,
                dialogueLine = if (genre == StoryGenre.BEDTIME) {
                    "Goodnight friends, see you in our next happy dream."
                } else {
                    "Hooray! Best story ever—ready to share!"
                },
                subtitleText = closing,
                backdropName = bgs[2].name,
                primaryCharacterName = c2.name,
                secondaryCharacterName = c1.name,
                sfxCue = "celebrate",
                estimatedDurationSec = 6,
            ),
        )
    }

    private fun buildBilingualScenes(
        topic: String,
        theme: StoryTheme,
        genre: StoryGenre,
        cast: List<CartoonCharacter>,
        v: Int,
    ): List<StoryScene> {
        val bgs = backdropOrder(theme, genre, v)
        val c1 = cast[0]
        val c2 = cast[1]
        val c3 = cast[2]

        return listOf(
            StoryScene(
                sceneNumber = 1,
                title = "Cute Shuruaat",
                visualDescription = "Bright cartoon start in ${bgs[0].label}.",
                narration = "Ek pyare din ${c1.displayName} ko ek super idea aaya: $topic!",
                dialogueSpeaker = c1.displayName,
                dialogueLine = "Chalo ${c2.displayName}! Aaj kuch colorful aur magical banate hain!",
                subtitleText = "${c1.displayName} ne super cute kahani shuru ki!",
                backdropName = bgs[0].name,
                primaryCharacterName = c1.name,
                secondaryCharacterName = c2.name,
                sfxCue = "pop",
                estimatedDurationSec = 6,
            ),
            StoryScene(
                sceneNumber = 2,
                title = "Fun Twist",
                visualDescription = "Surprise turn in ${bgs[1].label} with ${c3.displayName}.",
                narration = "Tabhi ${c3.displayName} aaya, aur sabne मिलकर ek mast plan banaya!",
                dialogueSpeaker = c3.displayName,
                dialogueLine = if (genre == StoryGenre.COMEDY) {
                    "Arre wah! Mere dancing steps dekh kar phool bhi hans pade!"
                } else {
                    "Saath milkar kaam karne mein double maza aata hai!"
                },
                subtitleText = "Teamwork se har sapna shine karta hai!",
                backdropName = bgs[1].name,
                primaryCharacterName = c3.name,
                secondaryCharacterName = c1.name,
                sfxCue = "sparkle",
                estimatedDurationSec = 6,
            ),
            StoryScene(
                sceneNumber = 3,
                title = "Happy Ending",
                visualDescription = "Glowing finale in ${bgs[2].label}.",
                narration = "Shaam tak sabne khushiyan baanti, kyunki dosti aur smile hai best magic!",
                dialogueSpeaker = c2.displayName,
                dialogueLine = if (genre == StoryGenre.BEDTIME) {
                    "Goodnight doston, meethi neend aur pyaare sapne!"
                } else {
                    "Yay! Hamari real MP4 cartoon story bilkul ready hai!"
                },
                subtitleText = "Dosti aur smile hai sabse best magic!",
                backdropName = bgs[2].name,
                primaryCharacterName = c2.name,
                secondaryCharacterName = c1.name,
                sfxCue = "celebrate",
                estimatedDurationSec = 6,
            ),
        )
    }
}
