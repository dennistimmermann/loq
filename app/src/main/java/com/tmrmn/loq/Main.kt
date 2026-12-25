package com.tmrmn.loq

import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext

class Main:ComponentActivity() {
    // A field, because SharedPreferences holds its listeners weakly. Activity's counts redraw through their own state.
    private val changed = SharedPreferences.OnSharedPreferenceChangeListener { _,key -> if(key !in setOf("day","lookupHours","blockHours")) tick.intValue++ }

    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        prefs.registerOnSharedPreferenceChangeListener(changed)
        local.registerOnSharedPreferenceChangeListener(changed)
        setContent { LoqTheme { App() } }
    }

    override fun onDestroy() {
        prefs.unregisterOnSharedPreferenceChangeListener(changed)
        local.unregisterOnSharedPreferenceChangeListener(changed)
        super.onDestroy()
    }

    // Private DNS, always-on or lockdown may have changed in Android's Settings.
    override fun onResume() {
        super.onResume()
        tick.intValue++
    }
}

@Composable
private fun App() {
    val c = LocalContext.current
    val stack = rememberSaveable { mutableStateOf(listOf(if(Setup.onboarded(c)) Page.Settings else Page.Welcome)) }
    val nav = remember { Nav(stack) }
    // Keeps each page's scroll position while it is covered by another page.
    val saved = rememberSaveableStateHolder()
    BackHandler(nav.canBack) { nav.back() }

    CompositionLocalProvider(LocalNav provides nav) {
        // Pixel Settings' slide: a deeper page comes in from the right, going back brings the previous one from the left.
        AnimatedContent(nav.page to nav.depth,Modifier.background(MaterialTheme.colorScheme.surfaceContainer),transitionSpec={
            val dir = if(targetState.second>=initialState.second) 1 else -1
            slideInHorizontally { it*dir } togetherWith slideOutHorizontally { -it*dir }
        },contentKey={ it.first }) { (page,depth) -> CompositionLocalProvider(LocalDeep provides (depth>1)) { saved.SaveableStateProvider(page) {
            when(page) {
                Page.Welcome -> Onboarding()
                Page.Settings -> Settings()
                Page.Lists -> ListsPage()
                Page.Domains -> DomainsPage()
                Page.Excluded -> ExcludedPage()
                Page.AlwaysOn -> AlwaysOnPage()
                Page.About -> AboutPage()
                Page.Agree -> AgreePage()
                Page.Activity -> ActivityPage()
            }
        } } }
    }
}
