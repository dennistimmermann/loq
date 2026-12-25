package com.tmrmn.loq

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalTime
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

// Loq's pictures, drawn on a Canvas in the brand's colours on its black ground (Colours.kt). They show what is, so nothing
// moves unless something happened.

// What a picture shows: Loq at work, off, or kept from working (strict Private DNS, lockdown).
enum class Mood { On, Off, Alert }

// A text style sized in a picture's units, which the picture's scale turns into pixels.
@Composable
private fun TextStyle.units(size:Float) = with(LocalDensity.current) { copy(fontSize=size.toSp(),lineHeight=TextUnit.Unspecified) }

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

// Looked-up names on the black ground, one per row, as the website's hero sets them.
@Composable
fun Names(modifier:Modifier=Modifier, content:@Composable ColumnScope.()->Unit) =
    Column(modifier.fillMaxWidth().background(Brand.ground,RoundedCornerShape(28.dp)).padding(16.dp,20.dp),Arrangement.spacedBy(6.dp),content=content)

// A name in the wordmark's face; a blocked one gets the marker behind it, the website's stroke slanted 13°, with the name
// black on it. progress sweeps the marker in from the left (0 to 1), and only where it has reached is the name black: a
// copy clipped to it, without semantics of its own. Long names lose their middle.
@Composable
fun Marked(name:String, blocked:Boolean, size:TextUnit=24.sp, progress:()->Float={ 1f }) {
    val label = if(blocked) string(R.string.marked,name) else name
    val silver = accent()
    val style = TextStyle(fontFamily=serif,fontSize=size,lineHeight=size*1.25f)
    val pad = with(LocalDensity.current) { (size*.4f).toDp() }
    @Composable
    fun Name(colour:Color, modifier:Modifier=Modifier) =
        Text(name,modifier.padding(horizontal=pad),colour,style=style,maxLines=1,overflow=TextOverflow.MiddleEllipsis)

    Box(Modifier.clearAndSetSemantics { contentDescription=label }.drawBehind { if(blocked) drawPath(stroke(progress()),silver) }) {
        Name(if(blocked) Brand.name else Brand.dim)
        if(blocked) Name(Color.Black,Modifier.drawWithContent { clipPath(stroke(progress())) { this@drawWithContent.drawContent() } })
    }
}

private val slant = tan(Math.toRadians(13.0)).toFloat()

// The marker over a share of the box's width, a little lower than the line, like the website's.
private fun DrawScope.stroke(progress:Float) = Path().apply {
    val top = size.height*.14f
    val bottom = size.height*.9f
    val lean = (bottom-top)*slant/2
    val right = size.width*progress
    moveTo(lean,top); lineTo(right+lean,top); lineTo(right-lean,bottom); lineTo(-lean,bottom); close()
}
