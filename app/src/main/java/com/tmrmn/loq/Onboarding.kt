@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.tmrmn.loq

import android.content.Context
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Onboarding, shown as Page.Welcome until it is finished: Welcome, How it works, the consent and Android's VPN dialog, then
// the arrival, where the first names Loq blocks get the marker. Skip, Not now and Done end it for good.
@Composable
fun Onboarding() {
    val c = context()
    val nav = LocalNav.current
    // 0 Welcome, 1 How it works, 2 the consent, 3 the arrival.
    var at by rememberSaveable { mutableIntStateOf(0) }
    // Android said yes; the arrival waits for the tunnel.
    var allowed by rememberSaveable { mutableStateOf(false) }
    val running = Setup.running()
    val leave = { nav.finish(c) }
    BackHandler(at in 1..2) { at-- }
    BackHandler(at==3,leave)
    LaunchedEffect(allowed,running) {
        if(at==2 && allowed && running) at=3
        // Stopped meanwhile, say another VPN took over: asked again.
        if(at==3 && !running) { allowed=false; at=2 }
    }

    when(at) {
        0 -> Flow(listOf(true,false,false),string(R.string.get_started),{ at=1 },string(R.string.skip),leave,art={
            Lockup(48.dp,52.sp,Modifier.align(Alignment.CenterHorizontally).padding(top=28.dp,bottom=12.dp))
        }) { Header(null,string(R.string.welcome_title),string(R.string.welcome_text)) }
        1 -> Flow(listOf(true,true,false),string(R.string.next),{ at=2 },string(R.string.skip),leave,art={
            Header(null,string(R.string.how_title),string(R.string.how_text))
        }) { Names { example.forEach { (name,blocked) -> Marked(name,blocked,22.sp) } } }
        2 -> AgreePage(listOf(true,true,true)) { allowed=true }
        else -> Arrival(leave)
    }
}

// The website's names, those on HaGeZi Light marked.
private val example = listOf("www.tagesschau.de" to false,"googleads.g.doubleclick.net" to true,"script.hotjar.com" to true,
    "api.open-meteo.com" to false,"app-measurement.com" to true,"chat.signal.org" to false,"en.wikipedia.org" to false,"t.appsflyer.com" to true)

// Ends onboarding for good.
fun Nav.finish(c:Context) { Setup.finish(c); reset(Page.Settings) }

// The arrival's names and how many have had their sweep, for the process: a rotation shows the same ones, marked, and
// plays nothing twice. Never saved, as the consent promises names aren't stored.
private object Arrived { var since = 0L; var names = emptyList<String>(); var swept = 0 }

// "Loq is on": the first names blocked since the page opened each get the marker, swept in once; nothing blocked, nothing
// moves. Above them what keeps Loq from working (Warnings) or what it waits for.
@Composable
private fun Arrival(done:()->Unit) {
    val c = context()
    val feeds = c.feeds()
    if(Arrived.since==0L) Arrived.since = System.currentTimeMillis()
    val names = Activity.read(c).since(Arrived.since,Arrived.names,Tuning.first).also { Arrived.names=it }
    val status = when {
        // No lists chosen (a restored backup): nothing to wait for.
        feeds.isEmpty() || feeds.any { c.updated(it.id)>0 } -> R.string.ready_open
        feeds.any { c.failed(it.id) } -> R.string.ready_failed
        else -> R.string.ready_wait
    }
    val from = Arrived.swept
    val view = LocalView.current
    val strict = Setup.strict(c)
    val lockdown = Setup.lockdown()

    Flow(null,string(R.string.done),done,art={ Header(null,string(R.string.ready),string(status)) }) {
        if(strict || lockdown) Warnings(strict,lockdown)
        Names(Modifier.heightIn(min=280.dp).semantics { liveRegion=LiveRegionMode.Polite }) {
            names.forEachIndexed { i,name -> key(name) {
                Sweep(name,i<from,(i-from).coerceAtLeast(0)*Tuning.stagger) {
                    Arrived.swept = maxOf(Arrived.swept,i+1)
                    if(i==0) view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                }
            } }
        }
    }
}

// One arriving name: after wait the marker sweeps in behind it; start runs as it does. A name swept before shows marked.
@Composable
private fun Sweep(name:String, swept:Boolean, wait:Int, start:()->Unit) {
    val progress = remember { Animatable(if(swept) 1f else 0f) }
    LaunchedEffect(Unit) {
        if(swept) return@LaunchedEffect

        // Names blocked while another app is in front arrive with the next frame, when the page shows again. The wait is
        // in frames too, so they still follow one another, and Android's animator scale applies to all of it.
        withFrameNanos {}
        start()
        progress.animateTo(1f,tween(Tuning.mark,wait,EaseOut))
    }
    Marked(name,true,26.sp) { progress.value }
}

// Full-screen step layout, from Pressto: progress segments, scrolling content, buttons at the bottom. art (a lockup or the
// title) leads the content; in landscape it takes the left half and the content with the buttons the right.
@Composable
fun Flow(progress:List<Boolean>?, primary:String, onPrimary:()->Unit, secondary:String?=null, onSecondary:()->Unit={},
         art:@Composable ColumnScope.()->Unit, content:@Composable ColumnScope.()->Unit) {
    val colors = MaterialTheme.colorScheme
    val main:@Composable (Modifier)->Unit = { m -> Button(onPrimary,m.heightIn(min=56.dp)) { Text(primary,textAlign=TextAlign.Center) } }
    // Side by side in landscape, as in Pixel's setup: the dismissive action left, the main one right.
    val row:@Composable ColumnScope.()->Unit = {
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
            if(secondary!=null) TextButton(onSecondary,Modifier.weight(1f).heightIn(min=56.dp)) { Text(secondary,textAlign=TextAlign.Center) } else Spacer(Modifier.weight(1f))
            main(Modifier.weight(1f))
        }
    }
    // A Surface, so texts without a colour of their own (the titles) get the theme's instead of black.
    Surface(Modifier.fillMaxSize(),color=colors.surfaceContainer,contentColor=colors.onSurface) { BoxWithConstraints(Modifier.safeDrawingPadding().padding(20.dp,24.dp,20.dp,20.dp)) {
        val wide = maxWidth>maxHeight
        Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
            if(progress!=null) Row(Modifier.padding(top=8.dp),Arrangement.spacedBy(6.dp)) {
                progress.forEach { Box(Modifier.weight(1f).height(4.dp).background(if(it) colors.primary else colors.surfaceContainerHighest,CircleShape)) }
            }
            if(wide) Row(Modifier.weight(1f).padding(top=24.dp),Arrangement.spacedBy(32.dp)) {
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),Arrangement.spacedBy(12.dp),content=art)
                Column(Modifier.weight(1f).fillMaxHeight(),Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),Arrangement.spacedBy(12.dp),content=content)
                    row()
                }
            }
            else {
                // Full width, so centred content is centred on screen.
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),Arrangement.spacedBy(12.dp)) { art(); content() }
                main(Modifier.fillMaxWidth())
                if(secondary!=null) TextButton(onSecondary,Modifier.fillMaxWidth().heightIn(min=48.dp)) { Text(secondary,textAlign=TextAlign.Center) }
            }
        }
    } }
}

@Composable
fun Header(icon:Int?, title:String, text:String?=null) = Column(Modifier.padding(4.dp,4.dp,4.dp,0.dp),Arrangement.spacedBy(14.dp)) {
    val colors = MaterialTheme.colorScheme
    if(icon!=null) Box(Modifier.size(64.dp).background(colors.secondaryContainer,RoundedCornerShape(20.dp)),Alignment.Center) {
        Icon(painterResource(icon),null,Modifier.size(32.dp),colors.onSecondaryContainer)
    }
    Text(title,Modifier.semantics { heading() },style=MaterialTheme.typography.displaySmall)
    if(text!=null) Text(text,color=colors.onSurfaceVariant,style=MaterialTheme.typography.bodyLarge)
}
