package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.media.formatBytes
import com.example.media.formatDuration
import com.example.model.CartoonStory
import com.example.model.StoryScene
import com.example.ui.StudioUiState
import com.example.ui.components.GradientStudioButton
import com.example.ui.components.OfflineStudioBanner
import com.example.ui.components.PillTag
import com.example.ui.components.SectionHeader
import com.example.ui.theme.DevanagariFontFamily
import com.example.ui.theme.MomoMint
import java.io.File

@Composable
fun StudioScreen(
    state: StudioUiState,
    onRenderMp4: () -> Unit,
    onCancelRender: () -> Unit,
    onPreviewStoryboard: () -> Unit,
    onPlayMp4: () -> Unit,
    onDownloadMp4: () -> Unit,
    onShareMp4: (File, String) -> Unit,
    onRegenerateStory: () -> Unit,
    onEditScene: (StoryScene) -> Unit,
    onSpeakScene: (StoryScene) -> Unit,
    onGoToCreate: () -> Unit,
    onOpenSetupInfo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val story = state.currentStory
    if (story == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(84.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.MovieCreation,
                            contentDescription = "Empty studio",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }
                Text(
                    text = "Your Studio Is Ready",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Enter a Hindi or English story prompt in Create to build a 3-scene cartoon storyboard and render a real MP4.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                GradientStudioButton(
                    text = "Create First Story",
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = onGoToCreate,
                    modifier = Modifier
                        .width(240.dp)
                        .testTag("go_to_create_button"),
                )
            }
        }
        return
    }

    val renderedFile = story.renderedVideoPath?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
    val hasRealMp4 = renderedFile != null

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Story header card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = story.title,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = DevanagariFontFamily,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = story.prompt,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = DevanagariFontFamily,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    PillTag(
                        text = story.language.nativeLabel,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PillTag(text = story.sourceLabel)
                    if (hasRealMp4) {
                        PillTag(
                            text = "MP4 • ${formatDuration(story.renderedDurationMs)} • ${formatBytes(story.renderedFileSizeBytes)}",
                            containerColor = MomoMint.copy(alpha = 0.16f),
                            contentColor = Color(0xFF047857),
                        )
                    }
                }
            }
        }

        // Honest offline studio status banner
        OfflineStudioBanner(onLearnMore = onOpenSetupInfo)

        // Active MP4 Render Progress Card
        AnimatedVisibility(visible = state.renderProgress.isActive) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("render_progress_card"),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.renderProgress.stageLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = state.renderProgress.detailText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            )
                        }
                        IconButton(
                            onClick = onCancelRender,
                            modifier = Modifier.testTag("cancel_render_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cancel rendering",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { state.renderProgress.fraction.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = Color.White.copy(alpha = 0.65f),
                    )
                    Text(
                        text = "${(state.renderProgress.fraction * 100).toInt().coerceIn(0, 100)}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }

        // Primary Video Controls (Preview, Play, Download MP4, Regenerate)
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    SectionHeader(
                        title = if (hasRealMp4) "MP4 Video Ready" else "Render Real MP4 Video",
                        subtitle = if (hasRealMp4) {
                            "Real H.264/AAC file ready to play, download or share"
                        } else {
                            "Combines all 3 scenes, voice, music, SFX & captions on-device"
                        },
                        modifier = Modifier.weight(1f),
                    )
                    if (hasRealMp4) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "MP4 ready",
                            tint = MomoMint,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }

                // Main Render / Re-render MP4 CTA
                GradientStudioButton(
                    text = if (hasRealMp4) "Re-render MP4 Video" else "Render Real MP4",
                    icon = Icons.Rounded.MovieCreation,
                    enabled = !state.renderProgress.isActive,
                    onClick = onRenderMp4,
                    modifier = Modifier.testTag("render_mp4_button"),
                )

                // Row 1: Preview & Play
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilledTonalButton(
                        onClick = onPreviewStoryboard,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("preview_button"),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Preview")
                    }

                    Button(
                        onClick = onPlayMp4,
                        enabled = hasRealMp4,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("play_mp4_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = Color.White,
                        ),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Play MP4")
                    }
                }

                // Row 2: Download MP4 & Regenerate
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onDownloadMp4,
                        enabled = hasRealMp4,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("download_mp4_button"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            1.2.dp,
                            if (hasRealMp4) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download")
                    }

                    OutlinedButton(
                        onClick = onRegenerateStory,
                        enabled = !state.isGeneratingStory && !state.renderProgress.isActive,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("regenerate_button"),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Regenerate")
                    }
                }

                // Real share button only when a genuine MP4 file exists
                if (renderedFile != null) {
                    FilledTonalButton(
                        onClick = { onShareMp4(renderedFile, story.title) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("share_mp4_button"),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Share Real MP4 File")
                    }
                } else {
                    Text(
                        text = "Play and Download unlock only after a real MP4 file is rendered — no fake previews or download links.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // 3-Scene Storyboard Header
        SectionHeader(
            title = "3-Scene Storyboard",
            subtitle = "Animated storybook backdrops + Momo, Tara, Bholu & Mithi rendered offline",
        )

        story.scenes.forEach { scene ->
            SceneCard(
                scene = scene,
                onEdit = { onEditScene(scene) },
                onSpeak = { onSpeakScene(scene) },
            )
        }

        // Quick tip on audio settings
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        ) {
            Text(
                text = "Audio mix: ${story.voiceStyle.label} voice • ${
                    if (story.enableMusic) "${story.musicMood.label} music" else "No music"
                } • ${if (story.enableSfx) "SFX On" else "SFX Off"} • ${
                    if (story.showCaptions) "Captions Burned In" else "Captions Off"
                }",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun SceneCard(
    scene: StoryScene,
    onEdit: () -> Unit,
    onSpeak: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scene_card_${scene.sceneNumber}"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)),
            ) {
                Image(
                    painter = painterResource(id = scene.backdrop.drawableRes),
                    contentDescription = "Scene ${scene.sceneNumber} ${scene.backdrop.label} backdrop",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x331E1033), Color(0xBB1E1033))
                            )
                        )
                        .padding(12.dp),
                ) {
                    Row(
                        modifier = Modifier.align(Alignment.TopStart),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PillTag(
                            text = "Scene ${scene.sceneNumber}",
                            containerColor = Color(0xFF7C3AED),
                            contentColor = Color.White,
                        )
                        PillTag(
                            text = scene.backdrop.label,
                            containerColor = Color(0xCCFFFFFF),
                            contentColor = Color(0xFF2E1065),
                        )
                    }
                    Row(
                        modifier = Modifier.align(Alignment.TopEnd),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xBB1E1033),
                        ) {
                            IconButton(
                                onClick = onSpeak,
                                modifier = Modifier.testTag("speak_scene_${scene.sceneNumber}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VolumeUp,
                                    contentDescription = "Listen to scene narration",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color(0xBB1E1033),
                        ) {
                            IconButton(
                                onClick = onEdit,
                                modifier = Modifier.testTag("edit_scene_${scene.sceneNumber}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit scene ${scene.sceneNumber}",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }

                    Text(
                        text = scene.title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = DevanagariFontFamily,
                        ),
                        color = Color.White,
                        modifier = Modifier.align(Alignment.BottomStart),
                    )
                }
            }

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = scene.narration,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = DevanagariFontFamily,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )

                if (scene.dialogueLine.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    ) {
                        Text(
                            text = "${scene.dialogueSpeaker}: \"${scene.dialogueLine}\"",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = DevanagariFontFamily,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PillTag(
                        text = "Cast: ${scene.primaryCharacter.displayName} & ${scene.secondaryCharacter.displayName}",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    PillTag(
                        text = "SFX: ${scene.sfxCue}",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
