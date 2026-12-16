package com.alexbyxd.sonicflow.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BottomNavScrollGateTest {

    @Test
    fun `a slow drag that never reaches the threshold on its own still hides the bar`() {
        val gate = BottomNavScrollGate(thresholdPx = 10f)

        assertNull(gate.onScroll(-4f))
        assertNull(gate.onScroll(-4f))
        assertEquals(BottomNavScrollAction.HIDE, gate.onScroll(-4f))
    }

    @Test
    fun `scrolling up past the threshold shows the bar again`() {
        val gate = BottomNavScrollGate(thresholdPx = 10f)

        assertNull(gate.onScroll(6f))
        assertEquals(BottomNavScrollAction.SHOW, gate.onScroll(6f))
    }

    @Test
    fun `deltas below the threshold and opposite drags stay idle`() {
        val gate = BottomNavScrollGate(thresholdPx = 10f)

        assertNull(gate.onScroll(0f))
        assertNull(gate.onScroll(-3f))
        assertNull(gate.onScroll(3f))
        assertNull(gate.onScroll(9f))
    }

    @Test
    fun `the accumulator resets after every action`() {
        val gate = BottomNavScrollGate(thresholdPx = 10f)

        assertEquals(BottomNavScrollAction.HIDE, gate.onScroll(-12f))
        assertNull(gate.onScroll(-5f))
        assertEquals(BottomNavScrollAction.HIDE, gate.onScroll(-5f))
    }
}
