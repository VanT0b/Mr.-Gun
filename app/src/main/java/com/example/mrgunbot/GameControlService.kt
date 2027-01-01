package com.example.mrgunbot

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityService.ScreenshotResult
import android.graphics.Bitmap
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.util.DisplayMetrics
import android.view.Display
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent

/**
 * Experimental screenshot analysis, test-fire and icon-based restart service.
 * Detection is heuristic and must be validated on the device.
 */
class GameControlService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var busy = false
    private var frameNumber = 0
    private var lastState = GameStateDetector.State.UNKNOWN
    private val headTracker = HeadTargetTracker(requiredStableFrames = 3)
    private var lastShotAt = 0L
    private var lastRestartAt = 0L
    private var screenshotWidth = 0
    private var screenshotHeight = 0

    override fun onServiceConnected() {
        super.onServiceConnected()
        running = true
        Log.i(TAG, "Service connected; experimental analysis active")
        scheduleCapture()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() {
        stopCapture()
    }

    override fun onDestroy() {
        stopCapture()
        super.onDestroy()
    }

    private fun stopCapture() {
        running = false
        busy = false
        headTracker.reset()
        handler.removeCallbacksAndMessages(null)
    }

    private fun isGameForeground(): Boolean =
        rootInActiveWindow?.packageName?.toString() == GAME_PACKAGE

    private fun isAutoFireArmed(): Boolean =
        getSharedPreferences("mrgunbot", MODE_PRIVATE)
            .getBoolean("auto_fire_armed", false) && isGameForeground()

    private fun isAutoRestartArmed(): Boolean =
        getSharedPreferences("mrgunbot", MODE_PRIVATE)
            .getBoolean("auto_restart_armed", false) && isGameForeground()

    private fun tapAt(x: Int, y: Int): Boolean {
        if (Build.VERSION.SDK_INT < 24 || x < 0 || y < 0 ||
            screenshotWidth <= 0 || screenshotHeight <= 0
        ) return false

        // Screenshot buffers can use a different pixel size from accessibility gesture coordinates.
        val metrics = DisplayMetrics()
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(metrics)
        val screenX = (x.toFloat() * metrics.widthPixels / screenshotWidth)
            .toInt().coerceIn(0, metrics.widthPixels - 1)
        val screenY = (y.toFloat() * metrics.heightPixels / screenshotHeight)
            .toInt().coerceIn(0, metrics.heightPixels - 1)
        Log.d(TAG, "TAP_COORD screenshot=($x,$y) frame=" +
            "${screenshotWidth}x${screenshotHeight} display=" +
            "${metrics.widthPixels}x${metrics.heightPixels} mapped=($screenX,$screenY)")
        val path = Path().apply { moveTo(screenX.toFloat(), screenY.toFloat()) }
        val gesture = android.accessibilityservice.GestureDescription.Builder()
            .addStroke(
                android.accessibilityservice.GestureDescription.StrokeDescription(path, 0, 55)
            )
            .build()
        return dispatchGesture(gesture, null, null)
    }

    private fun scheduleCapture() {
        handler.postDelayed({
            if (!running || busy) return@postDelayed
            if (Build.VERSION.SDK_INT < 30) {
                Log.e(TAG, "Screenshot capture requires Android 11 or newer")
                stopCapture()
                return@postDelayed
            }

            busy = true
            try {
                takeScreenshot(
                    Display.DEFAULT_DISPLAY,
                    mainExecutor,
                    object : TakeScreenshotCallback {
                        override fun onSuccess(result: ScreenshotResult) {
                            var frame: Bitmap? = null
                            var handedToOcr = false
                            try {
                                val hardware = Bitmap.wrapHardwareBuffer(
                                    result.hardwareBuffer,
                                    result.colorSpace
                                )
                                if (hardware != null) {
                                    try {
                                        frame = hardware.copy(Bitmap.Config.ARGB_8888, false)
                                    } finally {
                                        hardware.recycle()
                                    }
                                }

                                val captured = frame
                                if (captured != null) {
                                    screenshotWidth = captured.width
                                    screenshotHeight = captured.height
                                    frameNumber++
                                    val analysis = FrameAnalyzer.inspect(captured)

                                    // Detect the restart button's square icon directly; OCR cannot see it.
                                    val restartCenter = RestartIconDetector.findCenter(captured)
                                    val now = System.currentTimeMillis()
                                    if (restartCenter != null && isAutoRestartArmed() &&
                                        now - lastRestartAt >= RESTART_COOLDOWN_MS
                                    ) {
                                        val (restartX, restartY) = restartCenter
                                        if (tapAt(restartX, restartY)) {
                                            lastRestartAt = now
                                            Log.i(TAG, "RESTART_ICON_TAP x=$restartX y=$restartY")
                                        }
                                    }

                                    val heads = HeadProposalDetector.inspect(captured)
                                    val trackedHead = headTracker.update(heads.proposals)

                                    if (trackedHead != null && trackedHead.ready &&
                                        isAutoFireArmed() &&
                                        System.currentTimeMillis() - lastShotAt >= 900L
                                    ) {
                                        if (tapAt(trackedHead.x, trackedHead.y)) {
                                            lastShotAt = System.currentTimeMillis()
                                            Log.i(
                                                TAG,
                                                "TEST_TAP x=${trackedHead.x} y=${trackedHead.y} " +
                                                    "confidence=${trackedHead.confidence}"
                                            )
                                        }
                                    }

                                    if (frameNumber % 4 == 0) {
                                        Log.d(
                                            TAG,
                                            "Vision: ${analysis.candidates.size} colour regions; " +
                                                "${analysis.note}; head proposals=${heads.proposals.size}; " +
                                                "${heads.note}"
                                        )
                                        trackedHead?.let { target ->
                                            Log.d(
                                                TAG,
                                                "TRACKED_HEAD x=${target.x} y=${target.y} " +
                                                    "stable=${target.stableFrames} ready=${target.ready} " +
                                                    "confidence=${target.confidence}"
                                            )
                                        } ?: Log.d(TAG, "TRACKED_HEAD none")

                                        heads.proposals.take(5).forEach { proposal ->
                                            Log.d(
                                                TAG,
                                                "HEAD_PROPOSAL center=(${proposal.centerX},${proposal.centerY}) " +
                                                    "box=[${proposal.left},${proposal.top}," +
                                                    "${proposal.right},${proposal.bottom}] " +
                                                    "torsoEvidence=${proposal.torsoEvidence} " +
                                                    "score=${proposal.score}"
                                            )
                                        }

                                        // OCR owns this bitmap until its asynchronous callback finishes.
                                        GameStateDetector.inspect(captured) { detected ->
                                            try {
                                                if (detected.state != lastState ||
                                                    frameNumber % 20 == 0
                                                ) {
                                                    Log.i(
                                                        TAG,
                                                        "STATE=${detected.state} " +
                                                            "confidence=${detected.confidence} " +
                                                            "OCR='${detected.text}'"
                                                    )
                                                    lastState = detected.state
                                                }

                                            } finally {
                                                if (!captured.isRecycled) captured.recycle()
                                            }
                                        }
                                        handedToOcr = true
                                    }
                                }
                            } catch (e: Exception) {
                                Log.e(TAG, "Frame analysis failed", e)
                            } finally {
                                frame?.let {
                                    if (!handedToOcr && !it.isRecycled) it.recycle()
                                }
                                result.hardwareBuffer.close()
                                busy = false
                                scheduleCapture()
                            }
                        }

                        override fun onFailure(errorCode: Int) {
                            Log.w(TAG, "Screenshot failed: $errorCode")
                            headTracker.reset()
                            busy = false
                            scheduleCapture()
                        }
                    }
                )
            } catch (e: Exception) {
                Log.e(TAG, "Could not request screenshot", e)
                headTracker.reset()
                busy = false
                scheduleCapture()
            }
        }, CAPTURE_INTERVAL_MS)
    }

    companion object {
        private const val TAG = "MrGunBot"
        private const val GAME_PACKAGE = "com.ketchapp.mrgun"
        private const val CAPTURE_INTERVAL_MS = 300L
        private const val RESTART_COOLDOWN_MS = 2500L
    }
}
