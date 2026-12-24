package com.tmrmn.loq

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.mutableIntStateOf
import java.time.LocalDateTime

// A lookup as the status card shows it; serial rises with every one, so the card knows the new ones.
class Lookup(val name:String, val blocked:Boolean, val serial:Long)

// Today's counts per local hour, the last lookups, the last blocked names and the most blocked ones. Plain Kotlin, so it is
// tested without Android.
class Tally(var day:Long=0, val lookups:IntArray=IntArray(24), val blocks:IntArray=IntArray(24)) {
    // Newest first: name and time (ms).
    val recent = ArrayDeque<Pair<String,Long>>()
    val top = HashMap<String,Int>()
    // Newest first: the last lookups, blocked or not, for the status card.
    val latest = ArrayDeque<Lookup>()
    private var serial = 0L

    // A new local day starts the counts from 0; the names stay.
    fun roll(today:Long) {
        if(today==day) return

        day = today
        lookups.fill(0)
        blocks.fill(0)
    }

    // An unusual query has no name; it only counts.
    fun add(name:String?, blocked:Boolean, time:Long, today:Long, hour:Int) {
        roll(today)
        lookups[hour]++
        if(name==null) return

        // A name asked again at once (A, then AAAA) stays one row; reverse lookups (an address's name) mean nothing to a person.
        if(name!=latest.firstOrNull()?.name && !name.endsWith(".arpa")) {
            latest.addFirst(Lookup(name,blocked,++serial))
            if(latest.size>Tuning.latest) latest.removeLast()
        }
        if(!blocked) return

        blocks[hour]++
        recent.addFirst(name to time)
        if(recent.size>Tuning.recent) recent.removeLast()
        // When full, the least blocked name makes room, so new ones can still rise.
        if(name !in top && top.size>=Tuning.top) top.remove(top.minBy { it.value }.key)
        top.merge(name,1,Int::plus)
    }

    // Blocked of 100 lookups today.
    val percent get() = lookups.sum().let { if(it==0) 0 else blocks.sum()*100/it }

    fun copy() = Tally(day,lookups.copyOf(),blocks.copyOf()).also { it.recent += recent; it.top += top; it.latest += latest }
}

// Fed by the Relay for every lookup. Only the counts go to local, so they survive restarts; the names stay in memory,
// as the consent promises they are never stored.
object Activity {
    private var tally:Tally? = null
    private var pending = false
    private val main = Handler(Looper.getMainLooper())
    // Bumped on every save and read by read(), so only what shows the counts redraws, not every page as with tick.
    private val stats = mutableIntStateOf(0)

    // Local days, so the counts reset at local midnight.
    private fun today() = LocalDateTime.now().toLocalDate().toEpochDay()

    // The hourly counts are stored comma-separated.
    private fun Context.hours(key:String) = local.getString(key,null)?.split(",")?.map(String::toInt)?.toIntArray() ?: IntArray(24)

    private fun tally(c:Context) = tally ?: Tally(c.local.getLong("day",0),c.hours("lookupHours"),c.hours("blockHours")).also { tally = it }

    @Synchronized fun add(c:Context, name:String?, blocked:Boolean) {
        val now = LocalDateTime.now()
        tally(c).add(name,blocked,System.currentTimeMillis(),now.toLocalDate().toEpochDay(),now.hour)
        if(pending) return

        pending = true
        main.postDelayed({ save(c) },Tuning.redraw)
    }

    // At most every Tuning.redraw, on the main thread: the counts are written and what shows them redraws.
    private fun save(c:Context) {
        val (day,lookups,blocks) = synchronized(this) {
            pending = false
            tally!!.run { Triple(day,lookups.joinToString(","),blocks.joinToString(",")) }
        }
        c.local.edit().putLong("day",day).putString("lookupHours",lookups).putString("blockHours",blocks).apply()
        stats.intValue++
    }

    // For pages, rolled over to today.
    @Synchronized fun read(c:Context):Tally {
        stats.intValue
        return tally(c).apply { roll(today()) }.copy()
    }
}
