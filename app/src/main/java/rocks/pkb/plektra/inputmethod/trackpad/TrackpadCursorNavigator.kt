package rocks.pkb.plektra.inputmethod.trackpad

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Cursor navigation driven by trackpad swipes.
 *
 * Axis deltas are normalized (delta / axis span) before they reach this class, so the Shizuku
 * `getevent` provider and the native IME `MotionEvent` provider share one sensitivity model.
 */
data class TrackpadCursorNavigationConfig(
    val charactersPerFullSwipe: Float,
    val linesPerFullSwipe: Float,
    val acceleration: Boolean,
    val invertHorizontal: Boolean,
    val invertVertical: Boolean,
    val wordModifierEnabled: Boolean,
    val selectionModifierEnabled: Boolean,
    val ctrlActive: Boolean,
    val shiftActive: Boolean,
    /** True when no other trackpad action can use the touch, so the gesture needs no heuristics. */
    val soleTrackpadAction: Boolean = false,
    /** True when a key was pressed a moment ago, so the pad is being used to type, not to drag. */
    val recentTyping: Boolean = false
) {
    val wordMode: Boolean get() = wordModifierEnabled && ctrlActive
    val selectionMode: Boolean get() = selectionModifierEnabled && shiftActive
}

data class TrackpadCursorDelta(
    val horizontalSteps: Int,
    val verticalSteps: Int,
    val wordMode: Boolean,
    val selectionMode: Boolean
) {
    val isEmpty: Boolean get() = horizontalSteps == 0 && verticalSteps == 0
}

/**
 * Accumulates swipe distance into whole cursor steps.
 *
 * A gesture is only claimed after it has lasted long enough to be a deliberate drag; quick flicks
 * stay with the existing suggestion and swipe-to-delete actions so the two never fire together.
 */
class TrackpadCursorNavigator {
    private enum class Axis { HORIZONTAL, VERTICAL }

    private var axis: Axis? = null
    private var travelX = 0f
    private var travelY = 0f
    private var accumulator = 0f

    @Synchronized
    fun reset() {
        axis = null
        travelX = 0f
        travelY = 0f
        accumulator = 0f
    }

    /** True once the current gesture has been claimed for cursor navigation. */
    @Synchronized
    fun isClaimed(): Boolean = axis != null

    /**
     * Feeds one motion frame of normalized movement.
     *
     * @return null while the gesture still belongs to the legacy trackpad actions, otherwise the
     *   movement for this frame (which can be empty when the accumulated distance is below one step).
     */
    @Synchronized
    fun onMove(
        dx: Float,
        dy: Float,
        gestureElapsedMs: Long,
        config: TrackpadCursorNavigationConfig
    ): TrackpadCursorDelta? {
        if (!dx.isFinite() || !dy.isFinite()) return null
        if (config.charactersPerFullSwipe <= 0f || config.linesPerFullSwipe <= 0f) return null
        // A pad that shares its surface with the keys reports every keystroke as a small drag.
        // Nothing from typing may claim the gesture, so navigation stands down right after a key.
        if (config.recentTyping) return null

        travelX += abs(dx)
        travelY += abs(dy)

        if (axis == null) {
            if (config.soleTrackpadAction) {
                // Nothing else can use this touch, so the gesture belongs to navigation as soon
                // as it is a real drag: the delay heuristic is skipped, but keystroke-sized
                // jitter is still too small to claim it.
                if (dx == 0f && dy == 0f) return emptyDelta(config)
                if (max(travelX, travelY) < CLAIM_DISTANCE) return null
                axis = if (travelX >= travelY) Axis.HORIZONTAL else Axis.VERTICAL
            } else {
                // Quick flicks keep their suggestion/delete meaning; only a sustained drag navigates.
                if (gestureElapsedMs < CLAIM_DELAY_MS) return null
                if (max(travelX, travelY) < CLAIM_DISTANCE) return null
                axis = if (travelX >= travelY) Axis.HORIZONTAL else Axis.VERTICAL
            }
            accumulator = 0f
        }

        val activeAxis = axis ?: return null
        val stepsPerSwipe = when (activeAxis) {
            Axis.HORIZONTAL -> config.charactersPerFullSwipe
            Axis.VERTICAL -> config.linesPerFullSwipe
        }
        val stepDistance = stepDistance(stepsPerSwipe, config)
        accumulator += if (activeAxis == Axis.HORIZONTAL) dx else dy

        val steps = (accumulator / stepDistance).toInt()
        if (steps != 0) accumulator -= steps * stepDistance

        return when (activeAxis) {
            Axis.HORIZONTAL -> TrackpadCursorDelta(
                horizontalSteps = if (config.invertHorizontal) -steps else steps,
                verticalSteps = 0,
                wordMode = config.wordMode,
                selectionMode = config.selectionMode
            )
            Axis.VERTICAL -> TrackpadCursorDelta(
                horizontalSteps = 0,
                verticalSteps = if (config.invertVertical) -steps else steps,
                wordMode = config.wordMode,
                selectionMode = config.selectionMode
            )
        }
    }

    private fun emptyDelta(config: TrackpadCursorNavigationConfig) = TrackpadCursorDelta(
        horizontalSteps = 0,
        verticalSteps = 0,
        wordMode = config.wordMode,
        selectionMode = config.selectionMode
    )

    /** Acceleration lets a long drag cover more text without changing the base sensitivity. */
    private fun stepDistance(stepsPerSwipe: Float, config: TrackpadCursorNavigationConfig): Float {
        val base = 1f / stepsPerSwipe
        if (!config.acceleration) return base
        val travel = if (axis == Axis.HORIZONTAL) travelX else travelY
        val boost = 1f + min(MAX_ACCELERATION_BOOST, travel / ACCELERATION_DISTANCE)
        return base / boost
    }

    companion object {
        /** A gesture must last this long before it may be claimed as cursor navigation. */
        const val CLAIM_DELAY_MS = 90L

        /** ...and must travel this fraction of the trackpad axis. */
        const val CLAIM_DISTANCE = 0.02f

        const val ACCELERATION_DISTANCE = 0.6f
        const val MAX_ACCELERATION_BOOST = 2f
    }
}
