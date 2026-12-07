package rocks.pkb.plektra.inputmethod.trackpad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackpadCursorNavigatorTest {

    private fun config(
        charactersPerFullSwipe: Float = 10f,
        linesPerFullSwipe: Float = 5f,
        acceleration: Boolean = false,
        invertHorizontal: Boolean = false,
        invertVertical: Boolean = false,
        ctrlActive: Boolean = false,
        shiftActive: Boolean = false,
        soleTrackpadAction: Boolean = false,
        recentTyping: Boolean = false
    ) = TrackpadCursorNavigationConfig(
        charactersPerFullSwipe = charactersPerFullSwipe,
        linesPerFullSwipe = linesPerFullSwipe,
        acceleration = acceleration,
        invertHorizontal = invertHorizontal,
        invertVertical = invertVertical,
        wordModifierEnabled = true,
        selectionModifierEnabled = true,
        ctrlActive = ctrlActive,
        shiftActive = shiftActive,
        soleTrackpadAction = soleTrackpadAction,
        recentTyping = recentTyping
    )

    @Test
    fun `quick flick is not claimed for navigation`() {
        val navigator = TrackpadCursorNavigator()

        // 20% of the pad in 40 ms is the old suggestion-swipe shape.
        assertNull(navigator.onMove(0.2f, 0f, 40L, config()))
        assertFalse(navigator.isClaimed())
    }

    @Test
    fun `short drag below the claim distance is not claimed`() {
        val navigator = TrackpadCursorNavigator()

        assertNull(navigator.onMove(0.005f, 0f, 400L, config()))
        assertFalse(navigator.isClaimed())
    }

    @Test
    fun `slow drag claims the gesture and accumulates whole character steps`() {
        val navigator = TrackpadCursorNavigator()

        val first = navigator.onMove(0.02f, 0f, 200L, config())
        assertNotNull(first)
        assertTrue(first!!.isEmpty)
        assertTrue(navigator.isClaimed())

        // 1 / 10 of the pad is one character, so 0.11 accumulates into a single step.
        assertEquals(0, navigator.onMove(0.05f, 0f, 220L, config())!!.horizontalSteps)
        assertEquals(1, navigator.onMove(0.05f, 0f, 240L, config())!!.horizontalSteps)
    }

    @Test
    fun `larger swipe yields several character steps at once`() {
        val navigator = TrackpadCursorNavigator()

        navigator.onMove(0.02f, 0f, 200L, config())
        assertEquals(4, navigator.onMove(0.4f, 0f, 260L, config())!!.horizontalSteps)
    }

    @Test
    fun `vertical drag moves lines with up as negative steps`() {
        val navigator = TrackpadCursorNavigator()

        val claimed = navigator.onMove(0f, -0.05f, 200L, config())!!
        assertEquals(0, claimed.verticalSteps)
        assertEquals(0, claimed.horizontalSteps)

        // 1 / 5 of the pad is one line.
        assertEquals(-1, navigator.onMove(0f, -0.2f, 240L, config())!!.verticalSteps)
        assertEquals(1, navigator.onMove(0f, 0.4f, 300L, config())!!.verticalSteps)
    }

    @Test
    fun `inverted axes flip the reported direction`() {
        val horizontal = TrackpadCursorNavigator()
        horizontal.onMove(0.02f, 0f, 200L, config(invertHorizontal = true))
        assertEquals(-1, horizontal.onMove(0.1f, 0f, 220L, config(invertHorizontal = true))!!.horizontalSteps)

        val vertical = TrackpadCursorNavigator()
        vertical.onMove(0f, 0.02f, 200L, config(invertVertical = true))
        assertEquals(-1, vertical.onMove(0f, 0.2f, 220L, config(invertVertical = true))!!.verticalSteps)
    }

    @Test
    fun `acceleration covers more text over the same distance`() {
        fun totalSteps(acceleration: Boolean): Int {
            val navigator = TrackpadCursorNavigator()
            val settings = config(acceleration = acceleration)
            var steps = 0
            navigator.onMove(0.02f, 0f, 200L, settings)
            for (index in 1..10) {
                steps += kotlin.math.abs(
                    navigator.onMove(0.05f, 0f, 200L + index * 10L, settings)!!.horizontalSteps
                )
            }
            return steps
        }

        assertTrue(totalSteps(acceleration = true) > totalSteps(acceleration = false))
    }

    @Test
    fun `word and selection modes follow the held modifiers`() {
        val navigator = TrackpadCursorNavigator()
        val settings = config(ctrlActive = true, shiftActive = true)

        navigator.onMove(0.02f, 0f, 200L, settings)
        val delta = navigator.onMove(0.1f, 0f, 220L, settings)!!

        assertTrue(delta.wordMode)
        assertTrue(delta.selectionMode)
    }

    @Test
    fun `disabled modifiers do not enable word or selection modes`() {
        val navigator = TrackpadCursorNavigator()
        val settings = config(ctrlActive = true, shiftActive = true).copy(
            wordModifierEnabled = false,
            selectionModifierEnabled = false
        )

        navigator.onMove(0.02f, 0f, 200L, settings)
        val delta = navigator.onMove(0.1f, 0f, 220L, settings)!!

        assertFalse(delta.wordMode)
        assertFalse(delta.selectionMode)
    }

    @Test
    fun `sole action claims the first deliberate frame without delay`() {
        val navigator = TrackpadCursorNavigator()

        val first = navigator.onMove(0.02f, 0f, 5L, config(soleTrackpadAction = true))

        assertNotNull(first)
        assertTrue(first!!.isEmpty)
        assertTrue(navigator.isClaimed())
    }

    @Test
    fun `sole action ignores keystroke-sized jitter`() {
        val navigator = TrackpadCursorNavigator()
        val settings = config(soleTrackpadAction = true)

        assertNull(navigator.onMove(0.001f, 0f, 5L, settings))
        assertNull(navigator.onMove(0.004f, 0.002f, 12L, settings))
        assertFalse(navigator.isClaimed())
    }

    @Test
    fun `typing keeps the gesture away from navigation even in sole mode`() {
        val navigator = TrackpadCursorNavigator()
        val typing = config(soleTrackpadAction = true, recentTyping = true)

        assertNull(navigator.onMove(0.05f, 0.03f, 200L, typing))
        assertNull(navigator.onMove(0.2f, 0f, 220L, typing))
        assertFalse(navigator.isClaimed())

        // Once the keys go quiet the same drag works again.
        assertNotNull(navigator.onMove(0.02f, 0f, 260L, config(soleTrackpadAction = true)))
    }

    @Test
    fun `sole action claims a quick flick that would otherwise stay a suggestion swipe`() {
        val navigator = TrackpadCursorNavigator()

        // 20% of the pad in 40 ms is far below the conflict heuristics' claim window.
        val delta = navigator.onMove(0.2f, 0f, 40L, config(soleTrackpadAction = true))

        assertNotNull(delta)
        assertEquals(2, delta!!.horizontalSteps)
    }

    @Test
    fun `sole action owns a zero movement frame without claiming an axis`() {
        val navigator = TrackpadCursorNavigator()

        val delta = navigator.onMove(0f, 0f, 5L, config(soleTrackpadAction = true))

        assertNotNull(delta)
        assertTrue(delta!!.isEmpty)
        assertFalse(navigator.isClaimed())
    }

    @Test
    fun `reset releases the claimed gesture`() {
        val navigator = TrackpadCursorNavigator()
        navigator.onMove(0.2f, 0f, 200L, config())
        assertTrue(navigator.isClaimed())

        navigator.reset()

        assertFalse(navigator.isClaimed())
        assertNull(navigator.onMove(0.05f, 0f, 40L, config()))
    }
}
