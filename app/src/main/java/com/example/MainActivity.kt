package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.media.VideoExporter
import com.example.model.StudioTab
import com.example.ui.StudioViewModel
import com.example.ui.screens.CreateScreen
import com.example.ui.screens.EditSceneDialog
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.RealMp4PlayerDialog
import com.example.ui.screens.SetupInfoDialog
import com.example.ui.screens.StoryboardPreviewDialog
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.MomoStudioTheme
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MomoStudioTheme {
                MomoStudioApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MomoStudioApp(
    viewModel: StudioViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.errorMessage, state.statusMessage) {
        val msg = state.errorMessage ?: state.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBannerMessages()
        }
    }

    // Smooth BackHandler returning secondary tabs to Create
    BackHandler(enabled = state.activeTab != StudioTab.CREATE) {
        viewModel.selectTab(StudioTab.CREATE)
    }

    val shareMp4: (File, String) -> Unit = { file, title ->
        val intent = VideoExporter.buildShareIntent(context, file, title)
        if (intent != null) {
            context.startActivity(Intent.createChooser(intent, "Share MP4 Cartoon Story"))
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = when (state.activeTab) {
                            StudioTab.CREATE -> "Momo AI Studio"
                            StudioTab.STUDIO -> "Story Studio"
                            StudioTab.LIBRARY -> "My Library"
                        },
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.setShowSetupInfo(true) },
                        modifier = Modifier.testTag("setup_info_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = "About offline studio",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
            ) {
                StudioTab.entries.forEach { tab ->
                    val selected = state.activeTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { viewModel.selectTab(tab) },
                        icon = {
                            val icon = when (tab) {
                                StudioTab.CREATE -> if (selected) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome
                                StudioTab.STUDIO -> if (selected) Icons.Rounded.MovieCreation else Icons.Outlined.MovieCreation
                                StudioTab.LIBRARY -> if (selected) Icons.Rounded.VideoLibrary else Icons.Outlined.VideoLibrary
                            }
                            Icon(
                                imageVector = icon,
                                contentDescription = tab.label,
                                modifier = Modifier.size(22.dp),
                            )
                        },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                        modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                    )
                }
            }
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize(),
            ) {
                when (state.activeTab) {
                    StudioTab.CREATE -> CreateScreen(
                        state = state,
                        onPromptChange = viewModel::updatePrompt,
                        onSelectStarter = viewModel::selectStarterPrompt,
                        onSelectLanguage = viewModel::selectLanguage,
                        onSelectGenre = viewModel::selectGenre,
                        onSelectMusicMood = viewModel::selectMusicMood,
                        onPreviewMusicMood = viewModel::previewMusicMood,
                        onSelectVoiceStyle = viewModel::selectVoiceStyle,
                        onToggleCaptions = viewModel::toggleCaptions,
                        onToggleMusic = viewModel::toggleMusic,
                        onToggleSfx = viewModel::toggleSfx,
                        onGenerateClick = { viewModel.generateStory(regenerate = false) },
                        onOpenSetupInfo = { viewModel.setShowSetupInfo(true) },
                    )

                    StudioTab.STUDIO -> StudioScreen(
                        state = state,
                        onRenderMp4 = viewModel::renderCurrentStoryToMp4,
                        onCancelRender = viewModel::cancelRender,
                        onPreviewStoryboard = { viewModel.setShowStoryboardPreview(true) },
                        onPlayMp4 = viewModel::openRealVideoPlayer,
                        onDownloadMp4 = viewModel::downloadRenderedMp4,
                        onShareMp4 = shareMp4,
                        onRegenerateStory = { viewModel.generateStory(regenerate = true) },
                        onEditScene = viewModel::openSceneEditor,
                        onSpeakScene = viewModel::previewSceneVoice,
                        onGoToCreate = { viewModel.selectTab(StudioTab.CREATE) },
                        onOpenSetupInfo = { viewModel.setShowSetupInfo(true) },
                    )

                    StudioTab.LIBRARY -> LibraryScreen(
                        stories = state.savedStories,
                        onOpenStory = viewModel::openStory,
                        onDeleteStory = viewModel::deleteStory,
                        onGoToCreate = { viewModel.selectTab(StudioTab.CREATE) },
                    )
                }
            }
        }
    }

    // Real MP4 Video Player Modal
    if (state.showVideoPlayer) {
        val story = state.currentStory
        val file = story?.renderedVideoPath?.let(::File)?.takeIf { it.exists() }
        if (story != null && file != null) {
            RealMp4PlayerDialog(
                story = story,
                videoFile = file,
                onDownload = viewModel::downloadRenderedMp4,
                onShare = { shareMp4(file, story.title) },
                onDismiss = viewModel::closeVideoPlayer,
            )
        }
    }

    // Animated Live Storyboard Preview Modal
    if (state.showStoryboardPreview) {
        state.currentStory?.let { story ->
            StoryboardPreviewDialog(
                story = story,
                onRenderMp4 = viewModel::renderCurrentStoryToMp4,
                onDismiss = { viewModel.setShowStoryboardPreview(false) },
            )
        }
    }

    // Scene Editor Modal
    state.editingScene?.let { scene ->
        EditSceneDialog(
            scene = scene,
            onSave = { title, narration, dialogue, subtitle, backdrop, character, sfx ->
                viewModel.saveEditedScene(
                    sceneNumber = scene.sceneNumber,
                    title = title,
                    narration = narration,
                    dialogueLine = dialogue,
                    subtitleText = subtitle,
                    backdrop = backdrop,
                    primaryCharacter = character,
                    sfxCue = sfx,
                )
            },
            onDismiss = viewModel::dismissSceneEditor,
        )
    }

    // Offline Studio Info Modal
    if (state.showSetupInfoDialog) {
        SetupInfoDialog(
            onDismiss = { viewModel.setShowSetupInfo(false) },
        )
    }
}
