package com.tmrmn.loq

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// The main page's card: the last lookups as the Redacted rows, Loq's state in a word and today's counts; a tap opens
// Activity. It reads Activity's own counts, so they redraw only the card.
@Composable
fun Status(on:Boolean, alert:Boolean) {
    val nav = LocalNav.current
    val t = Activity.read(LocalContext.current)
    val lookups = t.lookups.sum()
    val mood = when { alert -> Mood.Alert; on -> Mood.On; else -> Mood.Off }
    val ink = if(mood==Mood.Off) Brand.dim else Brand.name

    Surface({ nav.open(Page.Activity) },Modifier.fillMaxWidth(),shape=RoundedCornerShape(28.dp),color=Brand.ground,contentColor=Brand.name) {
        Column {
            Redaction(t.latest,mood,string(R.string.nothing_seen),Modifier.fillMaxWidth().aspectRatio(2f))
            Column(Modifier.padding(24.dp,0.dp,24.dp,20.dp),Arrangement.spacedBy(8.dp)) {
                Row {
                    Text(string(when(mood) { Mood.On -> R.string.protecting; Mood.Off -> R.string.off; Mood.Alert -> R.string.attention }),
                        Modifier.weight(1f).alignByBaseline(),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
                    Text(string(R.string.activity),Modifier.alignByBaseline(),Brand.note,style=MaterialTheme.typography.labelLarge)
                }
                Row {
                    Figure("%,d".format(t.blocks.sum()),string(R.string.blocked_today),when(mood) { Mood.On -> accent(); Mood.Off -> Brand.dim; Mood.Alert -> Brand.alert })
                    Figure("%,d".format(lookups),pluralStringResource(R.plurals.lookups,lookups),ink)
                    Figure("${t.percent} %",string(R.string.share),ink)
                }
            }
        }
    }
}

// A count in the wordmark's face over what it counts.
@Composable
private fun RowScope.Figure(value:String, label:String, colour:Color) = Column(Modifier.weight(1f)) {
    Text(value,color=colour,fontFamily=serif,fontSize=36.sp,lineHeight=40.sp,maxLines=1,softWrap=false)
    Text(label,color=Brand.note,style=MaterialTheme.typography.labelMedium)
}
