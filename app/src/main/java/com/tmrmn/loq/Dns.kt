package com.tmrmn.loq

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream

// DNS over IPv4 and UDP, as it comes out of the tunnel: reading queries, answering blocked names, wrapping replies.
object Dns {
    const val A = 1
    const val AAAA = 28

    // A query and the packet it came in. name is null for unusual queries (other opcodes or classes, several
    // questions), which are forwarded untouched; question is where the question section ends.
    class Query(val packet:ByteArray, val dns:Int, val question:Int, val name:String?, val type:Int) {
        fun payload() = packet.copyOfRange(dns,packet.size)
    }

    // Null for anything Loq can't read, which is dropped.
    fun parse(p:ByteArray, n:Int):Query? {
        if(n<20 || u8(p,0) ushr 4!=4) return null

        val ip = (u8(p,0) and 15)*4
        val total = u16(p,2)
        val fragment = u16(p,6) and 0x3fff!=0
        if(ip<20 || total>n || total<ip+8+12 || u8(p,9)!=17 || fragment) return null

        val dns = ip+8
        val end = ip+u16(p,ip+4)
        if(u16(p,ip+2)!=53 || end<dns+12 || end>total) return null

        val flags = u16(p,dns+2)
        if(flags and 0x8000!=0) return null
        val packet = p.copyOf(end)
        if(flags and 0x7800!=0 || u16(p,dns+4)!=1) return Query(packet,dns,dns+12,null,0)

        val name = StringBuilder()
        var i = dns+12
        while(true) {
            if(i>=end) return null
            val len = u8(p,i++)
            if(len==0) break
            if(len>63 || i+len>end) return null
            if(name.isNotEmpty()) name.append('.')
            for(k in i until i+len) name.append(u8(p,k).toChar().lowercaseChar())
            i += len
        }
        if(i+4>end) return null

        val type = u16(p,i)
        if(u16(p,i+2)!=1) return Query(packet,dns,dns+12,null,0)
        return Query(packet,dns,i+4,name.toString(),type)
    }

    // 0.0.0.0 for A, :: for AAAA, an empty NOERROR answer for other types. RD and CD are copied, RA is set.
    fun blocked(q:Query):ByteArray {
        val p = q.packet
        val size = when(q.type) { A -> 4; AAAA -> 16; else -> 0 }
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).run {
            writeShort(u16(p,q.dns))
            writeShort(0x8080 or (u16(p,q.dns+2) and 0x0110))
            writeShort(1)
            writeShort(if(size>0) 1 else 0)
            writeInt(0)
            write(p,q.dns+12,q.question-q.dns-12)
            if(size>0) {
                // The name as a pointer to the question.
                writeShort(0xc00c)
                writeShort(q.type)
                writeShort(1)
                writeInt(Tuning.ttl)
                writeShort(size)
                write(ByteArray(size))
            }
        }
        return bytes.toByteArray()
    }

    // The answer in an IPv4/UDP packet back to the asker.
    fun reply(q:Query, answer:ByteArray):ByteArray {
        val dns = if(28+answer.size<=Tuning.mtu) answer else truncate(q,answer)
        val p = q.packet
        val n = 28+dns.size
        val r = ByteArray(n)

        r[0] = 0x45
        put16(r,2,n)
        r[8] = 64
        r[9] = 17
        p.copyInto(r,12,16,20)
        p.copyInto(r,16,12,16)
        put16(r,10,checksum(r,0,20))

        put16(r,20,u16(p,q.dns-6))
        put16(r,22,u16(p,q.dns-8))
        put16(r,24,8+dns.size)
        dns.copyInto(r,28)
        // The pseudo-header: both addresses, the protocol and the UDP length. 0 means no checksum, so it becomes 0xffff.
        put16(r,26,checksum(r,20,n,sum(r,12,20)+17+8+dns.size).takeIf { it!=0 } ?: 0xffff)
        return r
    }

    // shortcut: TC with the question only makes the asker retry over TCP, which Loq doesn't serve (Tuning.mtu).
    private fun truncate(q:Query, answer:ByteArray):ByteArray {
        val question = q.packet.copyOfRange(q.dns+12,q.question)
        val t = answer.copyOf(12)+question
        t[2] = (t[2].toInt() or 2).toByte()
        put16(t,4,if(question.isEmpty()) 0 else 1)
        for(i in 6 until 12) t[i] = 0
        return t
    }

    private fun sum(b:ByteArray, from:Int, to:Int, start:Int=0):Int {
        var s = start
        for(i in from until to step 2) s += u8(b,i) shl 8 or (if(i+1<to) u8(b,i+1) else 0)
        while(s>0xffff) s = (s and 0xffff)+(s ushr 16)
        return s
    }

    private fun checksum(b:ByteArray, from:Int, to:Int, start:Int=0) = sum(b,from,to,start).inv() and 0xffff

    private fun u8(b:ByteArray, i:Int) = b[i].toInt() and 0xff
    private fun u16(b:ByteArray, i:Int) = u8(b,i) shl 8 or u8(b,i+1)

    private fun put16(b:ByteArray, i:Int, v:Int) {
        b[i] = (v ushr 8).toByte()
        b[i+1] = v.toByte()
    }
}
