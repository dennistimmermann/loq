package com.tmrmn.loq

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

// Turns Loq on, through Android's VPN dialog when it is needed; done runs afterwards either way.
@Composable
fun turnOn(done:()->Unit={}):()->Unit {
    val c = context()
    val dialog = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if(it.resultCode==Activity.RESULT_OK) turn(c,true)
        done()
    }
    return { turn(c,true)?.let { dialog.launch(it) } ?: done() }
}

private val does = listOf(R.drawable.ic_search to R.string.sees, R.drawable.ic_shield to R.string.answers)
private val nevers = listOf(R.drawable.ic_visibility_off to R.string.keeps, R.drawable.ic_cloud_off to R.string.offline)

// The disclosure before Android's VPN dialog, asked once per Setup.disclosure.
@Composable
fun AgreePage() {
    val c = context()
    val nav = LocalNav.current
    val start = turnOn(nav::back)
    val big = Modifier.fillMaxWidth().heightIn(min=56.dp)
    fun rows(list:List<Pair<Int,Int>>) = list.map { (icon,text) -> @Composable { s:ListItemShapes -> Item(s,icon,string(text)) } }.toTypedArray()

    Screen(string(R.string.agree_title)) {
        item { Note(string(R.string.agree_text)) }
        item { Section(string(R.string.uses),*rows(does)) }
        item { Section(string(R.string.never),*rows(nevers)) }
        item { Note(string(R.string.agree_hint)) }
        item {
            Button({ Setup.consent(c); start() },big) { Text(string(R.string.agree_continue)) }
            TextButton(nav::back,big) { Text(string(R.string.not_now)) }
        }
    }
}
