package com.tmrmn.loq

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.VpnService
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

// Quick Settings tile for the same switch as the app's "Use Loq".
class Toggle:TileService() {
    // Kept in a field: SharedPreferences holds listeners weakly. Follows the app's switch while shown.
    private val changed = SharedPreferences.OnSharedPreferenceChangeListener { _,key -> if(key=="on") sync() }

    companion object {
        // Filter calls it when the tunnel comes up or goes down, so a shown tile follows always-on starts and revokes.
        fun refresh(c:Context) = requestListeningState(c,ComponentName(c,Toggle::class.java))
    }

    override fun onStartListening() {
        local.registerOnSharedPreferenceChangeListener(changed)
        sync()
    }

    override fun onStopListening() = local.unregisterOnSharedPreferenceChangeListener(changed)

    // The disclosure and Android's VPN dialog need the app, so a first turning on opens it.
    override fun onClick() {
        when {
            on() -> turn(this,false)
            Setup.consented(this) && VpnService.prepare(this)==null -> turn(this,true)
            else -> startActivityAndCollapse(PendingIntent.getActivity(this,0,Intent(this,Main::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),PendingIntent.FLAG_IMMUTABLE))
        }
        sync()
    }

    private fun sync() {
        qsTile?.apply { state = if(on()) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE; updateTile() }
    }
}
