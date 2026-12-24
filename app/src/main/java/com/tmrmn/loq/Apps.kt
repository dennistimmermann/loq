@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.tmrmn.loq

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class App(val name:String, val pkg:String, val icon:ImageBitmap)

// An app's launcher icon, px across; an adaptive icon draws in the system's mask shape.
private fun Context.app(info:ActivityInfo, px:Int) = App(info.loadLabel(packageManager).toString(),info.packageName,
    Bitmap.createBitmap(px,px,Bitmap.Config.ARGB_8888).also { info.loadIcon(packageManager).apply { setBounds(0,0,px,px) }.draw(android.graphics.Canvas(it)) }.asImageBitmap())

private fun Context.launcherApps():List<App> {
    val px = (40*resources.displayMetrics.density).toInt()
    return packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)
        .map { it.activityInfo }.filter { it.packageName!=packageName }.distinctBy { it.packageName }
        .map { app(it,px) }.sortedBy { it.name.lowercase() }
}

// "Excluded apps": every launcher app with a switch, searchable (pref "excluded", which Filter leaves outside the tunnel).
@Composable
fun ExcludedPage() {
    val c = context()
    val excluded = c.excluded()
    // getStringSet's set must not be modified.
    fun set(pkg:String, on:Boolean) = c.prefs.edit().putStringSet("excluded",excluded.toMutableSet().apply { if(on) add(pkg) else remove(pkg) }).apply()
    // Excluded ones first, as they were on opening, so a row doesn't jump when switched.
    val apps by produceState<List<App>?>(null) { value = withContext(Dispatchers.IO) { c.launcherApps().sortedBy { it.pkg !in excluded } } }
    var query by rememberSaveable { mutableStateOf("") }

    // Rows sit SegmentedGap apart like a Section; the items above them add their own space.
    Screen(string(R.string.excluded),ListItemDefaults.SegmentedGap) {
        item { Note(string(R.string.excluded_note)) }
        item { Search(query) { query=it } }
        val shown = apps?.filter { it.name.contains(query.trim(),true) }
        when {
            shown==null -> item { Box(Modifier.fillMaxWidth().padding(24.dp),Alignment.Center) { LoadingIndicator() } }
            shown.isEmpty() -> item { Note(string(R.string.no_apps)) }
            else -> items(shown.size,{ shown[it].pkg }) { i ->
                val a = shown[i]
                val checked = a.pkg in excluded
                SegmentedListItem(checked=checked,onCheckedChange={ v:Boolean -> set(a.pkg,v) },shapes=segment(i,shown.size),modifier=switch,
                    leadingContent={ Image(a.icon,null,Modifier.size(40.dp)) },trailingContent={ Switched(checked) },colors=rowColors()) { Text(a.name) }
            }
        }
    }
}

@Composable
private fun Search(query:String, set:(String)->Unit) =
    TextField(query,set,Modifier.fillMaxWidth().padding(vertical=12.dp),placeholder={ Text(string(R.string.search_apps)) },singleLine=true,
        leadingIcon={ Icon(painterResource(R.drawable.ic_search),null) },
        trailingIcon={ if(query.isNotEmpty()) IconButton({ set("") }) { Icon(painterResource(R.drawable.ic_close),string(R.string.clear_search)) } },
        shape=RoundedCornerShape(28.dp),
        colors=TextFieldDefaults.colors(focusedIndicatorColor=Color.Transparent,unfocusedIndicatorColor=Color.Transparent))
