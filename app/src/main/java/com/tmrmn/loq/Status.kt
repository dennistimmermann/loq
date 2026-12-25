package com.tmrmn.loq

import android.animation.ValueAnimator
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// The main page's card: Loq's state in a word with the Use Loq switch, and today's counts;
// a tap opens Activity. It reads Activity's own counts, so they redraw only the card. A change of state shows as one: the
// switch slides, the word and the figures' colours follow it.
@Composable
fun Status(on:Boolean, alert:Boolean) {
    val nav = LocalNav.current
    val c = LocalContext.current
    val start = turnOn()
    val use = string(R.string.use)
    val t = Activity.read(c)
    val lookups = t.lookups.sum()
    val held = held()
    val mood = when { held -> Mood.Off; alert -> Mood.Alert; on -> Mood.On; else -> Mood.Off }
    val fade = tween<Color>(Tuning.turn)
    val ink by animateColorAsState(if(mood==Mood.Off) Brand.dim else Brand.name,fade)
    val count by animateColorAsState(when(mood) { Mood.On -> accent(); Mood.Off -> Brand.dim; Mood.Alert -> Brand.alert },fade)

    val shape = RoundedCornerShape(28.dp)
    // A labelled click so TalkBack says where the card leads, now that the switch took the Activity label's place.
    Surface(Modifier.fillMaxWidth().clip(shape).clickable(onClickLabel=string(R.string.activity)) { nav.open(Page.Activity) },shape=shape,color=Brand.card,contentColor=Brand.name) {
        Column {
            Column(Modifier.padding(24.dp,20.dp,24.dp,20.dp),Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    // One word leaves before the next comes: two fading through each other read as neither.
                    AnimatedContent(mood,Modifier.weight(1f),{ fadeIn(tween(Tuning.turn/2,Tuning.turn/2)) togetherWith fadeOut(tween(Tuning.turn/2)) }) {
                        Text(string(when(it) { Mood.On -> R.string.protecting; Mood.Off -> R.string.off; Mood.Alert -> R.string.attention }),
                            style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
                    }
                    Switch(on && !held,{
                        when {
                            !it -> turn(c,false)
                            Setup.consented(c) -> start()
                            else -> nav.open(Page.Agree)
                        }
                    },Modifier.semantics { contentDescription=use },colors=SwitchDefaults.colors(
                        checkedThumbColor=Brand.card,checkedTrackColor=accent(),
                        uncheckedThumbColor=Brand.dim,uncheckedTrackColor=Brand.card,uncheckedBorderColor=Brand.dim))
                }
                Row {
                    Figure("%,d".format(t.blocks.sum()),string(R.string.blocked_today),count)
                    Figure("%,d".format(lookups),pluralStringResource(R.plurals.lookups,lookups),ink)
                    Figure("${t.percent} %",string(R.string.share),ink)
                }
            }
        }
    }
}

// Arriving from onboarding with Loq just turned on, the card shows Off until the page has landed, then turns on as a tap
// on its switch would, with one haptic as the thumb gets there. Once: Nav forgets the arrival as it starts, so a rotation
// or coming back to the page shows the card as it is. Android's animator scale shortens the waits, to nothing at 0.
@Composable
private fun held():Boolean {
    val nav = LocalNav.current
    val view = LocalView.current
    var held by remember { mutableStateOf(nav.arriving && ValueAnimator.areAnimatorsEnabled()) }
    LaunchedEffect(Unit) {
        if(!nav.arriving) return@LaunchedEffect

        nav.arriving = false
        // Frames stop while the app is away, so the change waits until the page shows.
        withFrameNanos {}
        val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
        delay((Tuning.settle*scale).toLong())
        held = false
        delay((Tuning.thumb*scale).toLong())
        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    }
    return held
}

// A count in the wordmark's face over what it counts.
@Composable
private fun RowScope.Figure(value:String, label:String, colour:Color) = Column(Modifier.weight(1f)) {
    Text(value,color=colour,fontFamily=serif,fontSize=36.sp,lineHeight=40.sp,maxLines=1,softWrap=false)
    Text(label,color=Brand.note,style=MaterialTheme.typography.labelMedium)
}
