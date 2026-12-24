package com.tmrmn.loq

import android.animation.ValueAnimator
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
import androidx.compose.ui.unit.dp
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
