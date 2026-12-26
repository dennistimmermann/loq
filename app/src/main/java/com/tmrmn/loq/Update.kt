package com.tmrmn.loq

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

// Installing an update ends the tunnel; without Always-on nothing would start it again.
class Update:BroadcastReceiver() {
    override fun onReceive(c:Context, intent:Intent) {
        if(intent.action==Intent.ACTION_MY_PACKAGE_REPLACED && c.on()) turn(c,true)
    }
}
