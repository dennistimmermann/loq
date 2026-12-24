package com.tmrmn.loq

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TallyTest {
    @Test fun counts() {
        val t = Tally(day=5)
        t.add(null,false,0,5,3)
        t.add("ads.example.com",true,1,5,3)
        t.add("ads.example.com",true,2,5,23)
        assertEquals(2,t.lookups[3])
        assertEquals(1,t.blocks[3])
        assertEquals(1,t.blocks[23])
        assertEquals(3,t.lookups.sum())
        assertEquals(listOf("ads.example.com" to 2L,"ads.example.com" to 1L),t.recent.toList())
    }

    // Every hour starts again on a new day; the names stay.
    @Test fun rollover() {
        val t = Tally(5,IntArray(24) { 10 },IntArray(24) { 3 })
        t.add("a.com",true,0,5,22)
        t.add(null,false,1,6,0)
        assertEquals(6,t.day)
        assertEquals(1,t.lookups[0])
        assertEquals(1,t.lookups.sum())
        assertEquals(0,t.blocks.sum())
        assertEquals(1,t.top["a.com"])
    }

    // A copy doesn't follow later lookups.
    @Test fun copy() {
        val t = Tally()
        val before = t.copy()
        t.add("a.com",true,0,0,1)
        assertEquals(0,before.lookups.sum())
        assertEquals(0,before.blocks[1])
    }

    @Test fun ring() {
        val t = Tally()
        repeat(Tuning.recent+5) { t.add("n$it.com",true,it.toLong(),0,0) }
        assertEquals(Tuning.recent,t.recent.size)
        assertEquals("n${Tuning.recent+4}.com",t.recent.first().first)
        assertEquals("n5.com",t.recent.last().first)
    }

    // The status card's rows: blocked or not, newest first, a repeated name once, at most Tuning.latest.
    @Test fun latest() {
        val t = Tally()
        t.add("a.com",false,0,0,0)
        t.add("a.com",false,0,0,0)
        t.add("ads.com",true,0,0,0)
        assertEquals(listOf("ads.com" to true,"a.com" to false),t.latest.map { it.name to it.blocked })
        assertTrue(t.latest[0].serial>t.latest[1].serial)
        repeat(Tuning.latest+3) { t.add("n$it.com",false,0,0,0) }
        assertEquals(Tuning.latest,t.copy().latest.size)
    }

    // A full map drops its least blocked name, so the most blocked one stays and a new one gets in.
    @Test fun bound() {
        val t = Tally()
        t.add("big.com",true,0,0,0)
        t.add("big.com",true,0,0,0)
        repeat(Tuning.top) { t.add("n$it.com",true,0,0,0) }
        assertEquals(Tuning.top,t.top.size)
        assertEquals(2,t.top["big.com"])
        assertTrue("n${Tuning.top-1}.com" in t.top)
    }
}
