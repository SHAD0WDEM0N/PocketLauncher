package com.example.pocketlauncher.input

import kotlin.math.abs

// Hysteresis prevents noisy axes near the deadzone from retriggering selection.
object StickDirection {
    fun resolve(x: Float, y: Float, previous: PocketButton?, deadzone: Float = .55f): PocketButton? {
        val threshold = deadzone.coerceIn(.55f, .9f)
        if (previous != null) {
            val strength = when (previous) {
                PocketButton.LEFT -> -x
                PocketButton.RIGHT -> x
                PocketButton.UP -> -y
                PocketButton.DOWN -> y
                else -> 0f
            }
            if (strength >= threshold * .65f && strength >= maxOf(abs(x), abs(y)) * .75f) return previous
        }
        if (maxOf(abs(x), abs(y)) < threshold) return null
        return if (abs(x) >= abs(y)) {
            if (x < 0) PocketButton.LEFT else PocketButton.RIGHT
        } else if (y < 0) PocketButton.UP else PocketButton.DOWN
    }
}
