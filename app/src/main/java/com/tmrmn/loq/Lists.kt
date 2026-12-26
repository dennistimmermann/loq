package com.tmrmn.loq

import android.content.Context
import android.content.SharedPreferences
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

// The chosen and added lists, downloaded and compiled in the background, and the rules the Relay reads.
class Lists(private val c:Context):SharedPreferences.OnSharedPreferenceChangeListener {
    // Loaded before the Relay starts, so the first lookups are already filtered.
    @Volatile var rules = load()
        private set
    private val refreshing = downloads.scheduleWithFixedDelay({ refresh(c); rebuild() },0,Tuning.retry,TimeUnit.MILLISECONDS)

    companion object {
        // Shared by every session, so an old session's download never writes the same file as a new one's.
        private val downloads = Executors.newSingleThreadScheduledExecutor()
        // Apart from downloads, so a changed list or domain takes effect at once.
        private val builds = Executors.newSingleThreadExecutor()
        // While "Update now" runs, for the Lists page.
        @Volatile var busy = false
            private set

        // Drops a removed list's file and local keys, after any running download, also while Loq is off.
        fun forget(c:Context, url:String) {
            val app = c.applicationContext
            val id = feed(url)
            downloads.execute {
                // Added again meanwhile.
                if(present(app,id)) return@execute

                file(app,id).delete()
                app.local.edit().apply { listOf("Count","Updated","Etag","Failed").forEach { remove(id+it) } }.apply()
            }
        }

        private fun present(c:Context, id:String) = c.feeds().any { it.id==id }
        private fun file(c:Context, id:String) = File(c.filesDir,id+".bin")

        // "Update now": every list, whatever its age, also while Loq is off; a running session takes them up at once.
        fun reload(c:Context) {
            val app = c.applicationContext
            busy = true
            tick.intValue++
            downloads.execute {
                refresh(app,true)
                busy = false
                tick.intValue++
                Filter.live?.rebuild()
            }
        }

        // Downloads every list not fetched within Tuning.refresh, which includes new and failed ones, or all.
        private fun refresh(c:Context, all:Boolean=false) {
            val stale = c.feeds().filter { all || c.failed(it.id) || System.currentTimeMillis()-c.updated(it.id)>=Tuning.refresh }
            // A list removed while waiting isn't fetched.
            stale.forEach { if(present(c,it.id)) download(c,it) }
        }

        // On failure the previous file stays and the list counts as failed until a download succeeds. Errors are caught, as
        // one would end the scheduled refresh.
        private fun download(c:Context, f:Feed) {
            val ok = try { fetch(c,f) } catch(e:Exception) { false } catch(e:OutOfMemoryError) { false }
            if(!ok && present(c,f.id)) c.local.edit().putBoolean(f.id+"Failed",true).apply()
        }

        // False for an error answer and for a list that is empty (a web page, say) or over Tuning.entries.
        private fun fetch(c:Context, f:Feed):Boolean {
            val http = URL(f.url).openConnection() as HttpURLConnection
            http.connectTimeout = Tuning.timeout
            http.readTimeout = Tuning.timeout
            if(file(c,f.id).exists()) c.etag(f.id)?.let { http.setRequestProperty("If-None-Match",it) }
            try {
                val edit = c.local.edit()
                when(http.responseCode) {
                    HttpURLConnection.HTTP_NOT_MODIFIED -> {}
                    HttpURLConnection.HTTP_OK -> {
                        val hashes = http.inputStream.bufferedReader().useLines { lines ->
                            Domains.compile(Domains.parse(lines).onEachIndexed { i,_ -> check(i<Tuning.entries) })
                        }
                        if(hashes.isEmpty()) return false
                        // Removed while downloading: its file and keys are gone and stay gone.
                        if(!present(c,f.id)) return true

                        Domains.write(file(c,f.id),hashes)
                        edit.putInt(f.id+"Count",hashes.size).putString(f.id+"Etag",http.getHeaderField("ETag"))
                    }
                    else -> return false
                }
                if(present(c,f.id)) edit.putLong(f.id+"Updated",System.currentTimeMillis()).remove(f.id+"Failed").apply()
                return true
            } finally {
                http.disconnect()
            }
        }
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
        if(key !in setOf("lists","custom","allowed","blocked")) return

        rebuild()
        if(key=="lists" || key=="custom") downloads.execute { refresh(c); rebuild() }
    }

    // Also after a refresh that downloaded nothing: an earlier session's download may have finished since this session loaded.
    fun rebuild() = builds.execute { rules = load() }

    private fun load():Rules {
        val lists = c.feeds().mapNotNull { f -> file(c,f.id).takeIf(File::exists)?.let { try { Domains.read(it) } catch(e:IOException) { null } } }
        return Rules(lists+Domains.compile(c.blocked().asSequence()),c.allowed().toSet())
    }
}
