@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.tmrmn.loq

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.dp

// "Activity": today's counts as a picture and in words, then the names blocked lately (a tap allows one) and the most blocked ones.
@Composable
fun ActivityPage() {
    val c = context()
    val t = Activity.read(c)
    val allowed = c.allowed()
    val lookups = t.lookups.sum()
    val blocks = t.blocks.sum()
    val percent = if(lookups==0) 0 else blocks*100/lookups
    val top = t.top.entries.sortedByDescending { it.value }.take(Tuning.ranked)
    val recent = string(R.string.recent)
    val ranked = string(R.string.top)

    // Rows sit SegmentedGap apart, one lazy item each; the items above them keep a Screen's usual 12 dp between them.
    Screen(string(R.string.activity),ListItemDefaults.SegmentedGap) {
        item {
            Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Hours(t,c.on(),Modifier.fillMaxWidth().wrapContentWidth())
                if(!c.on()) Note(string(R.string.activity_off))
                Section(null,{ Item(it,R.drawable.ic_visibility_off,pluralStringResource(R.plurals.activity_today,lookups,blocks,lookups,percent)) })
                if(t.recent.isNotEmpty()) Note(string(R.string.recent_note))
            }
        }
        if(t.recent.isEmpty()) {
            item { Heading(recent) }
            item { Note(string(R.string.nothing_blocked)) }
            return@Screen
        }

        rows(recent,t.recent) { s,(name,time) ->
            val d = Domains.clean(name)
            val done = d in allowed
            Item(s,null,name,if(done) string(R.string.allowed) else ago(time),
                { c.prefs.edit().putStringSet("allowed",allowed+d!!).apply() },enabled=d!=null && !done)
        }
        rows(ranked,top) { s,(name,n) -> Item(s,null,name,trailing={ Text("%,d".format(n)) }) }
    }
}

// A Section as lazy items: its heading, then one item per row.
private fun <T> LazyListScope.rows(title:String, rows:List<T>, row:@Composable (ListItemShapes,T)->Unit) {
    item { Heading(title) }
    items(rows.size) { i -> row(segment(i,rows.size),rows[i]) }
}
