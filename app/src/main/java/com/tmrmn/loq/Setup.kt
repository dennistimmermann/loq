package com.tmrmn.loq

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.provider.Settings

// What Loq needs and what the user agreed to, without any UI.
object Setup {
    // Bump when the disclosure text changes materially, so users are asked again.
    const val disclosure = 1

    fun consented(c:Context) = c.consent()>=disclosure
    fun consent(c:Context) = c.local.edit().putInt("consent",disclosure).apply()

    // Onboarding shows until it was finished, skipped or left with Not now.
    fun onboarded(c:Context) = c.local.getBoolean("onboarded",false)
    fun finish(c:Context) = c.local.edit().putBoolean("onboarded",true).apply()

    // The tunnel is up, not just asked for.
    fun running() = Filter.live?.running==true

    // Strict Private DNS sends every lookup encrypted around Loq's routes. Loq is excluded from its own VPN, so its
    // active network is the real one.
    fun strict(c:Context) = c.getSystemService(ConnectivityManager::class.java).run { getLinkProperties(activeNetwork)?.privateDnsServerName!=null }

    // Only the running service can tell; with "Block connections without VPN" everything but DNS is cut off.
    fun alwaysOn() = Filter.live?.isAlwaysOn==true
    fun lockdown() = Filter.live?.isLockdownEnabled==true

    fun network(c:Context) = c.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
    fun vpn(c:Context) = c.startActivity(Intent(Settings.ACTION_VPN_SETTINGS))
}
