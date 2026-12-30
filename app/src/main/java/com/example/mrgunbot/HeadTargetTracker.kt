package com.example.mrgunbot

import kotlin.math.hypot

/**
 * Temporal filter for head proposals.
 * A candidate must remain near the same location across several frames.
 * A sudden large lateral jump is treated as a departing/dead target and discarded.
 */
class HeadTargetTracker(
    private val requiredStableFrames: Int = 2,
    private val maxNormalStepPx: Float = 72f,
    private val maxFlyingStepPx: Float = 115f
) {
    data class TrackedHead(
        val x: Int,
        val y: Int,
        val confidence: Float,
        val stableFrames: Int,
        val ready: Boolean
    )

    private var previous: HeadProposalDetector.Proposal? = null
    private var stableFrames = 0

    @Synchronized
    fun update(proposals: List<HeadProposalDetector.Proposal>): TrackedHead? {
        val best = proposals
            .filter { it.score >= 0.30f && it.torsoEvidence >= 2 }
            .minByOrNull { candidate ->
                val p = previous
                if (p == null) -candidate.score * 100f
                else hypot((candidate.centerX - p.centerX).toFloat(),
                    (candidate.centerY - p.centerY).toFloat()) - candidate.score * 18f
            }

        if (best == null) {
            previous = null
            stableFrames = 0
            return null
        }

        val old = previous
        if (old == null) {
            previous = best
            stableFrames = 1
            return TrackedHead(best.centerX, best.centerY, best.score, stableFrames, false)
        }

        val dx = (best.centerX - old.centerX).toFloat()
        val dy = (best.centerY - old.centerY).toFloat()
        val distance = hypot(dx, dy)

        if (distance > maxFlyingStepPx || (kotlin.math.abs(dx) > maxNormalStepPx && kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.4f)) {
            // Likely a body being knocked away, or a different unrelated white object.
            previous = null
            stableFrames = 0
            return null
        }

        stableFrames = if (distance <= maxNormalStepPx) stableFrames + 1 else 1
        previous = best
        return TrackedHead(best.centerX, best.centerY, best.score, stableFrames,
            stableFrames >= requiredStableFrames)
    }

    @Synchronized
    fun reset() {
        previous = null
        stableFrames = 0
    }
}
