package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.media.CartoonCanvasRenderer
import com.example.media.SceneTimelineSegment
import com.example.media.SubtitleEngine
import com.example.media.formatBytes
import com.example.media.formatDuration
import com.example.model.CartoonCharacter
import com.example.model.CartoonStory
import com.example.model.SceneBackdrop
import com.example.model.StoryScene
import com.example.ui.components.PillTag
import com.example.ui.theme.DevanagariFontFamily
import kotlinx.coroutines.delay
import java.io.File

/**
 * REAL MP4 Video Player using Android VideoView reading the actual rendered .mp4 file on disk.
 */
@Composable
fun RealMp4PlayerDialog(
    story: CartoonStory,
    videoFile: File,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var isPlaying by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(story.renderedDurationMs.coerceAtLeast(1000L)) }

    LaunchedEffect(isPlaying, videoViewRef) {
        while (true) {
            val vv = videoViewRef
            if (vv != null) {
                runCatching {
                    val d = vv.duration.toLong()
                    if (d > 0L) durationMs = d
                    positionMs = vv.currentPosition.toLong().coerceIn(0L, durationMs)
                    isPlaying = vv.isPlaying
                }
            }
            delay(200L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = story.title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = DevanagariFontFamily,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Playing real MP4 • ${formatBytes(videoFile.length())}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_player_button"),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close player")
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(720f / 406f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setVideoURI(Uri.fromFile(videoFile))
                                setOnPreparedListener { mp ->
                                    durationMs = mp.duration.toLong().coerceAtLeast(1000L)
                                    mp.isLooping = true
                                    start()
                                    isPlaying = true
                                }
                                setOnCompletionListener {
                                    isPlaying = false
                                }
                                videoViewRef = this
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // Seek bar & timestamps
                Column {
                    Slider(
                        value = (positionMs.toFloat() / durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f),
                        onValueChange = { frac ->
                            val target = (frac * durationMs).toInt()
                            videoViewRef?.seekTo(target)
                            positionMs = target.toLong()
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.secondary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = formatDuration(positionMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = formatDuration(durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            val vv = videoViewRef ?: return@Button
                            if (vv.isPlaying) {
                                vv.pause()
                                isPlaying = false
                            } else {
                                vv.start()
                                isPlaying = true
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                        ),
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isPlaying) "Pause" else "Play")
                    }
                    FilledTonalButton(
                        onClick = onDownload,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save")
                    }
                    OutlinedButton(
                        onClick = onShare,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share MP4", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

/**
 * Live interactive storyboard preview rendering the exact animated CartoonCanvasRenderer
 * frames so users can preview scenes, animation, characters, and subtitles before encoding MP4.
 */
@Composable
fun StoryboardPreviewDialog(
    story: CartoonStory,
    onRenderMp4: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val renderer = remember(context) { CartoonCanvasRenderer(context) }
    val timeline = remember(story) {
        var cursor = 0L
        val segs = mutableListOf<SceneTimelineSegment>()
        val cues = mutableListOf<com.example.model.SubtitleCue>()
        story.scenes.forEach { scene ->
            val narrDur = 2800L
            val dialDur = if (scene.dialogueLine.isNotBlank()) 2400L else 0L
            val total = narrDur + dialDur + 800L
            val end = cursor + total
            segs.add(
                SceneTimelineSegment(
                    scene = scene,
                    startMs = cursor,
                    endMs = end,
                    narrationEndMs = cursor + narrDur,
                    dialogueStartMs = cursor + narrDur + 200L,
                    dialogueEndMs = cursor + narrDur + 200L + dialDur,
                )
            )
            cues.addAll(
                SubtitleEngine.buildSceneCues(
                    scene = scene,
                    sceneStartMs = cursor + 200L,
                    narrationDurationMs = narrDur,
                    dialogueStartOffsetMs = narrDur + 200L,
                    dialogueDurationMs = dialDur,
                )
            )
            cursor = end
        }
        Triple(segs, cues, cursor.coerceAtLeast(1000L))
    }

    var isPlaying by remember { mutableStateOf(true) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    val previewBitmap = remember { Bitmap.createBitmap(720, 406, Bitmap.Config.ARGB_8888) }
    val previewCanvas = remember(previewBitmap) { Canvas(previewBitmap) }

    LaunchedEffect(isPlaying, timeline) {
        while (isPlaying) {
            delay(66L)
            elapsedMs = (elapsedMs + 66L) % timeline.third
        }
    }

    // Re-draw animated frame whenever elapsedMs changes
    renderer.drawFrame(
        canvas = previewCanvas,
        width = 720,
        height = 406,
        story = story,
        segments = timeline.first,
        cues = timeline.second,
        timeMs = elapsedMs,
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Live Storyboard Preview",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Visual animation draft — render MP4 for voice, music & downloadable file",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close preview")
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(720f / 406f)
                        .clip(RoundedCornerShape(18.dp)),
                ) {
                    Image(
                        bitmap = previewBitmap.asImageBitmap(),
                        contentDescription = "Animated storyboard preview frame",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Slider(
                    value = (elapsedMs.toFloat() / timeline.third.toFloat()).coerceIn(0f, 1f),
                    onValueChange = { frac ->
                        elapsedMs = (frac * timeline.third).toLong()
                    },
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { isPlaying = !isPlaying },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isPlaying) "Pause" else "Resume")
                    }
                    Button(
                        onClick = {
                            onDismiss()
                            onRenderMp4()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                        ),
                    ) {
                        Text("Render Real MP4")
                    }
                }
            }
        }
    }
}

@Composable
fun EditSceneDialog(
    scene: StoryScene,
    onSave: (
        title: String,
        narration: String,
        dialogueLine: String,
        subtitleText: String,
        backdrop: SceneBackdrop,
        primaryCharacter: CartoonCharacter,
        sfxCue: String,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember(scene) { mutableStateOf(scene.title) }
    var narration by remember(scene) { mutableStateOf(scene.narration) }
    var dialogue by remember(scene) { mutableStateOf(scene.dialogueLine) }
    var backdrop by remember(scene) { mutableStateOf(scene.backdrop) }
    var character by remember(scene) { mutableStateOf(scene.primaryCharacter) }
    var sfxCue by remember(scene) { mutableStateOf(scene.sfxCue) }
    val sfxOptions = listOf("pop", "sparkle", "chime", "celebrate")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Edit Scene ${scene.sceneNumber}", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Scene Title") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = DevanagariFontFamily),
                )
                OutlinedTextField(
                    value = narration,
                    onValueChange = { narration = it },
                    label = { Text("Narration (हिंदी / English)") },
                    minLines = 2,
                    maxLines = 4,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = DevanagariFontFamily),
                )
                OutlinedTextField(
                    value = dialogue,
                    onValueChange = { dialogue = it },
                    label = { Text("Character Dialogue") },
                    minLines = 2,
                    maxLines = 3,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = DevanagariFontFamily),
                )

                Text("Backdrop", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SceneBackdrop.entries.forEach { bg ->
                        FilterChip(
                            selected = backdrop == bg,
                            onClick = { backdrop = bg },
                            label = { Text(bg.label) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }

                Text("Lead Character", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CartoonCharacter.entries.forEach { c ->
                        FilterChip(
                            selected = character == c,
                            onClick = { character = c },
                            label = { Text(c.displayName) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }

                Text("Sound Effect", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    sfxOptions.forEach { cue ->
                        FilterChip(
                            selected = sfxCue == cue,
                            onClick = { sfxCue = cue },
                            label = { Text(cue) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, narration, dialogue, narration, backdrop, character, sfxCue) },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Save Scene")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun SetupInfoDialog(
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("About Offline Studio", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StatusCard(
                    title = "Local Storyboard Engine",
                    badge = "100% Offline",
                    body = "Parses your Hindi, English, or Hinglish prompt keywords to pick settings, characters (Momo, Tara, Bholu, Mithi), genre tone, dialogue, and 3 scenes. No internet, login, or Firebase needed.",
                    badgeColor = MaterialTheme.colorScheme.primaryContainer,
                    badgeTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                StatusCard(
                    title = "Voice, Music & Sound Effects",
                    badge = "Free On-Device",
                    body = "Uses Android TextToSpeech for free Hindi/English narration & character voices, plus procedural PCM cartoon music (4 moods) and transition sound effects.",
                    badgeColor = Color(0xFFD1FAE5),
                    badgeTextColor = Color(0xFF065F46),
                )
                StatusCard(
                    title = "Real MP4 Export & Storage",
                    badge = "No Paid APIs",
                    body = "Encodes genuine H.264/AAC .mp4 files with Ken Burns storybook backdrops, animated characters, speech bubbles, and burned-in Devanagari/English captions via MediaCodec + MediaMuxer. Saved locally with Room.",
                    badgeColor = MaterialTheme.colorScheme.secondaryContainer,
                    badgeTextColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Got It")
            }
        },
    )
}

@Composable
private fun StatusCard(
    title: String,
    badge: String,
    body: String,
    badgeColor: Color,
    badgeTextColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(6.dp))
                PillTag(text = badge, containerColor = badgeColor, contentColor = badgeTextColor)
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
