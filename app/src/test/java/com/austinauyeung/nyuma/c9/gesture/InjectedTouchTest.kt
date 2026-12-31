package com.austinauyeung.nyuma.c9.gesture

import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import com.austinauyeung.nyuma.c9.gesture.shizuku.InjectedTouch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InjectedTouchTest {
    private val a = Offset(10f, 20f)
    private val b = Offset(30f, 40f)
    private val sent = mutableListOf<Event>()
    private var reject = -1
    private val touch = InjectedTouch { action, _, first, second ->
        val kind = action and MotionEvent.ACTION_MASK
        sent += Event(kind, first, second)
        kind != reject
    }

    @Test
    fun failedFirstDownNeverReleasesAnUnacceptedPointer() {
        reject = MotionEvent.ACTION_DOWN
        assertFalse(touch.down(0, a))
        touch.cancel(1)
        assertEquals(listOf(Event(MotionEvent.ACTION_DOWN, a, null)), sent)
    }

    @Test
    fun rejectedSecondDownCancelsOnlyFirstFinger() {
        assertTrue(touch.down(0, a))
        reject = MotionEvent.ACTION_POINTER_DOWN
        assertFalse(touch.addPointer(20, b))
        touch.cancel(30)
        touch.cancel(31)
        assertEquals(Event(MotionEvent.ACTION_CANCEL, a, null), sent.last())
        assertEquals(3, sent.size)
    }

    @Test
    fun failedMoveOrPointerUpPreservesBothLastAcceptedCoordinates() {
        assertTrue(touch.down(0, a))
        assertTrue(touch.addPointer(20, b))
        assertTrue(touch.move(30, b, a))
        reject = MotionEvent.ACTION_MOVE
        assertFalse(touch.move(40, a, b))
        reject = MotionEvent.ACTION_POINTER_UP
        assertFalse(touch.removePointer(45, a, b))
        touch.cancel(50)
        assertEquals(Event(MotionEvent.ACTION_CANCEL, b, a), sent.last())
    }

    @Test
    fun failureAfterSecondFingerLiftCancelsOnlyRemainingFinger() {
        assertTrue(touch.down(0, a))
        assertTrue(touch.addPointer(20, b))
        assertTrue(touch.removePointer(30, b, a))
        reject = MotionEvent.ACTION_UP
        assertFalse(touch.up(40, b))
        touch.cancel(45)
        assertEquals(Event(MotionEvent.ACTION_CANCEL, b, null), sent.last())
        assertFalse(touch.move(50, a))
        assertFalse(touch.down(60, a))
        assertEquals(5, sent.size)
    }

    @Test
    fun shortFlickReachesTheTargetBeforeLiftWithoutAddingAPause() {
        val lastSample = Offset(10f, 35f)
        val end = Offset(10f, 38f)
        val events = mutableListOf<Pair<Int, Long>>()
        val flick = InjectedTouch { action, time, first, second ->
            events += action to time
            sent += Event(action, first, second)
            true
        }
        assertTrue(flick.down(0, a))
        assertTrue(flick.move(83, lastSample))
        assertTrue(flick.up(100, end))
        assertEquals(
            listOf(MotionEvent.ACTION_MOVE to 100L, MotionEvent.ACTION_UP to 100L),
            events.takeLast(2),
        )
        assertEquals(listOf(end, end), sent.takeLast(2).map { it.first })
    }

    @Test
    fun rejectedFinalMoveCancelsAtLastAcceptedPointWithoutSendingUp() {
        assertTrue(touch.down(0, a))
        reject = MotionEvent.ACTION_MOVE
        assertFalse(touch.up(100, b))
        touch.cancel(101)
        assertEquals(
            listOf(
                Event(MotionEvent.ACTION_DOWN, a, null),
                Event(MotionEvent.ACTION_MOVE, b, null),
                Event(MotionEvent.ACTION_CANCEL, a, null),
            ),
            sent,
        )
    }

    @Test
    fun successfulReleaseAndRepeatedCleanupSendOnlyOneUp() {
        assertTrue(touch.down(0, a))
        assertTrue(touch.up(20, a))
        touch.cancel(30)
        touch.cancel(40)
        assertFalse(touch.up(50, a))
        assertEquals(listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP), sent.map { it.action })
    }

    private data class Event(val action: Int, val first: Offset, val second: Offset?)
}
