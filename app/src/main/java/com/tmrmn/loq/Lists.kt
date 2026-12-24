package com.tmrmn.loq

import android.content.Context
import android.content.SharedPreferences
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

// The chosen lists, downloaded and compiled in the background, and the rules the Relay reads.
class Lists(private val c:Context):SharedPreferences.OnSharedPreferenceChangeListener {
    // Loaded before the Relay starts, so the first lookups are already filtered.
    @Volatile var rules = load()
        private set
    private val refreshing = downloads.scheduleWithFixedDelay({ refresh() },0,Tuning.retry,TimeUnit.MILLISECONDS)

    companion object {
        // Shared by every session, so an old session's download never writes the same file as a new one's.
        private val downloads = Executors.newSingleThreadScheduledExecutor()
        // Apart from downloads, so a changed list or domain takes effect at once.
        private val builds = Executors.newSingleThreadExecutor()
        // While "Update now" runs, for the Lists page.
        @Volatile var busy = false
            private set
    }

    init {
        c.prefs.registerOnSharedPreferenceChangeListener(this)
    }

    // A running download finishes; its file is good for the next session.
    fun stop() {
        c.prefs.unregisterOnSharedPreferenceChangeListener(this)
        refreshing.cancel(false)
    }

    override fun onSharedPreferenceChanged(p:SharedPreferences, key:String?) {
        if(key !in setOf("lists","allowed","blocked")) return

        builds.execute { rules = load() }
        if(key=="lists") downloads.execute { refresh() }
    }

    // "Update now": every chosen list, whatever its age.
    fun reload() {
        busy = true
        tick.intValue++
        downloads.execute {
            refresh(true)
            busy = false
            tick.intValue++
        }
    }

    // Downloads every list not fetched within Tuning.refresh, which includes newly chosen ones and failed ones, or all.
    private fun refresh(all:Boolean=false) {
        val stale = c.chosen().filter { all || System.currentTimeMillis()-c.updated(it)>=Tuning.refresh }
        if(stale.map(::download).any { it }) builds.execute { rules = load() }
    }

    private fun load():Rules {
        val lists = c.chosen().mapNotNull { s -> file(s).takeIf(File::exists)?.let { try { Domains.read(it) } catch(e:IOException) { null } } }
        return Rules(lists+Domains.compile(c.blocked().asSequence()),c.allowed().toSet())
    }

    // True when a new file was written; on failure the previous one stays.
    private fun download(s:Source):Boolean = try {
        val http = URL(s.url).openConnection() as HttpURLConnection
        http.connectTimeout = Tuning.timeout
        http.readTimeout = Tuning.timeout
        if(file(s).exists()) c.etag(s)?.let { http.setRequestProperty("If-None-Match",it) }
        try {
            when(http.responseCode) {
                HttpURLConnection.HTTP_NOT_MODIFIED -> {
                    c.local.edit().putLong(s.id+"Updated",System.currentTimeMillis()).apply()
                    false
                }
                HttpURLConnection.HTTP_OK -> {
                    val hashes = http.inputStream.bufferedReader().useLines { Domains.compile(Domains.parse(it)) }
                    Domains.write(file(s),hashes)
                    c.local.edit().putInt(s.id+"Count",hashes.size).putLong(s.id+"Updated",System.currentTimeMillis())
                        .putString(s.id+"Etag",http.getHeaderField("ETag")).apply()
                    true
                }
                else -> false
            }
        } finally {
            http.disconnect()
        }
    } catch(e:Exception) {
        // Also Domains.write's error; an exception would end the scheduled refresh.
        false
    }

    private fun file(s:Source) = File(c.filesDir,s.id+".bin")
}
