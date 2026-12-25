package com.tmrmn.loq

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// The main page's card: Loq's state in a word with the Use Loq switch, and today's counts;
// a tap opens Activity. It reads Activity's own counts, so they redraw only the card.
@Composable
fun Status(on:Boolean, alert:Boolean) {
    val nav = LocalNav.current
    val c = LocalContext.current
    val start = turnOn()
    val use = string(R.string.use)
    val t = Activity.read(c)
    val lookups = t.lookups.sum()
    val mood = when { alert -> Mood.Alert; on -> Mood.On; else -> Mood.Off }
    val ink = if(mood==Mood.Off) Brand.dim else Brand.name

    val shape = RoundedCornerShape(28.dp)
    // The darkest grey of the mark, not black, so the card sits on the page instead of cutting a hole in it.
    val card = colorResource(R.color.accent_light)
    // A labelled click so TalkBack says where the card leads, now that the switch took the Activity label's place.
    Surface(Modifier.fillMaxWidth().clip(shape).clickable(onClickLabel=string(R.string.activity)) { nav.open(Page.Activity) },shape=shape,color=card,contentColor=Brand.name) {
        Column {
            Column(Modifier.padding(24.dp,20.dp,24.dp,20.dp),Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text(string(when(mood) { Mood.On -> R.string.protecting; Mood.Off -> R.string.off; Mood.Alert -> R.string.attention }),
                        Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
                    Switch(on,{
                        when {
                            !it -> turn(c,false)
                            Setup.consented(c) -> start()
                            else -> nav.open(Page.Agree)
                        }
                    },Modifier.semantics { contentDescription=use },colors=SwitchDefaults.colors(
                        checkedThumbColor=card,checkedTrackColor=accent(),
                        uncheckedThumbColor=Brand.dim,uncheckedTrackColor=card,uncheckedBorderColor=Brand.dim))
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
