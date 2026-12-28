package io.github.yuxiximyxx.quizcoach.ui.glass

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DockGestureMachineTest {

    @Test
    fun tapSelectsLandingSlot() {
        val m = DockGestureMachine(slotWidthPx = 100f, tabCount = 4, isLtr = true)
        val down = m.onEvent(DockGestureEvent.Down(xPx = 250f, currentIndex = 0))
        assertEquals(listOf(DockGestureIntent.PressStarted(2)), down)
        assertTrue(m.isPressed)

        val up = m.onEvent(DockGestureEvent.Up)
        assertEquals(listOf(DockGestureIntent.ReleaseSelect(2)), up)
        assertFalse(m.isPressed)
    }

    @Test
    fun dragMovesAcrossSlotsAndSnapsToNearest() {
        val m = DockGestureMachine(slotWidthPx = 100f, tabCount = 4, isLtr = true)
        m.onEvent(DockGestureEvent.Down(xPx = 50f, currentIndex = 0))
        val move = m.onEvent(DockGestureEvent.Move(xPx = 230f))
        assertEquals(1, move.size)
        val drag = move.first() as DockGestureIntent.DragTo
        assertEquals(1.8f, drag.value, 0.001f)
        assertEquals(180f, drag.deltaPx, 0.001f)

        val up = m.onEvent(DockGestureEvent.Up)
        assertEquals(listOf(DockGestureIntent.ReleaseSelect(2)), up)
    }

    @Test
    fun cancelReturnsReleaseCancelWithoutNavigating() {
        val m = DockGestureMachine(slotWidthPx = 100f, tabCount = 4, isLtr = true)
        m.onEvent(DockGestureEvent.Down(xPx = 150f, currentIndex = 1))
        m.onEvent(DockGestureEvent.Move(xPx = 320f))
        val cancel = m.onEvent(DockGestureEvent.Cancel)
        assertEquals(listOf(DockGestureIntent.ReleaseCancel), cancel)
        assertEquals(1, m.gestureHomeIndex)
    }

    @Test
    fun rtlMirrorsSlotIndices() {
        val m = DockGestureMachine(slotWidthPx = 100f, tabCount = 4, isLtr = false)
        val down = m.onEvent(DockGestureEvent.Down(xPx = 20f, currentIndex = 0))
        assertEquals(listOf(DockGestureIntent.PressStarted(3)), down)
    }
}
