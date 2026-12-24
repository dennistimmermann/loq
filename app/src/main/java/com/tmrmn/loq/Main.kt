package com.tmrmn.loq

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource

// Placeholder until the settings pages land.
class Main:ComponentActivity() {
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        setContent { MaterialTheme { Text(stringResource(R.string.app_name)) } }
    }
}
