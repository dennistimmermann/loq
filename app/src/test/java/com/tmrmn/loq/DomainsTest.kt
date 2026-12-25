package com.tmrmn.loq

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DomainsTest {
    private fun parse(text:String) = Domains.parse(text.lineSequence()).toList()
    private fun rules(blocked:List<String>, allowed:Set<String> = emptySet()) = Rules(listOf(Domains.compile(blocked.asSequence())),allowed)

    @Test fun hostsLines() = assertEquals(listOf("ads.example.com","tracker.net"),parse("0.0.0.0 ads.example.com\n:: tracker.net\n127.0.0.1 kept.out.com"))
    @Test fun domainLines() = assertEquals(listOf("ads.example.com","b.org"),parse("ads.example.com\n\n  b.org  "))

    // StevenBlack's header.
    @Test fun header() = assertEquals(emptyList<String>(),parse("""
        127.0.0.1 localhost
        127.0.0.1 localhost.localdomain
        127.0.0.1 local
        255.255.255.255 broadcasthost
        ::1 localhost
        ::1 ip6-localhost
        ::1 ip6-loopback
        fe80::1%lo0 localhost
        ff00::0 ip6-localnet
        ff02::1 ip6-allnodes
        0.0.0.0 0.0.0.0
    """))

    @Test fun comments() = assertEquals(listOf("a.com","b.com"),parse("# Title: list\na.com # ad server\n#c.com\n0.0.0.0 b.com#x"))
    @Test fun adblock() = assertEquals(listOf("ads.com","b.com"),parse("""
        [Adblock Plus 2.0]
        ! Title: list
        ||ads.com^
        ||*.b.com^
        @@||good.com^
        ||c.com^${'$'}third-party
        ||d.com/ads^
        ||e.com
        e.com##.banner
        f.com#@#.ad
        ##.ad
    """))

    @Test fun cosmeticInComment() = assertEquals(listOf("ads.example","b.com"),parse("0.0.0.0 ads.example # was example.com##.advert\nb.com # see c.com##.x"))

    @Test fun wildcardAndDot() = assertEquals(listOf("a.com","b.com"),parse("*.a.com\nB.Com."))

    @Test fun clean() {
        assertEquals("ex-ample.co.uk",Domains.clean(" Ex-Ample.CO.uk. "))
        assertEquals("_dmarc.a.com",Domains.clean("_dmarc.a.com"))
        listOf("","localhost","a..com",".a.com","-a.com","a-.com","a b.com","ä.com","1.2.3.4","a.com/x","a".repeat(64)+".com","a.".repeat(127)+"com")
            .forEach { assertNull(it,Domains.clean(it)) }
    }

    @Test fun subdomains() {
        val r = rules(listOf("ads.example.com"))
        assertTrue(r.blocks("ads.example.com"))
        assertTrue(r.blocks("x.y.ads.example.com"))
        assertFalse(r.blocks("example.com"))
        assertFalse(r.blocks("badads.example.com"))
    }

    @Test fun allowWins() {
        val r = rules(listOf("example.com"),setOf("good.example.com"))
        assertTrue(r.blocks("bad.example.com"))
        assertFalse(r.blocks("good.example.com"))
        assertFalse(r.blocks("a.good.example.com"))
    }

    @Test fun compileSortsAndDedupes() {
        val h = Domains.compile(sequenceOf("b.com","a.com","b.com"))
        assertEquals(2,h.size)
        assertArrayEquals(h.sortedArray(),h)
    }

    // Known FNV-1a 64 values.
    @Test fun hash() {
        assertEquals(-0x340d631b7bdddcdbL,Domains.hash(""))
        assertEquals(0xaf63dc4c8601ec8cUL.toLong(),Domains.hash("a"))
        assertEquals(Domains.hash("b.com"),Domains.hash("a.b.com",2))
    }

    @Test fun bin() {
        val f = File.createTempFile("list",".bin")
        val h = Domains.compile(sequenceOf("a.com","b.org","c.net"))
        Domains.write(f,h)
        assertArrayEquals(h,Domains.read(f))
        f.delete()
    }
}
