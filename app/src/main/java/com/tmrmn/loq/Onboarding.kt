@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.tmrmn.loq

import android.content.Context
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Onboarding, shown as Page.Welcome until it is finished: Welcome, the consent with Android's VPN dialog, then Always-on
// VPN. Skip and the consent's Not now end it with Loq off; after the last page the main page's card turns on (Status.kt).
@Composable
fun Onboarding() {
    val c = context()
    val nav = LocalNav.current
    // 0 Welcome, 1 the consent, 2 Always-on VPN.
    var at by rememberSaveable { mutableIntStateOf(0) }
    // Android said yes; the next page waits for the tunnel.
    var allowed by rememberSaveable { mutableStateOf(false) }
    val running = Setup.running()
    val always = Setup.alwaysOn()
    // The card only turns on if the tunnel is still up.
    val done = { nav.finish(c,running) }
    BackHandler(at==1) { at=0 }
    BackHandler(at==2,done)
    LaunchedEffect(allowed,running,always) {
        if(at==1 && allowed && running) at=2
        // On already, or turned on in Android's settings: read again on coming back, as every resume ticks.
        if(at==2 && always) done()
    }

    when(at) {
        0 -> Flow(listOf(true,false,false),string(R.string.get_started),{ at=1 },string(R.string.skip),{ nav.finish(c) },art={
            Lockup(48.dp,52.sp,Modifier.align(Alignment.CenterHorizontally).padding(top=28.dp,bottom=12.dp))
        }) { Header(null,string(R.string.welcome_title),string(R.string.welcome_text)) }
        1 -> AgreePage(listOf(true,true,false)) { allowed=true }
        else -> Flow(listOf(true,true,true),string(R.string.open_vpn),{ Setup.vpn(c) },string(R.string.not_now),done,art={
            Header(null,string(R.string.restart_title),string(R.string.restart_text))
            Restart(always,Modifier.align(Alignment.CenterHorizontally))
        }) { Steps() }
    }
}

// Ends onboarding for good; arriving when Loq was just turned on.
fun Nav.finish(c:Context, arriving:Boolean=false) {
    Setup.finish(c)
    this.arriving = arriving
    reset(Page.Settings)
}

// Full-screen step layout, from Pressto: progress segments, scrolling content, buttons at the bottom. art (a lockup or the
// title) leads the content; in landscape it takes the left half and the content with the buttons the right.
@Composable
fun Flow(progress:List<Boolean>?, primary:String, onPrimary:()->Unit, secondary:String, onSecondary:()->Unit,
         art:@Composable ColumnScope.()->Unit, content:@Composable ColumnScope.()->Unit) {
    val colors = MaterialTheme.colorScheme
    val main:@Composable (Modifier)->Unit = { m -> Button(onPrimary,m.heightIn(min=56.dp)) { Text(primary,textAlign=TextAlign.Center) } }
    // Side by side in landscape, as in Pixel's setup: the dismissive action left, the main one right.
    val row:@Composable ColumnScope.()->Unit = {
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
            TextButton(onSecondary,Modifier.weight(1f).heightIn(min=56.dp)) { Text(secondary,textAlign=TextAlign.Center) }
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
                TextButton(onSecondary,Modifier.fillMaxWidth().heightIn(min=48.dp)) { Text(secondary,textAlign=TextAlign.Center) }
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
