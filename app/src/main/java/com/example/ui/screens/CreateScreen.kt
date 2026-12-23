package com.example.ui.screens

import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.media.HindiVoiceStatus
import com.example.model.MusicMood
import com.example.model.StoryGenre
import com.example.model.StoryLanguage
import com.example.model.VoiceStyle
import com.example.ui.StudioUiState
import com.example.ui.components.GradientStudioButton
import com.example.ui.components.OfflineStudioBanner
import com.example.ui.components.PillTag
import com.example.ui.components.SectionHeader
import com.example.ui.theme.DevanagariFontFamily
import com.example.ui.theme.MomoMint

private data class StarterIdea(
    val chipLabel: String,
    val prompt: String,
    val language: StoryLanguage,
    val genre: StoryGenre,
)

private val STARTER_IDEAS = listOf(
    StarterIdea(
        chipLabel = "टिमटिमाता तारा",
        prompt = "एक छोटे खरगोश मोमो की कहानी जो रात के टिमटिमाते तारे से दोस्ती करता है",
        language = StoryLanguage.HINDI,
        genre = StoryGenre.BEDTIME,
    ),
    StarterIdea(
        chipLabel = "गुलाबी महल",
        prompt = "गुलाबी महल में दोस्ती और संगीत का प्यारा उत्सव",
        language = StoryLanguage.HINDI,
        genre = StoryGenre.ADVENTURE,
    ),
    StarterIdea(
        chipLabel = "इंद्रधनुष बारिश",
        prompt = "मिठी बिल्ली और भोलू भालू की बारिश और इंद्रधनुष वाली मज़ेदार कहानी",
        language = StoryLanguage.HINDI,
        genre = StoryGenre.COMEDY,
    ),
    StarterIdea(
        chipLabel = "Magic Garden",
        prompt = "Momo the bunny discovers a singing flower garden with her best friend Tara",
        language = StoryLanguage.ENGLISH,
        genre = StoryGenre.MORAL,
    ),
    StarterIdea(
        chipLabel = "Hinglish Fun",
        prompt = "Momo aur Mithi ka purple moon rocket adventure",
        language = StoryLanguage.BILINGUAL,
        genre = StoryGenre.ADVENTURE,
    ),
)

@Composable
fun CreateScreen(
    state: StudioUiState,
    onPromptChange: (String) -> Unit,
    onSelectStarter: (String, StoryLanguage, StoryGenre) -> Unit,
    onSelectLanguage: (StoryLanguage) -> Unit,
    onSelectGenre: (StoryGenre) -> Unit,
    onSelectMusicMood: (MusicMood) -> Unit,
    onPreviewMusicMood: (MusicMood) -> Unit,
    onSelectVoiceStyle: (VoiceStyle) -> Unit,
    onToggleCaptions: (Boolean) -> Unit,
    onToggleMusic: (Boolean) -> Unit,
    onToggleSfx: (Boolean) -> Unit,
    onGenerateClick: () -> Unit,
    onOpenSetupInfo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Hero Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(164.dp)
                .clip(RoundedCornerShape(26.dp)),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_studio_hero),
                contentDescription = "Momo AI Studio dreamy purple and pink banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x552E1065), Color(0xCC3B0764))
                        )
                    )
                    .padding(18.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFEC4899),
                    modifier = Modifier.align(Alignment.TopStart),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MovieCreation,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Offline Cartoon MP4 Studio",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }
                Column(modifier = Modifier.align(Alignment.BottomStart)) {
                    Text(
                        text = "Momo AI Studio",
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color.White,
                    )
                    Text(
                        text = "हिंदी & English animated stories, free voice, music & real MP4 export",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = DevanagariFontFamily),
                        color = Color.White.copy(alpha = 0.92f),
                    )
                }
            }
        }

        // Honest 100% offline status banner
        OfflineStudioBanner(onLearnMore = onOpenSetupInfo)

        // Story Prompt Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Translate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    SectionHeader(
                        title = "Story Idea (हिंदी / English)",
                        subtitle = "Type any idea — scenes, cast & dialogue adapt to your keywords",
                    )
                }

                // Language selector pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StoryLanguage.entries.forEach { lang ->
                        val selected = state.selectedLanguage == lang
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectLanguage(lang) },
                            label = {
                                Text(
                                    text = lang.nativeLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = DevanagariFontFamily,
                                    ),
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("lang_chip_${lang.name.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = Color.White,
                            ),
                        )
                    }
                }

                // Genre pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StoryGenre.entries.forEach { genre ->
                        val selected = state.selectedGenre == genre
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectGenre(genre) },
                            label = {
                                Text(
                                    text = if (state.selectedLanguage == StoryLanguage.HINDI) {
                                        genre.hindiLabel
                                    } else {
                                        genre.label
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = DevanagariFontFamily,
                                    ),
                                )
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                selectedLabelColor = Color.White,
                            ),
                        )
                    }
                }

                OutlinedTextField(
                    value = state.promptText,
                    onValueChange = onPromptChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 108.dp)
                        .testTag("story_prompt_input"),
                    placeholder = {
                        Text(
                            text = "उदाहरण: बारिश में मोमो और मिठी की इंद्रधनुष वाली कहानी…",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = DevanagariFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = DevanagariFontFamily),
                    maxLines = 4,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                )

                Text(
                    text = "Quick Starters",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    STARTER_IDEAS.forEachIndexed { idx, starter ->
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("starter_chip_$idx")
                                .clickable {
                                    onSelectStarter(starter.prompt, starter.language, starter.genre)
                                },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                            ),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = starter.chipLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = DevanagariFontFamily,
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Hindi Voice Pack Status Chip (real TextToSpeech check!)
        HindiVoiceStatusCard(
            status = state.hindiVoiceStatus,
            onInstallVoicePack = {
                runCatching {
                    val intent = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)
                    context.startActivity(intent)
                }
            },
        )

        // Voice, Music & Captions Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionHeader(
                    title = "Voice, Music & Captions",
                    subtitle = "Synthesized locally on your device • Free & offline",
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    VoiceStyle.entries.forEach { voice ->
                        FilterChip(
                            selected = state.selectedVoiceStyle == voice,
                            onClick = { onSelectVoiceStyle(voice) },
                            leadingIcon = {
                                Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(voice.label) },
                            modifier = Modifier.heightIn(min = 48.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White,
                            ),
                        )
                    }
                }

                // Music mood + real tap-to-hear preview
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MusicMood.entries.forEach { mood ->
                        FilterChip(
                            selected = state.selectedMusicMood == mood,
                            onClick = {
                                onSelectMusicMood(mood)
                                onPreviewMusicMood(mood)
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (state.selectedMusicMood == mood) Icons.Rounded.PlayArrow else Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text(mood.label) },
                            modifier = Modifier.heightIn(min = 48.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White,
                            ),
                        )
                    }
                }

                ToggleRow(
                    icon = Icons.Rounded.Subtitles,
                    title = "Auto Subtitles & Captions",
                    subtitle = "Burns Hindi/English captions into the MP4",
                    checked = state.enableCaptions,
                    onCheckedChange = onToggleCaptions,
                    tag = "toggle_captions",
                )
                ToggleRow(
                    icon = Icons.Rounded.MusicNote,
                    title = "Background Music",
                    subtitle = "${state.selectedMusicMood.description} (tap mood to preview)",
                    checked = state.enableMusic,
                    onCheckedChange = onToggleMusic,
                    tag = "toggle_music",
                )
                ToggleRow(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Scene Sound Effects",
                    subtitle = "Sparkles, chimes & playful pop transitions",
                    checked = state.enableSfx,
                    onCheckedChange = onToggleSfx,
                    tag = "toggle_sfx",
                )
            }
        }

        if (state.isGeneratingStory) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Building 3-scene storyboard offline…",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        } else {
            GradientStudioButton(
                text = "Create 3-Scene Story",
                icon = Icons.Rounded.AutoAwesome,
                onClick = onGenerateClick,
                modifier = Modifier.testTag("create_story_button"),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            PillTag(text = "Offline • 4 Characters • Voice • SFX • Real MP4")
        }
    }
}

@Composable
private fun HindiVoiceStatusCard(
    status: HindiVoiceStatus,
    onInstallVoicePack: () -> Unit,
) {
    val (bg, textColor, label, actionText) = when (status) {
        HindiVoiceStatus.INSTALLED -> Quad(
            MomoMint.copy(alpha = 0.14f),
            Color(0xFF065F46),
            "Hindi (hi-IN) on-device voice ready",
            null,
        )
        HindiVoiceStatus.MISSING_PACK -> Quad(
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
            MaterialTheme.colorScheme.onSecondaryContainer,
            "Hindi voice pack missing — tap to install free Android voice data",
            "Install",
        )
        HindiVoiceStatus.TTS_UNAVAILABLE -> Quad(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            "No system TTS engine found — MP4 will still include music, SFX & captions",
            null,
        )
        HindiVoiceStatus.CHECKING -> Quad(
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            MaterialTheme.colorScheme.onSurfaceVariant,
            "Checking on-device Hindi voice pack…",
            null,
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = bg,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (status == HindiVoiceStatus.INSTALLED) Icons.Rounded.CheckCircle else Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = textColor,
                modifier = Modifier.weight(1f),
            )
            if (actionText != null) {
                TextButton(onClick = onInstallVoicePack, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(actionText)
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun ToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
            ),
        )
    }
}
