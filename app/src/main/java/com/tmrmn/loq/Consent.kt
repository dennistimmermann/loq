package com.tmrmn.loq

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

// Turns Loq on, through Android's VPN dialog when it is needed; done gets whether Android allowed it. Allowed only means
// asked for: the tunnel may still fail to start (Setup.running).
@Composable
fun turnOn(done:(Boolean)->Unit={}):()->Unit {
    val c = context()
    val dialog = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val ok = it.resultCode==Activity.RESULT_OK
        if(ok) turn(c,true)
        done(ok)
    }
    return { turn(c,true)?.let { dialog.launch(it) } ?: done(true) }
}

private val does = listOf(R.drawable.ic_search to R.string.sees, R.drawable.ic_shield to R.string.answers)
private val nevers = listOf(R.drawable.ic_visibility_off to R.string.keeps, R.drawable.ic_cloud_off to R.string.offline)

// The disclosure before Android's VPN dialog, asked once per Setup.disclosure: in onboarding with its progress, where next
// follows Android's yes and Not now ends onboarding, or standalone (progress null, Page.Agree) from the status card's
// switch, which goes back after the dialog either way and on Not now.
@Composable
fun AgreePage(progress:List<Boolean>?=null, next:()->Unit={}) {
    val c = context()
    val nav = LocalNav.current
    val start = turnOn { if(progress==null) nav.back() else if(it) next() }
    fun rows(list:List<Pair<Int,Int>>) = list.map { (icon,text) -> @Composable { s:ListItemShapes -> Item(s,icon,string(text)) } }.toTypedArray()

    Flow(progress,string(R.string.agree_continue),{ Setup.consent(c); start() },string(R.string.not_now),{ if(progress==null) nav.back() else nav.finish(c) },art={
        Header(R.drawable.ic_shield,string(R.string.agree_title),string(R.string.agree_text))
    }) {
        Section(string(R.string.uses),*rows(does))
        Section(string(R.string.never),*rows(nevers))
        Text(string(R.string.agree_hint),Modifier.padding(horizontal=4.dp),MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.bodyMedium)
    }
}
