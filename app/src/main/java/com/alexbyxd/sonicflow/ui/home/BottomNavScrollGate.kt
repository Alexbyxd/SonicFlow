package com.alexbyxd.sonicflow.ui.home

/** What the bottom navigation should do after a scroll dispatch. */
internal enum class BottomNavScrollAction { HIDE, SHOW }

/**
 * Accumulates nested-scroll deltas and flips the bottom bar only once the accumulated
 * distance reaches [thresholdPx]. Judging each dispatch on its own means a slow drag,
 * whose deltas stay under the threshold, never toggles the bar. The accumulator restarts
 * after every action, so opposite drags cancel out and a flip is not repeated.
 */
internal class BottomNavScrollGate(private val thresholdPx: Float = 10f) {

    private var accumulated = 0f

    fun onScroll(deltaY: Float): BottomNavScrollAction? {
        if (deltaY == 0f) return null
        accumulated += deltaY
        return when {
            accumulated <= -thresholdPx -> {
                accumulated = 0f
                BottomNavScrollAction.HIDE
            }
            accumulated >= thresholdPx -> {
                accumulated = 0f
                BottomNavScrollAction.SHOW
            }
            else -> null
        }
    }
}
