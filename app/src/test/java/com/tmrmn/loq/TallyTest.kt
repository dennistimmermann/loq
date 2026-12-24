package com.tmrmn.loq

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TallyTest {
    @Test fun counts() {
        val t = Tally(day=5)
        t.add(null,0,5)
        t.add("ads.example.com",1,5)
        assertEquals(2,t.lookups)
        assertEquals(1,t.blocks)
        assertEquals(listOf("ads.example.com" to 1L),t.recent.toList())
    }

    // The counts start again on a new day; the names stay.
    @Test fun rollover() {
        val t = Tally(5,10,3)
        t.add("a.com",0,5)
        t.add(null,1,6)
        assertEquals(6,t.day)
        assertEquals(1,t.lookups)
        assertEquals(0,t.blocks)
        assertEquals(1,t.top["a.com"])
    }

    @Test fun ring() {
        val t = Tally()
        repeat(Tuning.recent+5) { t.add("n$it.com",it.toLong(),0) }
        assertEquals(Tuning.recent,t.recent.size)
        assertEquals("n${Tuning.recent+4}.com",t.recent.first().first)
        assertEquals("n5.com",t.recent.last().first)
    }

    // A full map drops its least blocked name, so the most blocked one stays and a new one gets in.
    @Test fun bound() {
        val t = Tally()
        t.add("big.com",0,0)
        t.add("big.com",0,0)
        repeat(Tuning.top) { t.add("n$it.com",0,0) }
        assertEquals(Tuning.top,t.top.size)
        assertEquals(2,t.top["big.com"])
        assertTrue("n${Tuning.top-1}.com" in t.top)
    }
}
