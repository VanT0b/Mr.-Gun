package com.example.mrgunbot

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

object GameStateDetector {
    enum class State { GAMEPLAY, BOSS, REWARD, CONTINUE, HEADSHOT, GAME_OVER, UNKNOWN }
    data class Result(
        val state: State,
        val text: String,
        val confidence: Float,
        val restartBounds: Rect? = null
    )
    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    fun inspect(bitmap: Bitmap, callback: (Result) -> Unit) {
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { visionText ->
                val normalized = normalize(visionText.text)
                val restartLine = visionText.textBlocks
                    .flatMap { it.lines }
                    .firstOrNull { line ->
                        val lineText = normalize(line.text)
                        RESTART_PATTERN.matches(lineText) ||
                            RESTART_PATTERN.containsMatchIn(lineText)
                    }
                val state = when {
                    restartLine != null -> State.GAME_OVER
                    "GET A REWARD" in normalized || "REWARD" in normalized -> State.REWARD
                    "CONTINUE" in normalized || "REVIVE" in normalized -> State.CONTINUE
                    "HEADSHOT" in normalized -> State.HEADSHOT
                    Regex("STINKY|CLYDE|BOSS").containsMatchIn(normalized) -> State.BOSS
                    Regex("LEVEL\\s*\\d+").containsMatchIn(normalized) -> State.GAMEPLAY
                    else -> State.UNKNOWN
                }
                callback(
                    Result(
                        state,
                        normalized.take(180),
                        if (state == State.UNKNOWN) 0.25f else 0.90f,
                        restartLine?.boundingBox
                    )
                )
            }
            .addOnFailureListener {
                callback(Result(State.UNKNOWN, "OCR_ERROR: ${it.message}", 0f))
            }
    }

    private fun normalize(value: String): String =
        value.uppercase()
            .replace(Regex("[^A-Z0-9+ ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private val RESTART_PATTERN =
        Regex(".*\\b(RETRY|RESTART|PLAY AGAIN|TRY AGAIN|START AGAIN)\\b.*")
}
