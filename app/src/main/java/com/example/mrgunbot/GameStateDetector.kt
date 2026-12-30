package com.example.mrgunbot

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

object GameStateDetector {
    enum class State { GAMEPLAY, BOSS, REWARD, CONTINUE, HEADSHOT, UNKNOWN }
    data class Result(val state: State, val text: String, val confidence: Float)
    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    fun inspect(bitmap: Bitmap, callback: (Result) -> Unit) {
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { visionText ->
                val normalized = visionText.text.uppercase()
                    .replace(Regex("[^A-Z0-9+ ]"), " ")
                    .replace(Regex("\\s+"), " ").trim()
                val state = when {
                    "GET A REWARD" in normalized || "REWARD" in normalized -> State.REWARD
                    "CONTINUE" in normalized || "REVIVE" in normalized -> State.CONTINUE
                    "HEADSHOT" in normalized -> State.HEADSHOT
                    Regex("STINKY|CLYDE|BOSS").containsMatchIn(normalized) -> State.BOSS
                    Regex("LEVEL\\s*\\d+").containsMatchIn(normalized) -> State.GAMEPLAY
                    else -> State.UNKNOWN
                }
                callback(Result(state, normalized.take(180), if (state == State.UNKNOWN) 0.25f else 0.85f))
            }
            .addOnFailureListener { callback(Result(State.UNKNOWN, "OCR_ERROR: ${it.message}", 0f)) }
    }
}
