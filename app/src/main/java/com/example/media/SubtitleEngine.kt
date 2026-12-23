package com.example.media

import com.example.model.StoryScene
import com.example.model.SubtitleCue

object SubtitleEngine {

    /**
     * Breaks a scene's narration and dialogue into readable timed subtitle cues aligned to
     * the actual audio durations (in milliseconds).
     */
    fun buildSceneCues(
        scene: StoryScene,
        sceneStartMs: Long,
        narrationDurationMs: Long,
        dialogueStartOffsetMs: Long,
        dialogueDurationMs: Long,
    ): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()

        val narrationText = scene.narration.trim()
        if (narrationText.isNotEmpty() && narrationDurationMs > 0L) {
            val parts = splitReadableLines(narrationText, maxWordsPerCue = 7)
            val totalWeight = parts.sumOf { it.length.coerceAtLeast(1) }.toDouble()
            var cursor = sceneStartMs
            parts.forEachIndexed { index, part ->
                val remainingEnd = sceneStartMs + narrationDurationMs
                val end = if (index == parts.lastIndex) {
                    remainingEnd
                } else {
                    val share = ((part.length.coerceAtLeast(1) / totalWeight) * narrationDurationMs).toLong()
                    (cursor + share.coerceAtLeast(600L)).coerceAtMost(remainingEnd)
                }
                if (end > cursor) {
                    cues.add(SubtitleCue(text = part, startMs = cursor, endMs = end, speaker = null))
                }
                cursor = end
            }
        }

        val dialogueText = scene.dialogueLine.trim()
        if (dialogueText.isNotEmpty() && dialogueDurationMs > 0L) {
            val parts = splitReadableLines(dialogueText, maxWordsPerCue = 7)
            val dialogueStart = sceneStartMs + dialogueStartOffsetMs
            val totalWeight = parts.sumOf { it.length.coerceAtLeast(1) }.toDouble()
            var cursor = dialogueStart
            parts.forEachIndexed { index, part ->
                val remainingEnd = dialogueStart + dialogueDurationMs
                val end = if (index == parts.lastIndex) {
                    remainingEnd
                } else {
                    val share = ((part.length.coerceAtLeast(1) / totalWeight) * dialogueDurationMs).toLong()
                    (cursor + share.coerceAtLeast(600L)).coerceAtMost(remainingEnd)
                }
                if (end > cursor) {
                    cues.add(
                        SubtitleCue(
                            text = "${scene.dialogueSpeaker}: \"$part\"",
                            startMs = cursor,
                            endMs = end,
                            speaker = scene.dialogueSpeaker,
                        )
                    )
                }
                cursor = end
            }
        }

        if (cues.isEmpty() && scene.subtitleText.isNotBlank()) {
            cues.add(
                SubtitleCue(
                    text = scene.subtitleText.trim(),
                    startMs = sceneStartMs,
                    endMs = sceneStartMs + (scene.estimatedDurationSec * 1000L),
                )
            )
        }

        return cues
    }

    /**
     * Splits Hindi (Devanagari danda `।`) or English sentences into crisp subtitle lines.
     */
    fun splitReadableLines(text: String, maxWordsPerCue: Int = 7): List<String> {
        val normalized = text.replace(Regex("\\s+"), " ").trim()
        if (normalized.isEmpty()) return emptyList()

        val clauses = normalized
            .split(Regex("(?<=[।.!?])\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val output = mutableListOf<String>()
        for (clause in clauses) {
            val words = clause.split(" ").filter { it.isNotBlank() }
            if (words.size <= maxWordsPerCue) {
                output.add(clause)
            } else {
                var i = 0
                while (i < words.size) {
                    val end = (i + maxWordsPerCue).coerceAtMost(words.size)
                    output.add(words.subList(i, end).joinToString(" "))
                    i = end
                }
            }
        }
        return output
    }
}
