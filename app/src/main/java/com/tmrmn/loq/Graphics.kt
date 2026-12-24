package com.tmrmn.loq

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import java.time.LocalTime
import kotlin.math.cos
import kotlin.math.sin

// The pages' header pictures, drawn on a Canvas in theme colour roles, in Kinn's and Skippy's style.

// A decorative 300 dp square: a rounded backdrop, drawn in 300 units.
@Composable
private fun Art(modifier:Modifier, draw:DrawScope.(ColorScheme,Boolean)->Unit) {
    val colors = MaterialTheme.colorScheme
    val dark = isSystemInDarkTheme()
    Canvas(modifier.size(300.dp)) {
        scale(size.width/300,Offset.Zero) {
            clipPath(Path().apply { addRoundRect(RoundRect(0f,20f,300f,280f,CornerRadius(40f))) }) {
                drawRect(colors.surfaceContainerHigh,Offset(0f,20f),Size(300f,260f))
                draw(colors,dark)
            }
        }
    }
}

// A picture's own clock in seconds: a picture is not a UI transition, so it ignores Android's animator scale. Read it while
// drawing, so a frame only redraws.
@Composable
private fun clock():FloatState {
    val t = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while(true) withFrameNanos { t.floatValue = (it-start)/1e9f }
    }
    return t
}

// The pictures' phone from the front, its screen lit by light (0 dark, 1 on).
private fun DrawScope.phone(colors:ColorScheme, dark:Boolean, light:Float) {
    val body = Path().apply { addRoundRect(RoundRect(100f,38f,200f,262f,CornerRadius(22f))) }
    drawPath(body,Color.Black)
    if(dark) drawPath(body,colors.outline,style=Stroke(1.5f))
    drawRoundRect(colors.primaryContainer,Offset(106f,44f),Size(88f,212f),CornerRadius(16f),alpha=light)
}

private const val cycle = 4f

// "Always-on VPN": the phone starts, a restart arrow goes round, then Loq's shield and the VPN key show. Still, while
// Android's animations are off, its last frame.
@Composable
fun Restart(modifier:Modifier=Modifier) {
    val time = if(ValueAnimator.areAnimatorsEnabled()) clock() else null

    Art(modifier) { colors,dark ->
        val s = time?.let { it.floatValue%cycle } ?: 2.5f
        fun ramp(from:Float, to:Float) = ((s-from)/(to-from)).coerceIn(0f,1f)
        val fade = 1-ramp(3.6f,3.9f)
        val light = ramp(.3f,.7f)*fade
        val turn = ramp(.8f,1.7f)
        val shield = ramp(1.7f,1.95f)*fade

        phone(colors,dark,light)
        val ink = colors.onPrimaryContainer

        // The arrow round the middle, clockwise from the top, with its head on the moving end.
        if(turn>0f) {
            val sweep = 300*turn
            drawArc(colors.primary.copy(fade),-90f,sweep,false,Offset(112f,112f),Size(76f,76f),style=Stroke(5f,cap=StrokeCap.Round))
            val a = Math.toRadians((-90+sweep).toDouble())
            val tip = Offset(150+38*cos(a).toFloat(),150+38*sin(a).toFloat())
            val ahead = Offset(-sin(a).toFloat(),cos(a).toFloat())
            val out = Offset(cos(a).toFloat(),sin(a).toFloat())
            drawPath(Path().apply {
                moveTo(tip.x-ahead.x*8+out.x*8,tip.y-ahead.y*8+out.y*8); lineTo(tip.x+ahead.x*2,tip.y+ahead.y*2); lineTo(tip.x-ahead.x*8-out.x*8,tip.y-ahead.y*8-out.y*8)
            },colors.primary,fade,Stroke(5f,cap=StrokeCap.Round,join=StrokeJoin.Round))
        }

        // Loq's shield with a tick, growing in.
        if(shield>0f) scale(.7f+.3f*shield,Offset(150f,150f)) {
            drawPath(Path().apply {
                moveTo(150f,128f); lineTo(168f,135f); lineTo(168f,149f); cubicTo(168f,161f,160f,168f,150f,173f); cubicTo(140f,168f,132f,161f,132f,149f); lineTo(132f,135f); close()
            },colors.primary,shield)
            drawPath(Path().apply { moveTo(142f,150f); lineTo(148f,156f); lineTo(159f,144f) },colors.onPrimary,shield,Stroke(3.5f,cap=StrokeCap.Round,join=StrokeJoin.Round))

            // Android's VPN key in the status bar.
            drawCircle(ink,3.5f,Offset(172f,56f),shield,Stroke(2f))
            drawLine(ink.copy(shield),Offset(175.5f,56f),Offset(185f,56f),2f,StrokeCap.Round)
            drawLine(ink.copy(shield),Offset(182f,56f),Offset(182f,59.5f),2f,StrokeCap.Round)
        }
    }
}

// "Activity": today's blocked count over 24 bars, one per local hour, each as tall as its lookups against the busiest
// hour, its blocked part in primary; the current hour sits on a lighter column. Greyed while Loq is off. The bars grow in
// once on first show (instantly while Android's animations are off) and then follow the counts.
@Composable
fun Hours(t:Tally, on:Boolean, modifier:Modifier=Modifier) {
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f,tween(700)) }
    val text = rememberTextMeasurer()
    val density = LocalDensity.current
    // Text sized in the picture's units, which the Art's scale turns into dp.
    val type = MaterialTheme.typography
    fun TextStyle.units(size:Float) = with(density) { copy(fontSize=size.toSp(),lineHeight=TextUnit.Unspecified) }
    val big = type.displayLarge.units(56f).copy(fontFamily=family("display-small-emphasized"),fontWeight=FontWeight.Medium)
    val small = type.bodyLarge.units(15f)
    val tiny = type.labelSmall.units(11f)
    val label = stringResource(R.string.blocked_today)
    val now = LocalTime.now().hour
    val max = t.lookups.max().coerceAtLeast(1)

    Art(modifier) { colors,_ ->
        val blocked = if(on) colors.primary else colors.onSurface.copy(.38f)
        val rest = if(on) colors.outlineVariant else colors.onSurface.copy(.12f)
        drawText(text,"%,d".format(t.blocks.sum()),Offset(28f,36f),big.copy(color=if(on) colors.primary else colors.onSurfaceVariant))
        drawText(text,label,Offset(30f,104f),small.copy(color=colors.onSurfaceVariant))

        // 24 slots across 28..272, bars from the baseline up to 96 units, every sixth hour labelled below.
        val slot = 244f/24
        val bar = slot*.66f
        val base = 240f
        drawRoundRect(colors.surfaceContainerHighest,Offset(28+slot*now,base-102),Size(slot,108f),CornerRadius(slot/2))
        for(h in 0 until 24) {
            val x = 28+slot*h+(slot-bar)/2
            val all = 96f*t.lookups[h]/max*grow.value
            val part = 96f*t.blocks[h]/max*grow.value
            if(h%6==0) {
                val hour = text.measure("$h",tiny)
                drawText(hour,colors.onSurfaceVariant,Offset(28+slot*h+(slot-hour.size.width)/2,base+10))
            }
            // An empty hour shows as a dot, so all 24 slots read.
            drawRoundRect(rest,Offset(x,base-maxOf(all,bar)),Size(bar,maxOf(all,bar)),CornerRadius(bar/2))
            if(part>0f) drawRoundRect(blocked,Offset(x,base-maxOf(part,bar)),Size(bar,maxOf(part,bar)),CornerRadius(bar/2))
        }
    }
}
