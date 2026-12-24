package com.tmrmn.loq

import android.content.Context
import android.content.SharedPreferences
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

// The chosen lists, downloaded and compiled on one serial worker, and the rules the Relay reads.
class Lists(private val c:Context):SharedPreferences.OnSharedPreferenceChangeListener {
    @Volatile var rules = Rules(emptyList(),emptySet())
        private set
    private val worker = Executors.newSingleThreadScheduledExecutor()

    init {
        c.prefs.registerOnSharedPreferenceChangeListener(this)
        worker.execute(::update)
        worker.scheduleWithFixedDelay(::refresh,Tuning.retry,Tuning.retry,TimeUnit.MILLISECONDS)
    }

    fun stop() {
        c.prefs.unregisterOnSharedPreferenceChangeListener(this)
        worker.shutdownNow()
    }

    override fun onSharedPreferenceChanged(p:SharedPreferences, key:String?) {
        if(key in setOf("lists","allowed","blocked")) worker.execute(::update)
    }

    // Rules from the files there are, then the downloads.
    private fun update() {
        build()
        refresh()
    }

    // Downloads every list not fetched within Tuning.refresh, which includes newly chosen ones and failed ones.
    private fun refresh() {
        val stale = c.chosen().filter { System.currentTimeMillis()-c.updated(it)>=Tuning.refresh }
        if(stale.map(::download).any { it }) build()
    }

    private fun build() {
        val lists = c.chosen().mapNotNull { s -> file(s).takeIf(File::exists)?.let { try { Domains.read(it) } catch(e:IOException) { null } } }
        rules = Rules(lists+Domains.compile(c.blocked().asSequence()),c.allowed().toSet())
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
