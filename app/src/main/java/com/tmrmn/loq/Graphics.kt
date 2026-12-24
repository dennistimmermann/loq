package com.tmrmn.loq

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import java.time.LocalTime
import kotlin.math.cos
import kotlin.math.sin

// Loq's pictures, drawn on a Canvas in the brand's colours on its black ground (Colours.kt): looked-up names are a list,
// and the marker strikes out the blocked ones. They show what is, so nothing moves unless something happened.

// What a picture shows: Loq at work, off, or kept from working (strict Private DNS, lockdown).
enum class Mood { On, Off, Alert }

// A text style sized in a picture's units, which the picture's scale turns into pixels.
@Composable
private fun TextStyle.units(size:Float) = with(LocalDensity.current) { copy(fontSize=size.toSp(),lineHeight=TextUnit.Unspecified) }

// How far the marker's ends lean, as in the mark.
private const val lean = 3f/13

// One stroke of the marker: a bar with leaning ends around y, its foot from left to right.
fun DrawScope.marker(colour:Color, left:Float, right:Float, y:Float, height:Float, alpha:Float=1f) {
    val top = height*lean
    drawPath(Path().apply { moveTo(left,y+height/2); lineTo(left+top,y-height/2); lineTo(right+top,y-height/2); lineTo(right,y+height/2); close() },colour,alpha)
}

// Units from the top to the first row, between rows, and from the bottom to where a row has faded in.
private const val first = 30f
private const val pitch = 26f
private const val fade = 44f

// The Redacted rows, 360 units wide: lookups as a list of names, the newest on top at the pointer, the blocked ones
// struck out by the marker; blank says so when there are none. Only an arrival moves it: the list makes room for the new
// rows and the marker crosses the blocked ones among them, once. Off, the rows are dim; in Alert they are red and the
// pointer is a warning.
@Composable
fun Redaction(rows:List<Lookup>, mood:Mood, blank:String, modifier:Modifier=Modifier) {
    val text = rememberTextMeasurer()
    val style = TextStyle(fontFamily=serif).units(17f)
    val accent = accent()
    val newest = rows.firstOrNull()?.serial ?: 0
    // The newest row before the last arrival and now: the rows after the former are the ones arriving.
    val seen = remember { longArrayOf(newest,newest) }
    if(seen[1]!=newest) { seen[0] = seen[1]; seen[1] = newest }
    // Read while drawing, so a frame only redraws; it ends at once while Android's animations are off.
    val arrival = remember(newest) { Animatable(if(seen[0]==newest) 1f else 0f) }
    LaunchedEffect(arrival) { arrival.animateTo(1f,tween(Tuning.arrive,easing=LinearEasing)) }

    Canvas(modifier) {
        val unit = size.width/360
        val height = size.height/unit
        val ink = when(mood) { Mood.On -> Brand.name; Mood.Off -> Brand.off; Mood.Alert -> Brand.alert }
        val pen = if(mood==Mood.On) accent else ink
        // The first half of an arrival moves the list down, the second strikes out.
        val arrived = rows.count { it.serial>seen[0] }
        val down = arrived*(1-FastOutSlowInEasing.transform((arrival.value*2).coerceAtMost(1f)))
        val stroke = (arrival.value*2-1).coerceAtLeast(0f)

        clipRect { scale(unit,Offset.Zero) {
            drawRoundRect(Brand.name,Offset(56f,first-14),Size(262f,28f),CornerRadius(8f),alpha=.08f)
            fun name(name:String) = text.measure(name,style,TextOverflow.Ellipsis,maxLines=1,constraints=Constraints(maxWidth=236))
            if(rows.isEmpty()) name(blank).let { drawText(it,Brand.dim,Offset(72f,first-it.size.height/2f)) }

            rows.forEachIndexed { i,row ->
                val y = first+(i-down)*pitch
                val name = name(row.name)
                val alpha = ((height-y)/fade).coerceIn(0f,1f)
                val struck = if(!row.blocked) 0f else if(i<arrived) stroke else 1f
                // Blocked names are the interesting ones: highlighted by the marker and readable on it; allowed ones step back.
                if(struck>0f) marker(pen,64f,64+(name.size.width+12)*struck,y,19f,alpha)
                drawText(name,if(row.blocked) lerp(ink,Brand.ground,struck) else ink,Offset(72f,y-name.size.height/2f),if(row.blocked) alpha else alpha*.55f)
            }

            if(mood!=Mood.Alert) drawPath(Path().apply { moveTo(36f,first-9); lineTo(47f,first); lineTo(36f,first+9); close() },pen)
            else {
                drawCircle(Brand.alert,13f,Offset(38f,first))
                drawRoundRect(Brand.ground,Offset(36.25f,first-7.5f),Size(3.5f,9f),CornerRadius(1.75f))
                drawCircle(Brand.ground,2f,Offset(38f,first+5.5f))
            }
        } }
    }
}

// A page's header picture: a 300 dp square with the rounded ground, drawn in 300 units.
@Composable
private fun Art(modifier:Modifier=Modifier, draw:DrawScope.()->Unit) =
    Canvas(modifier.size(300.dp)) {
        scale(size.width/300,Offset.Zero) {
            drawRoundRect(Brand.ground,Offset(0f,20f),Size(300f,260f),CornerRadius(40f))
            draw()
        }
    }

// "Always-on VPN": a phone that has restarted, with the restart arrow round Loq's mark and Android's VPN key in its
// status bar. Lit and in the accent while always-on is on, dark and grey while it is off.
@Composable
fun Restart(on:Boolean, modifier:Modifier=Modifier) {
    val ink = if(on) accent() else Brand.off

    Box(modifier,Alignment.Center) {
        Art {
            drawRoundRect(Brand.off,Offset(100f,38f),Size(100f,224f),CornerRadius(22f),style=Stroke(1.5f))
            if(on) drawRoundRect(Brand.name,Offset(106f,44f),Size(88f,212f),CornerRadius(16f),alpha=.1f)

            // The arrow round the middle, clockwise from the top, with its head on its end.
            drawArc(ink,-90f,300f,false,Offset(112f,112f),Size(76f,76f),style=Stroke(5f,cap=StrokeCap.Round))
            val a = Math.toRadians(210.0)
            val tip = Offset(150+38*cos(a).toFloat(),150+38*sin(a).toFloat())
            val ahead = Offset(-sin(a).toFloat(),cos(a).toFloat())
            val out = Offset(cos(a).toFloat(),sin(a).toFloat())
            drawPath(Path().apply {
                moveTo(tip.x-ahead.x*8+out.x*8,tip.y-ahead.y*8+out.y*8); lineTo(tip.x+ahead.x*2,tip.y+ahead.y*2); lineTo(tip.x-ahead.x*8-out.x*8,tip.y-ahead.y*8-out.y*8)
            },ink,style=Stroke(5f,cap=StrokeCap.Round,join=StrokeJoin.Round))
            if(!on) return@Art

            drawCircle(Brand.name,3.5f,Offset(172f,56f),style=Stroke(2f))
            drawLine(Brand.name,Offset(175.5f,56f),Offset(185f,56f),2f,StrokeCap.Round)
            drawLine(Brand.name,Offset(182f,56f),Offset(182f,59.5f),2f,StrokeCap.Round)
        }
        Icon(painterResource(R.drawable.mark),null,Modifier.size(86.dp),ink)
    }
}

// "Activity": today's blocked count over 24 bars, one per local hour, each as tall as its lookups against the busiest
// hour, its blocked part in the accent; the current hour sits on a lighter column. Greyed while Loq is off.
@Composable
fun Hours(t:Tally, on:Boolean, modifier:Modifier=Modifier) {
    val text = rememberTextMeasurer()
    val type = MaterialTheme.typography
    val big = TextStyle(fontFamily=serif).units(72f)
    val small = type.bodyLarge.units(15f)
    val tiny = type.labelSmall.units(11f)
    val label = stringResource(R.string.blocked_today)
    val blocked = if(on) accent() else Brand.off
    val now = LocalTime.now().hour
    val max = t.lookups.max().coerceAtLeast(1)

    Art(modifier) {
        val rest = if(on) Brand.name else Brand.faint
        drawText(text,"%,d".format(t.blocks.sum()),Offset(28f,30f),big.copy(color=if(on) blocked else Brand.dim))
        drawText(text,label,Offset(30f,108f),small.copy(color=Brand.note))

        // 24 slots across 28..272, bars from the baseline up to 96 units, every sixth hour labelled below.
        val slot = 244f/24
        val bar = slot*.66f
        val base = 240f
        drawRoundRect(Brand.name,Offset(28+slot*now,base-102),Size(slot,108f),CornerRadius(slot/2),alpha=.12f)
        for(h in 0 until 24) {
            val x = 28+slot*h+(slot-bar)/2
            val all = 96f*t.lookups[h]/max
            val part = 96f*t.blocks[h]/max
            if(h%6==0) {
                val hour = text.measure("$h",tiny)
                drawText(hour,Brand.dim,Offset(28+slot*h+(slot-hour.size.width)/2,base+10))
            }
            // An empty hour shows as a dot, so all 24 slots read.
            drawRoundRect(rest,Offset(x,base-maxOf(all,bar)),Size(bar,maxOf(all,bar)),CornerRadius(bar/2),alpha=if(on) .82f else 1f)
            if(part>0f) drawRoundRect(blocked,Offset(x,base-maxOf(part,bar)),Size(bar,maxOf(part,bar)),CornerRadius(bar/2))
        }
    }
}
