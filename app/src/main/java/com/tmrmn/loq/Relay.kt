package com.tmrmn.loq

import android.content.Context
import android.net.DnsResolver
import android.os.ParcelFileDescriptor
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants.EAGAIN
import android.system.OsConstants.EINTR
import android.system.OsConstants.POLLIN
import android.system.StructPollfd
import java.util.concurrent.Executor

// The tunnel loop of one session: answers blocked names itself and hands the rest to Android's resolver, on
// Loq's own default network (the real one, as Loq is outside its VPN).
class Relay(private val c:Context, tun:ParcelFileDescriptor, private val lists:Lists) {
    private val fd = tun.fileDescriptor
    // Closing the tunnel doesn't wake a poll, so stop() writes to this pipe.
    private val wake = Os.pipe()
    private var live = true
    // Answers are a short non-blocking write, fine on the resolver's callback thread.
    private val direct = Executor(Runnable::run)
    private val thread = Thread(::run,"relay").apply { start() }

    // Before the tunnel closes: afterwards its fd number may belong to a new tunnel, so late answers are dropped.
    fun stop() {
        synchronized(this) { live = false }
        Os.write(wake[1],byteArrayOf(0),0,1)
        thread.join()
        wake.forEach(Os::close)
    }

    private fun run() {
        val polls = arrayOf(fd,wake[0]).map { f -> StructPollfd().apply { this.fd = f; events = POLLIN.toShort() } }.toTypedArray()
        val buffer = ByteArray(Tuning.mtu)

        while(true) {
            try {
                Os.poll(polls,-1)
                if(polls[1].revents.toInt()!=0) return
                handle(buffer,Os.read(fd,buffer,0,buffer.size))
            } catch(e:ErrnoException) {
                if(e.errno!=EAGAIN && e.errno!=EINTR) return
            }
        }
    }

    private fun handle(packet:ByteArray, n:Int) {
        val q = Dns.parse(packet,n) ?: return
        val blocked = q.name?.let(lists.rules::blocks)==true
        Activity.add(c,q.name,blocked)
        if(blocked) return write(Dns.reply(q,Dns.blocked(q)))

        // No cancel signal: one signal keeps only its last listener, and stop() already drops late answers.
        DnsResolver.getInstance().rawQuery(null,q.payload(),DnsResolver.FLAG_EMPTY,direct,null,object:DnsResolver.Callback<ByteArray> {
            override fun onAnswer(answer:ByteArray, rcode:Int) = write(Dns.reply(q,answer))
            // The asker retries.
            override fun onError(e:DnsResolver.DnsException) {}
        })
    }

    private fun write(packet:ByteArray) {
        synchronized(this) {
            // A full tunnel drops the answer like a lost packet.
            if(live) try { Os.write(fd,packet,0,packet.size) } catch(e:ErrnoException) {}
        }
    }
}
