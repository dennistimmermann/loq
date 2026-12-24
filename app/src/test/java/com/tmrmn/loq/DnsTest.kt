package com.tmrmn.loq

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

// Expected bytes and checksums were computed by hand, apart from Dns.
class DnsTest {
    private fun hex(s:String) = s.filter { !it.isWhitespace() }.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    private fun parse(p:ByteArray) = Dns.parse(p,p.size)

    private val ip = "4500 003d abcd 0000 4011 4adf c0000201 c0000202"
    private val udp = "9c40 0035 0029 0000"
    // Ads.Example.com
    private val name = "03 416473 07 4578616d706c65 03 636f6d 00"
    private fun query(type:String) = hex(ip+udp+"1234 0100 0001 0000 0000 0000"+name+type+"0001")
    private val question = "1234 8180 0001 %s 0000 0000"+name+"%s 0001"

    @Test fun parseA() {
        val q = parse(query("0001"))!!
        assertEquals("ads.example.com",q.name)
        assertEquals(Dns.A,q.type)
        assertEquals(28,q.dns)
        assertArrayEquals(hex("1234 0100 0001 0000 0000 0000"+name+"0001 0001"),q.payload())
    }

    @Test fun blockedA() = assertArrayEquals(hex(question.format("0001","0001")+"c00c 0001 0001 0000003c 0004 00000000"),Dns.blocked(parse(query("0001"))!!))
    @Test fun blockedAAAA() = assertArrayEquals(hex(question.format("0001","001c")+"c00c 001c 0001 0000003c 0010"+"00".repeat(16)),Dns.blocked(parse(query("001c"))!!))
    @Test fun blockedOther() = assertArrayEquals(hex(question.format("0000","0010")),Dns.blocked(parse(query("0010"))!!))

    // An OPT record in the additional section is forwarded, and left out of a blocked answer.
    @Test fun edns() {
        val p = hex("4500 0048 abcd 0000 4011 4ad4 c0000201 c0000202 9c40 0035 0034 0000 1234 0100 0001 0000 0000 0001"+name+"0001 0001"+"00 0029 1000 00 00 0000 0000")
        val q = parse(p)!!
        assertEquals("ads.example.com",q.name)
        assertEquals(p.copyOfRange(28,p.size).toList(),q.payload().toList())
        assertArrayEquals(hex(question.format("0001","0001")+"c00c 0001 0001 0000003c 0004 00000000"),Dns.blocked(q))
    }

    @Test fun reply() {
        val answer = hex(question.format("0001","0001")+"c00c 0001 0001 0000012c 0004 5db8d822")
        val r = Dns.reply(parse(query("0001"))!!,answer)
        assertArrayEquals(hex("4500 004d 0000 0000 4011 f69c c0000202 c0000201"+"0035 9c40 0039 fb53")+answer,r)
    }

    @Test fun truncated() {
        val answer = hex(question.format("0001","0010")+"00".repeat(Tuning.mtu))
        val r = Dns.reply(parse(query("0010"))!!,answer)
        assertEquals(28+12+21,r.size)
        assertArrayEquals(hex("1234 8380 0001 0000 0000 0000"+name+"0010 0001"),r.copyOfRange(28,r.size))
    }

    // Other opcodes, several questions and other classes go upstream as they are.
    @Test fun unusual() {
        val notify = hex(ip+udp+"1234 2100 0001 0000 0000 0000"+name+"0001 0001")
        val two = hex(ip+udp+"1234 0100 0002 0000 0000 0000"+name+"0001 0001")
        val chaos = hex(ip+udp+"1234 0100 0001 0000 0000 0000"+name+"0010 0003")
        listOf(notify,two,chaos).forEach { p -> val q = parse(p); assertNotNull(q); assertNull(q!!.name) }
    }

    @Test fun malformed() {
        val ok = query("0001")
        fun with(i:Int, v:Int) = ok.copyOf().also { it[i] = v.toByte() }
        listOf(
            ok.copyOf(19), // too short
            ok.copyOf(ok.size-1), // shorter than its total length
            with(0,0x65), // IPv6
            with(9,6), // TCP
            with(6,0x20), // a fragment
            with(23,80), // not port 53
            with(30,0x81), // a response
            with(40,64), // a label too long
            with(40,40), // a label past the end
            ok.copyOf(ok.size-3).also { it[3] = (ok.size-3).toByte(); it[25] = (ok.size-23).toByte() }, // no type and class
        ).forEach { assertNull(parse(it)) }
    }
}
