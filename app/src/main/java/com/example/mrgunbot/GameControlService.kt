package com.example.mrgunbot

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityService.ScreenshotResult
import android.graphics.Bitmap
import android.graphics.Path
import android.view.accessibility.AccessibilityNodeInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Display
import android.view.accessibility.AccessibilityEvent

/** Diagnostic-only screen capture and state recognition. No automated taps are issued. */
class GameControlService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var busy = false
    private var frameNumber = 0
    private var lastState = GameStateDetector.State.UNKNOWN
    private val headTracker = HeadTargetTracker(requiredStableFrames = 3)
    private var lastShotAt = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        running = true
        Log.i(TAG, "Service connected; diagnostic mode active")
        scheduleCapture()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() { stopCapture() }
    override fun onDestroy() { stopCapture(); super.onDestroy() }

    private fun stopCapture() {
        running = false
        handler.removeCallbacksAndMessages(null)
    }

    private fun isAutoFireArmed(): Boolean =
        getSharedPreferences("mrgunbot", MODE_PRIVATE).getBoolean("auto_fire_armed", false) &&
            rootInActiveWindow?.packageName?.toString() == GAME_PACKAGE

    private fun tapAt(x: Int, y: Int): Boolean {
        if (Build.VERSION.SDK_INT < 24) return false
        val path = Path().apply { moveTo(x.toFloat(), y.toFloat()) }
        val gesture = android.accessibilityservice.GestureDescription.Builder()
            .addStroke(android.accessibilityservice.GestureDescription.StrokeDescription(path, 0, 55))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    private fun scheduleCapture() {
        handler.postDelayed({
            if (!running || busy) return@postDelayed
            if (Build.VERSION.SDK_INT >= 30) {
                busy = true
                takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
                    override fun onSuccess(result: ScreenshotResult) {
                        try {
                            val hardware = Bitmap.wrapHardwareBuffer(result.hardwareBuffer, result.colorSpace)
                            if (hardware != null) {
                                val frame = hardware.copy(Bitmap.Config.ARGB_8888, false)
                                hardware.recycle()
                                frameNumber++
                                val analysis = FrameAnalyzer.inspect(frame)
                                val heads = HeadProposalDetector.inspect(frame)
                                val trackedHead = headTracker.update(heads.proposals)
                                if (trackedHead != null && trackedHead.ready && isAutoFireArmed() && System.currentTimeMillis() - lastShotAt >= 900L) {
                                    val fired = tapAt(trackedHead.x, trackedHead.y)
                                    if (fired) {
                                        lastShotAt = System.currentTimeMillis()
                                        Log.i(TAG, "AUTO_TAP x=${trackedHead.x} y=${trackedHead.y} confidence=${trackedHead.confidence}")
                                    }
                                }
                                if (frameNumber % 4 == 0) {
                                    Log.d(TAG, "Vision: ${analysis.candidates.size} colour regions; ${analysis.note}; head proposals=${heads.proposals.size}; ${heads.note}")
                                    trackedHead?.let { t ->
                                        Log.d(TAG, "TRACKED_HEAD x=${t.x} y=${t.y} stable=${t.stableFrames} ready=${t.ready} confidence=${t.confidence}")
                                    } ?: Log.d(TAG, "TRACKED_HEAD none")
                                    heads.proposals.take(5).forEach { p ->
                                        Log.d(TAG, "HEAD_PROPOSAL center=(${p.centerX},${p.centerY}) box=[${p.left},${p.top},${p.right},${p.bottom}] torsoEvidence=${p.torsoEvidence} score=${p.score}")
                                    }
                                }
                                if (frameNumber % 4 == 0) {
                                    GameStateDetector.inspect(frame) { detected ->
                                        if (detected.state != lastState || frameNumber % 20 == 0) {
                                            Log.i(TAG, "STATE=${detected.state} confidence=${detected.confidence} OCR='${detected.text}'")
                                            lastState = detected.state
                                        }
                                        frame.recycle()
                                    }
                                } else {
                                    frame.recycle()
                                }
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Frame analysis failed", e)
                        } finally {
                            result.hardwareBuffer.close()
                            busy = false
                            scheduleCapture()
                        }
                    }
                    override fun onFailure(errorCode: Int) {
                        Log.w(TAG, "Screenshot failed: $errorCode")
                        busy = false
                        scheduleCapture()
                    }
                })
            } else scheduleCapture()
        }, 300)
    }

    companion object {
        private const val TAG = "MrGunBot"
        private const val GAME_PACKAGE = "com.ketchapp.mrgun"
    }
}
