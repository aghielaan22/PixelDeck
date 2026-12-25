package com.example.data.model

import android.graphics.Bitmap

enum class ReelTransition(val label: String) {
    CUT("Cut"),
    CROSSFADE("Crossfade"),
    SLIDE("Slide"),
    ZOOM_PUNCH("Zoom Punch"),
    GLITCH_FLASH("Glitch Flash")
}

data class ReelClip(
    val id: String,
    val label: String,
    val sourceTag: String,
    val bitmap: Bitmap,
    /** Raw clip duration in seconds before playback speed adjustment */
    val durationSec: Float = 2.0f,
    /** Playback speed multiplier (0.5x..2.0x) */
    val speed: Float = 1.0f,
    /** Transition entering this clip from the previous clip */
    val transitionIn: ReelTransition = ReelTransition.CROSSFADE,
    val caption: String = "",
    val accentHex: String = "#4DE1FF"
) {
    val effectiveDurationSec: Float
        get() = (durationSec / speed.coerceIn(0.5f, 2.0f)).coerceIn(0.35f, 12f)
}

data class ResolvedReelMoment(
    val clipIndex: Int,
    val clip: ReelClip,
    val prevClip: ReelClip?,
    /** Normalized progress within the active clip (0f..1f) */
    val localProgress: Float,
    /** Transition progress into active clip (0f..1f); 1f when past transition window */
    val transitionProgress: Float
)

fun totalReelDuration(clips: List<ReelClip>): Float =
    clips.sumOf { it.effectiveDurationSec.toDouble() }.toFloat()

fun resolveReelMoment(clips: List<ReelClip>, timeSec: Float): ResolvedReelMoment? {
    if (clips.isEmpty()) return null
    val total = totalReelDuration(clips).coerceAtLeast(0.01f)
    val clamped = timeSec.coerceIn(0f, total)
    var cursor = 0f
    for (i in clips.indices) {
        val clip = clips[i]
        val dur = clip.effectiveDurationSec
        val isLast = i == clips.lastIndex
        if (clamped < cursor + dur || isLast) {
            val localSec = (clamped - cursor).coerceIn(0f, dur)
            val localProgress = (localSec / dur).coerceIn(0f, 1f)
            val transWindow = (dur * 0.28f).coerceIn(0.18f, 0.55f)
            val transProg = if (i == 0 || clip.transitionIn == ReelTransition.CUT) {
                1f
            } else {
                (localSec / transWindow).coerceIn(0f, 1f)
            }
            return ResolvedReelMoment(
                clipIndex = i,
                clip = clip,
                prevClip = if (i > 0) clips[i - 1] else null,
                localProgress = localProgress,
                transitionProgress = transProg
            )
        }
        cursor += dur
    }
    return null
}

val REEL_CLIP_SPEED_OPTIONS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
