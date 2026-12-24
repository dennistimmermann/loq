package com.tmrmn.loq

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource

// The brand's colours (direction Redacted, design/brand/5-redacted). Only Loq's pictures and its mark take them; the rest
// of the interface keeps the system's dynamic colours. The accent is in res/values/colours.xml, as the launcher icon takes
// it too.
object Brand {
    val alert = Color(0xFFFF5C4D) // needs attention
    val ground = Color.Black // behind every picture
    val name = Color.White // looked-up names and text on the ground
    val note = Color(0xFFB9B9C2) // small text on the ground
    val dim = Color(0xFF8E8E96) // figures and labels that step back
    val off = Color(0xFF56565C) // names while Loq is off
    val faint = Color(0xFF3A3A3F) // what steps back while Loq is off
}

// The accent on the pictures' black ground.
@Composable
fun accent() = colorResource(R.color.accent)

// The mark's colour on the page.
@Composable
fun markColour() = colorResource(if(isSystemInDarkTheme()) R.color.accent else R.color.accent_light)
