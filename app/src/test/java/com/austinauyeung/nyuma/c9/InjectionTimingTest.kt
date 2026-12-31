package com.austinauyeung.nyuma.c9

import com.austinauyeung.nyuma.c9.gesture.shizuku.awaitSample
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class InjectionTimingTest {
    @Test
    fun samplesUseRealTimeAndPauseDoesNotAccumulateSchedulingDrift() = runBlocking {
        var time = 1000L
        val waits = mutableListOf<Long>()
        suspend fun sample(deadline: Long) = awaitSample(deadline, { time }) { wait ->
            waits.add(wait)
            time += wait + 2 // Simulated scheduling delay
        }
        assertEquals(1012L, sample(1010L))
        assertEquals(1022L, sample(1020L))
        time = 1100L
        assertEquals(1100L, sample(1075L))
        assertEquals(1147L, sample(1145L))
        assertEquals(1152L, sample(1150L))
        assertEquals(listOf(10L, 8L, 45L, 3L), waits)
    }
}
