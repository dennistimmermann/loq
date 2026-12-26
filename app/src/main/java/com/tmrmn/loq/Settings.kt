package com.tmrmn.loq

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource

// The main page: the status card, notices for what goes around Loq, Filtering, Connection and About.
@Composable
fun Settings() {
    val c = context()
    val nav = LocalNav.current
    val colors = MaterialTheme.colorScheme
    // What runs, not what was asked for: after a force-stop or a restart without Always-on, "on" stays set with no tunnel.
    val on = Setup.running()
    val strict = Setup.strict(c)
    val lockdown = Setup.lockdown()
    val always = Setup.alwaysOn()
    // Android lists Loq in its VPN settings only after the first VPN consent.
    val listed = c.granted()
    val lists = c.feeds()
    val domains = lists.sumOf { c.count(it.id) }
    val oldest = c.oldest()
    val excluded = c.excluded().size

    Screen(string(R.string.app_name),lockup=true) {
        item { Status(on,strict || lockdown) }
        if(strict) item {
            Notice(string(R.string.strict_title),string(R.string.strict_text),colors.errorContainer,colors.onErrorContainer,string(R.string.open_network)) { Setup.network(c) }
        }
        if(lockdown) item {
            Notice(string(R.string.lockdown_title),string(R.string.lockdown_text),colors.errorContainer,colors.onErrorContainer,string(R.string.open_vpn)) { Setup.vpn(c) }
        }
        item {
            Section(string(R.string.filtering),
                { Link(it,R.drawable.ic_shield,string(R.string.lists),if(oldest==0L) pluralStringResource(R.plurals.lists_summary,lists.size,lists.size,domains) else pluralStringResource(R.plurals.lists_updated,lists.size,lists.size,domains,ago(oldest)),Page.Lists) },
                { Link(it,R.drawable.ic_web_asset,string(R.string.domains),string(R.string.domains_summary,c.allowed().size,c.blocked().size),Page.Domains) },
                { Link(it,R.drawable.ic_grid_view,string(R.string.excluded),if(excluded==0) string(R.string.none) else pluralStringResource(R.plurals.apps,excluded,excluded),Page.Excluded) },
            )
        }
        item { Section(string(R.string.connection),{ Item(it,R.drawable.ic_bolt,string(R.string.always_on),if(listed) onOff(always) else string(R.string.always_on_later),onClick={ nav.open(Page.AlwaysOn) },enabled=listed) }) }
        item { Section(null,{ Link(it,R.drawable.ic_info,string(R.string.about),stringResource(R.string.version_summary,c.version),Page.About) }) }
    }
}
