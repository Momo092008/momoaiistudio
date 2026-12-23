package com.example.ui

import android.app.Application
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.OfflineStoryGenerator
import com.example.data.ai.StoryGenerator
import com.example.data.local.MomoDatabase
import com.example.data.local.StoryRepository
import com.example.media.HindiVoiceStatus
import com.example.media.Mp4VideoRenderer
import com.example.media.MusicPreviewPlayer
import com.example.media.VideoExporter
import com.example.media.VoiceAvailabilityChecker
import com.example.model.CartoonCharacter
import com.example.model.CartoonStory
import com.example.model.GenerationResult
import com.example.model.MusicMood
import com.example.model.RenderProgress
import com.example.model.SceneBackdrop
import com.example.model.StoryGenre
import com.example.model.StoryLanguage
import com.example.model.StoryScene
import com.example.model.StudioTab
import com.example.model.VoiceStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

data class StudioUiState(
    val activeTab: StudioTab = StudioTab.CREATE,
    val promptText: String = "",
    val selectedLanguage: StoryLanguage = StoryLanguage.HINDI,
    val selectedGenre: StoryGenre = StoryGenre.ADVENTURE,
    val selectedMusicMood: MusicMood = MusicMood.PLAYFUL,
    val selectedVoiceStyle: VoiceStyle = VoiceStyle.STORYTELLER,
    val enableCaptions: Boolean = true,
    val enableMusic: Boolean = true,
    val enableSfx: Boolean = true,
    val isGeneratingStory: Boolean = false,
    val currentStory: CartoonStory? = null,
    val savedStories: List<CartoonStory> = emptyList(),
    val renderProgress: RenderProgress = RenderProgress(),
    val lastRenderNote: String? = null,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val hindiVoiceStatus: HindiVoiceStatus = HindiVoiceStatus.CHECKING,
    val showSetupInfoDialog: Boolean = false,
    val showStoryboardPreview: Boolean = false,
    val showVideoPlayer: Boolean = false,
    val editingScene: StoryScene? = null,
    val variationCounter: Int = 0,
    val isSpeakingSample: Boolean = false,
)

class StudioViewModel @JvmOverloads constructor(
    application: Application,
    private val storyGenerator: StoryGenerator = OfflineStoryGenerator(),
    private val storyRepository: StoryRepository = StoryRepository(
        MomoDatabase.getInstance(application).storyDao()
    ),
    private val mp4Renderer: Mp4VideoRenderer = Mp4VideoRenderer(application),
) : AndroidViewModel(application) {

    private val tag = "StudioViewModel"
    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private var renderJob: Job? = null
    private var sampleTts: TextToSpeech? = null

    init {
        viewModelScope.launch {
            storyRepository.observeStories().collect { list ->
                _uiState.update { state ->
                    val refreshedCurrent = state.currentStory?.let { curr ->
                        list.firstOrNull { it.id == curr.id } ?: curr
                    }
                    state.copy(savedStories = list, currentStory = refreshedCurrent)
                }
            }
        }
        refreshHindiVoiceStatus()
    }

    fun refreshHindiVoiceStatus() {
        viewModelScope.launch {
            val status = VoiceAvailabilityChecker.checkHindiVoice(getApplication())
            _uiState.update { it.copy(hindiVoiceStatus = status) }
        }
    }

    fun selectTab(tab: StudioTab) {
        _uiState.update { it.copy(activeTab = tab, errorMessage = null) }
    }

    fun updatePrompt(text: String) {
        _uiState.update { it.copy(promptText = text, errorMessage = null) }
    }

    fun selectStarterPrompt(prompt: String, language: StoryLanguage, genre: StoryGenre) {
        _uiState.update {
            it.copy(
                promptText = prompt,
                selectedLanguage = language,
                selectedGenre = genre,
                errorMessage = null,
            )
        }
    }

    fun selectLanguage(language: StoryLanguage) {
        _uiState.update { it.copy(selectedLanguage = language) }
    }

    fun selectGenre(genre: StoryGenre) {
        _uiState.update { it.copy(selectedGenre = genre) }
    }

    fun selectMusicMood(mood: MusicMood) {
        _uiState.update { state ->
            val updatedStory = state.currentStory?.copy(musicMood = mood)
            if (updatedStory != null) saveAsync(updatedStory)
            state.copy(selectedMusicMood = mood, currentStory = updatedStory)
        }
    }

    fun previewMusicMood(mood: MusicMood) {
        viewModelScope.launch {
            MusicPreviewPlayer.playPreview(mood, durationMs = 2200L)
        }
    }

    fun selectVoiceStyle(voiceStyle: VoiceStyle) {
        _uiState.update { state ->
            val updatedStory = state.currentStory?.copy(voiceStyle = voiceStyle)
            if (updatedStory != null) saveAsync(updatedStory)
            state.copy(selectedVoiceStyle = voiceStyle, currentStory = updatedStory)
        }
    }

    fun toggleCaptions(enabled: Boolean) {
        _uiState.update { state ->
            val updatedStory = state.currentStory?.copy(showCaptions = enabled)
            if (updatedStory != null) saveAsync(updatedStory)
            state.copy(enableCaptions = enabled, currentStory = updatedStory)
        }
    }

    fun toggleMusic(enabled: Boolean) {
        _uiState.update { state ->
            val updatedStory = state.currentStory?.copy(enableMusic = enabled)
            if (updatedStory != null) saveAsync(updatedStory)
            state.copy(enableMusic = enabled, currentStory = updatedStory)
        }
    }

    fun toggleSfx(enabled: Boolean) {
        _uiState.update { state ->
            val updatedStory = state.currentStory?.copy(enableSfx = enabled)
            if (updatedStory != null) saveAsync(updatedStory)
            state.copy(enableSfx = enabled, currentStory = updatedStory)
        }
    }

    fun generateStory(regenerate: Boolean = false) {
        val state = _uiState.value
        val prompt = if (regenerate && state.currentStory != null) {
            state.currentStory.prompt
        } else {
            state.promptText
        }

        if (prompt.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter a story idea in हिंदी or English.") }
            return
        }

        val nextVariation = if (regenerate) state.variationCounter + 1 else 0

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGeneratingStory = true,
                    errorMessage = null,
                    statusMessage = null,
                    variationCounter = nextVariation,
                )
            }
            try {
                when (
                    val result = storyGenerator.generateStoryboard(
                        prompt = prompt,
                        language = state.selectedLanguage,
                        genre = state.selectedGenre,
                        musicMood = state.selectedMusicMood,
                        voiceStyle = state.selectedVoiceStyle,
                        variationIndex = nextVariation,
                    )
                ) {
                    is GenerationResult.Success -> {
                        val prepared = result.data.copy(
                            showCaptions = state.enableCaptions,
                            enableMusic = state.enableMusic,
                            enableSfx = state.enableSfx,
                        )
                        storyRepository.saveStory(prepared)
                        _uiState.update {
                            it.copy(
                                isGeneratingStory = false,
                                currentStory = prepared,
                                activeTab = StudioTab.STUDIO,
                                lastRenderNote = null,
                                statusMessage = if (regenerate) {
                                    "Story regenerated offline (Variation #${nextVariation + 1})!"
                                } else {
                                    "3-scene cartoon storyboard ready! Tap Render Real MP4."
                                },
                            )
                        }
                    }

                    is GenerationResult.Error -> {
                        _uiState.update {
                            it.copy(isGeneratingStory = false, errorMessage = result.message)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(tag, "Story generation failed", e)
                _uiState.update {
                    it.copy(
                        isGeneratingStory = false,
                        errorMessage = e.localizedMessage ?: "Failed to create story.",
                    )
                }
            }
        }
    }

    fun renderCurrentStoryToMp4() {
        val story = _uiState.value.currentStory ?: run {
            _uiState.update { it.copy(errorMessage = "Generate a story first before rendering.") }
            return
        }
        if (renderJob?.isActive == true) return

        MusicPreviewPlayer.stop()
        renderJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    errorMessage = null,
                    statusMessage = null,
                    renderProgress = RenderProgress(
                        isActive = true,
                        stageLabel = "Starting Offline MP4 Studio…",
                        fraction = 0.02f,
                        detailText = "Preparing 3 scenes, voice, music & captions",
                    ),
                )
            }
            try {
                val result = mp4Renderer.renderStoryToMp4(story) { progress ->
                    _uiState.update { it.copy(renderProgress = progress) }
                }
                val updated = story.copy(
                    renderedVideoPath = result.file.absolutePath,
                    renderedDurationMs = result.durationMs,
                    renderedFileSizeBytes = result.fileSizeBytes,
                )
                storyRepository.saveStory(updated)

                val voiceNote = when {
                    !result.ttsAvailable ->
                        "MP4 rendered! Note: On-device TTS was unavailable, so audio uses music, SFX & captions."
                    story.language == StoryLanguage.HINDI && !result.usedHindiVoice ->
                        "MP4 rendered! Install Hindi voice data in Android settings for Hindi speech."
                    else ->
                        "Real H.264/AAC MP4 rendered offline with voice, music, SFX & captions!"
                }

                _uiState.update {
                    it.copy(
                        currentStory = updated,
                        renderProgress = RenderProgress(isActive = false, fraction = 1f, stageLabel = "MP4 Ready!"),
                        lastRenderNote = voiceNote,
                        statusMessage = voiceNote,
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(renderProgress = RenderProgress()) }
                throw e
            } catch (e: Exception) {
                Log.e(tag, "MP4 rendering failed", e)
                _uiState.update {
                    it.copy(
                        renderProgress = RenderProgress(),
                        errorMessage = e.localizedMessage
                            ?: "Could not render MP4 on this device. Please try again.",
                    )
                }
            }
        }
    }

    fun cancelRender() {
        renderJob?.cancel()
        renderJob = null
        _uiState.update {
            it.copy(
                renderProgress = RenderProgress(),
                statusMessage = "Rendering cancelled.",
            )
        }
    }

    fun downloadRenderedMp4() {
        val story = _uiState.value.currentStory ?: return
        val path = story.renderedVideoPath
        if (path.isNullOrBlank() || !File(path).exists()) {
            _uiState.update {
                it.copy(errorMessage = "Please render the MP4 video first before downloading.")
            }
            return
        }
        viewModelScope.launch {
            val outcome = VideoExporter.saveToGallery(getApplication(), File(path), story.title)
            _uiState.update {
                if (outcome.success) {
                    it.copy(statusMessage = outcome.message, errorMessage = null)
                } else {
                    it.copy(errorMessage = outcome.message)
                }
            }
        }
    }

    fun previewSceneVoice(scene: StoryScene) {
        val state = _uiState.value
        stopSampleSpeech()
        MusicPreviewPlayer.stop()
        _uiState.update { it.copy(isSpeakingSample = true, statusMessage = null) }

        sampleTts = TextToSpeech(getApplication()) { status ->
            val engine = sampleTts
            if (status != TextToSpeech.SUCCESS || engine == null) {
                _uiState.update {
                    it.copy(
                        isSpeakingSample = false,
                        errorMessage = "On-device Text-to-Speech is not available on this device.",
                    )
                }
                return@TextToSpeech
            }
            val locale = if (state.selectedLanguage == StoryLanguage.ENGLISH) {
                Locale.forLanguageTag("en-IN")
            } else {
                Locale.forLanguageTag("hi-IN")
            }
            val res = engine.setLanguage(locale)
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.US)
            }
            engine.setSpeechRate(state.selectedVoiceStyle.speechRate)
            engine.setPitch(state.selectedVoiceStyle.basePitch)
            val speech = buildString {
                append(scene.narration)
                if (scene.dialogueLine.isNotBlank()) {
                    append(". ")
                    append(scene.dialogueLine)
                }
            }
            engine.speak(speech, TextToSpeech.QUEUE_FLUSH, null, "preview_${scene.sceneNumber}")
            _uiState.update { it.copy(isSpeakingSample = false) }
        }
    }

    fun stopSampleSpeech() {
        runCatching { sampleTts?.stop() }
        runCatching { sampleTts?.shutdown() }
        sampleTts = null
        _uiState.update { it.copy(isSpeakingSample = false) }
    }

    fun openStory(story: CartoonStory) {
        _uiState.update {
            it.copy(
                currentStory = story,
                promptText = story.prompt,
                selectedLanguage = story.language,
                selectedGenre = story.genre,
                selectedMusicMood = story.musicMood,
                selectedVoiceStyle = story.voiceStyle,
                enableCaptions = story.showCaptions,
                enableMusic = story.enableMusic,
                enableSfx = story.enableSfx,
                activeTab = StudioTab.STUDIO,
                errorMessage = null,
            )
        }
    }

    fun deleteStory(story: CartoonStory) {
        viewModelScope.launch {
            story.renderedVideoPath?.let { path ->
                runCatching { File(path).delete() }
            }
            storyRepository.deleteStory(story.id)
            _uiState.update { state ->
                val clearedCurrent = if (state.currentStory?.id == story.id) null else state.currentStory
                state.copy(currentStory = clearedCurrent, statusMessage = "Deleted \"${story.title}\"")
            }
        }
    }

    fun openSceneEditor(scene: StoryScene) {
        _uiState.update { it.copy(editingScene = scene) }
    }

    fun dismissSceneEditor() {
        _uiState.update { it.copy(editingScene = null) }
    }

    fun saveEditedScene(
        sceneNumber: Int,
        title: String,
        narration: String,
        dialogueLine: String,
        subtitleText: String,
        backdrop: SceneBackdrop,
        primaryCharacter: CartoonCharacter,
        sfxCue: String,
    ) {
        val story = _uiState.value.currentStory ?: return
        val updatedScenes = story.scenes.map { scene ->
            if (scene.sceneNumber == sceneNumber) {
                scene.copy(
                    title = title.trim().ifBlank { scene.title },
                    narration = narration.trim(),
                    dialogueLine = dialogueLine.trim(),
                    dialogueSpeaker = primaryCharacter.displayName,
                    subtitleText = subtitleText.trim().ifBlank { narration.trim() },
                    backdropName = backdrop.name,
                    primaryCharacterName = primaryCharacter.name,
                    sfxCue = sfxCue,
                )
            } else {
                scene
            }
        }
        val updatedStory = story.copy(
            scenes = updatedScenes,
            renderedVideoPath = null,
            renderedDurationMs = 0L,
            renderedFileSizeBytes = 0L,
        )
        saveAsync(updatedStory)
        _uiState.update {
            it.copy(
                currentStory = updatedStory,
                editingScene = null,
                statusMessage = "Scene $sceneNumber saved. Tap Render Real MP4 to update video.",
            )
        }
    }

    fun setShowSetupInfo(show: Boolean) {
        _uiState.update { it.copy(showSetupInfoDialog = show) }
    }

    fun setShowStoryboardPreview(show: Boolean) {
        _uiState.update { it.copy(showStoryboardPreview = show) }
    }

    fun openRealVideoPlayer() {
        val path = _uiState.value.currentStory?.renderedVideoPath
        if (path.isNullOrBlank() || !File(path).exists()) {
            _uiState.update {
                it.copy(errorMessage = "No MP4 file rendered yet. Tap 'Render Real MP4' first!")
            }
            return
        }
        _uiState.update { it.copy(showVideoPlayer = true, errorMessage = null) }
    }

    fun closeVideoPlayer() {
        _uiState.update { it.copy(showVideoPlayer = false) }
    }

    fun clearBannerMessages() {
        _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    private fun saveAsync(story: CartoonStory) {
        viewModelScope.launch {
            storyRepository.saveStory(story)
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopSampleSpeech()
        MusicPreviewPlayer.stop()
    }
}
