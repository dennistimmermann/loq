@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.tmrmn.loq

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource

// "Activity": today's counts, then the names blocked lately (a tap allows one) and the most blocked ones.
@Composable
fun ActivityPage() {
    val c = context()
    val t = Activity.read(c)
    val allowed = c.allowed()
    val percent = if(t.lookups==0) 0 else t.blocks*100/t.lookups
    val top = t.top.entries.sortedByDescending { it.value }.take(Tuning.ranked)

    Screen(string(R.string.activity)) {
        if(!c.on()) item { Note(string(R.string.activity_off)) }
        item { Section(null,{ Item(it,R.drawable.ic_visibility_off,pluralStringResource(R.plurals.activity_today,t.lookups,t.blocks,t.lookups,percent)) }) }
        if(t.recent.isEmpty()) {
            item { Heading(string(R.string.recent)) }
            item { Note(string(R.string.nothing_blocked)) }
            return@Screen
        }

        item { Note(string(R.string.recent_note)) }
        item {
            Section(string(R.string.recent),*t.recent.map { (name,time) -> @Composable { s:ListItemShapes ->
                val d = Domains.clean(name)
                val done = d in allowed
                Item(s,null,name,if(done) string(R.string.allowed) else ago(time),
                    { c.prefs.edit().putStringSet("allowed",allowed+d!!).apply() },enabled=d!=null && !done)
            } }.toTypedArray())
        }
        item {
            Section(string(R.string.top),*top.map { (name,n) -> @Composable { s:ListItemShapes ->
                Item(s,null,name,trailing={ Text("%,d".format(n)) })
            } }.toTypedArray())
        }
    }
}
