package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.model.CartoonStory
import com.example.model.MusicMood
import com.example.model.StoryGenre
import com.example.model.StoryLanguage
import com.example.model.StoryScene
import com.example.model.VoiceStyle
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "stories")
data class StoryEntity(
    @PrimaryKey val id: String,
    val title: String,
    val prompt: String,
    val languageName: String,
    val genreName: String,
    val musicMoodName: String,
    val voiceStyleName: String,
    val scenesJson: String,
    val sourceLabel: String,
    val showCaptions: Boolean,
    val enableMusic: Boolean,
    val enableSfx: Boolean,
    val renderedVideoPath: String?,
    val renderedDurationMs: Long,
    val renderedFileSizeBytes: Long,
    val createdAtMs: Long,
)

@Dao
interface StoryDao {
    @Query("SELECT * FROM stories ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<StoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: StoryEntity)

    @Query("DELETE FROM stories WHERE id = :storyId")
    suspend fun deleteById(storyId: String)
}

@Database(entities = [StoryEntity::class], version = 2, exportSchema = false)
abstract class MomoDatabase : RoomDatabase() {
    abstract fun storyDao(): StoryDao

    companion object {
        @Volatile
        private var INSTANCE: MomoDatabase? = null

        fun getInstance(context: Context): MomoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MomoDatabase::class.java,
                    "momo_studio.db",
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

class StoryRepository(private val dao: StoryDao) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val sceneListType = Types.newParameterizedType(List::class.java, StoryScene::class.java)
    private val sceneAdapter = moshi.adapter<List<StoryScene>>(sceneListType)

    fun observeStories(): Flow<List<CartoonStory>> = dao.observeAll().map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun saveStory(story: CartoonStory) {
        dao.upsert(story.toEntity())
    }

    suspend fun deleteStory(storyId: String) {
        dao.deleteById(storyId)
    }

    private fun StoryEntity.toDomain(): CartoonStory {
        val parsedScenes = runCatching { sceneAdapter.fromJson(scenesJson).orEmpty() }
            .getOrDefault(emptyList())
        return CartoonStory(
            id = id,
            title = title,
            prompt = prompt,
            language = StoryLanguage.entries.firstOrNull { it.name == languageName }
                ?: StoryLanguage.HINDI,
            genre = StoryGenre.entries.firstOrNull { it.name == genreName }
                ?: StoryGenre.ADVENTURE,
            musicMood = MusicMood.entries.firstOrNull { it.name == musicMoodName }
                ?: MusicMood.PLAYFUL,
            voiceStyle = VoiceStyle.entries.firstOrNull { it.name == voiceStyleName }
                ?: VoiceStyle.STORYTELLER,
            scenes = parsedScenes,
            sourceLabel = sourceLabel,
            showCaptions = showCaptions,
            enableMusic = enableMusic,
            enableSfx = enableSfx,
            renderedVideoPath = renderedVideoPath,
            renderedDurationMs = renderedDurationMs,
            renderedFileSizeBytes = renderedFileSizeBytes,
            createdAtMs = createdAtMs,
        )
    }

    private fun CartoonStory.toEntity(): StoryEntity = StoryEntity(
        id = id,
        title = title,
        prompt = prompt,
        languageName = language.name,
        genreName = genre.name,
        musicMoodName = musicMood.name,
        voiceStyleName = voiceStyle.name,
        scenesJson = sceneAdapter.toJson(scenes),
        sourceLabel = sourceLabel,
        showCaptions = showCaptions,
        enableMusic = enableMusic,
        enableSfx = enableSfx,
        renderedVideoPath = renderedVideoPath,
        renderedDurationMs = renderedDurationMs,
        renderedFileSizeBytes = renderedFileSizeBytes,
        createdAtMs = createdAtMs,
    )
}
