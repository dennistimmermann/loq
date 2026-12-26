package com.tmrmn.loq

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.service.quicksettings.TileService
import android.system.OsConstants

// Switches Loq on or off. Returns Android's VPN consent dialog when it must be shown first; once it comes back
// with RESULT_OK, call again.
fun turn(c:Context, on:Boolean):Intent? {
    if(on) VpnService.prepare(c)?.let { return it }

    c.local.edit().putBoolean("on",on).apply {
        if(on) putBoolean("granted",true)
    }.apply()
    c.startService(Intent(c,Filter::class.java))
    return null
}

// The VPN that only DNS enters: one fake server routed into the tunnel, everything else stays outside.
class Filter:VpnService() {
    private var tun:ParcelFileDescriptor? = null
    private var lists:Lists? = null
    private var relay:Relay? = null
    // Kept in a field: SharedPreferences holds listeners weakly.
    private val changed = SharedPreferences.OnSharedPreferenceChangeListener { _,key -> if(key=="excluded") swap() }

    companion object {
        // 192.0.2.0/24 is reserved for documentation, so it can't clash with a real network.
        const val address = "192.0.2.1"
        const val server = "192.0.2.2"
        @Volatile var live:Filter? = null
    }

    override fun onCreate() {
        super.onCreate()
        live = this
        prefs.registerOnSharedPreferenceChangeListener(changed)
    }

    override fun onStartCommand(intent:Intent?, flags:Int, id:Int):Int {
        // Android starts an always-on VPN with this action.
        if(intent?.action==SERVICE_INTERFACE) local.edit().putBoolean("on",true).apply()

        if(on()) start() else stop()
        return START_STICKY
    }

    private fun start() {
        if(tun!=null) return

        tun = establish() ?: return off()
        lists = Lists(this).also { relay = Relay(this,tun!!,it) }
        // Pages read always-on and lockdown from the running service.
        shown()
    }

    // Null when the consent was revoked meanwhile.
    private fun establish():ParcelFileDescriptor? {
        val b = Builder().setSession(getString(R.string.app_name)).addAddress(address,32).addDnsServer(server).addRoute(server,32)
            // AAAA questions travel over IPv4; without this Android would block IPv6 entirely.
            .allowFamily(OsConstants.AF_INET6)
            // Loq's own lookups and downloads go around the tunnel, so they need no protect().
            .addDisallowedApplication(packageName)
            .setMetered(false).setMtu(Tuning.mtu)
        // An uninstalled app throws; it has no lookups to exclude.
        excluded().forEach { try { b.addDisallowedApplication(it) } catch(e:PackageManager.NameNotFoundException) {} }
        return b.establish()
    }

    // Excluded apps changed: the new tunnel takes over from the old one, so lookups keep working; only those in flight are
    // dropped and retried by the asker.
    private fun swap() {
        if(tun==null) return

        val next = establish() ?: return off()
        relay?.stop()
        relay = Relay(this,next,lists!!)
        tun?.close()
        tun = next
    }

    private fun stop() {
        close()
        stopSelf()
    }

    // The Relay stops before the tunnel closes, so nothing of this session reaches the next one.
    private fun close() {
        relay?.stop()
        lists?.stop()
        relay = null
        lists = null
        tun?.close()
        tun = null
    }

    private fun off() {
        local.edit().putBoolean("on",false).apply()
        stop()
    }

    val running get() = tun!=null

    fun rebuild() = lists?.rebuild()

    // Another VPN took the slot.
    override fun onRevoke() = off()

    override fun onDestroy() {
        prefs.unregisterOnSharedPreferenceChangeListener(changed)
        shown()
        close()
        live = null
        super.onDestroy()
    }

    // Pages and the Quick Settings tile show whether the tunnel runs, so both hear when that changes.
    private fun shown() {
        tick.intValue++
        TileService.requestListeningState(this,ComponentName(this,Toggle::class.java))
    }
}
