package com.yash.futureyou.presentation.components

/**
 * Upper-lid coverage for Kivo's vector eyes.
 *
 * @param eyeOpen pose openness from [KivoPoses] (1 = wide open, lower = droopier).
 * @param blinkOpenness blink clock value (1 = open, ~0.08 at the middle of a 140ms blink).
 * @param mood current companion mood.
 * @return fraction of the eye covered from the top by the lid: 0 = open, 1 = shut.
 *
 * Resting moods stay open. PAUSED is half-lidded and DISAPPOINTED / EMPATHETIC get a gentle
 * droop, but the lid never fully closes outside of the brief blink / happy CELEBRATING arcs.
 */
internal fun kivoLidDrop(
    eyeOpen: Float,
    blinkOpenness: Float,
    mood: CompanionMood
): Float {
    if (mood == CompanionMood.CELEBRATING) return 0f

    val baseDrop = when (mood) {
        CompanionMood.PAUSED -> 0.56f
        CompanionMood.DISAPPOINTED -> 0.42f
        CompanionMood.EMPATHETIC -> 0.36f
        // Resting pose keeps Kivo's signature gentle half-lid (reference: calm, warm, awake).
        else -> (0.30f + (1f - eyeOpen).coerceAtLeast(0f) * 0.35f).coerceIn(0f, 0.42f)
    }
    val blinkDrop = (1f - blinkOpenness.coerceIn(0f, 1f)) * 0.92f
    return (baseDrop + blinkDrop).coerceIn(0f, 0.90f)
}
