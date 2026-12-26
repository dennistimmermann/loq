@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.tmrmn.loq

import android.app.ActivityManager
import android.text.format.DateUtils
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

// "Always-on VPN": Android can't open Loq's own VPN page for an app, so the steps there from its overview.
@Composable
fun AlwaysOnPage() {
    val c = context()

    Screen(string(R.string.always_on)) {
        item { Restart(Setup.alwaysOn(),Modifier.fillMaxWidth()) }
        item { Note(string(R.string.always_text)) }
        item { Section(null,{ Item(it,R.drawable.ic_bolt,string(R.string.always_on),onOff(Setup.alwaysOn())) }) }
        item { Steps() }
        item { Button({ Setup.vpn(c) },Modifier.fillMaxWidth().heightIn(min=56.dp)) { Text(string(R.string.open_vpn)) } }
    }
}

private val steps = listOf(R.string.always_step_open,R.string.always_step_gear,R.string.always_step_on,R.string.always_step_block)

// The way to Always-on VPN from the button under them; also onboarding's last page.
@Composable
fun Steps() = Section(string(R.string.always_how),*steps.mapIndexed { i,step -> @Composable { s:ListItemShapes -> Item(s,null,"${i+1}. "+string(step)) } }.toTypedArray())

// "just now" under a minute, where Android would say "0 minutes ago".
@Composable
fun ago(ms:Long) = if(System.currentTimeMillis()-ms<DateUtils.MINUTE_IN_MILLIS) stringResource(R.string.just_now) else DateUtils.getRelativeTimeSpanString(ms).toString()

// "Filter lists": a switch per list, the lists the user added, each with what was last downloaded.
@Composable
fun ListsPage() {
    val c = context()
    val chosen = c.chosen()
    val custom = c.custom().sorted()
    val feeds = c.feeds()
    // The whole set is written, so the default becomes explicit on the first change.
    fun set(s:Source, on:Boolean) = c.prefs.edit().putStringSet("lists",(if(on) chosen+s else chosen-s).map { it.id }.toSet()).apply()

    Screen(string(R.string.lists)) {
        item {
            Section(string(R.string.choose),*Source.entries.map { s -> @Composable { shapes:ListItemShapes ->
                SwitchRow(shapes,s.title,s in chosen,summary(s.id)) { set(s,it) }
            } }.toTypedArray())
        }
        item {
            Column(verticalArrangement=Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                Heading(string(R.string.custom))
                Field(::address,R.string.custom_example,R.string.custom_invalid) { c.prefs.edit().putStringSet("custom",c.custom()+it).apply() }
                custom.forEachIndexed { i,url ->
                    val title = label(url)
                    Item(segment(i,custom.size),null,title,summary(feed(url)),trailing={
                        IconButton({
                            c.prefs.edit().putStringSet("custom",c.custom()-url).apply()
                            Lists.forget(c,url)
                        }) { Icon(painterResource(R.drawable.ic_close),string(R.string.remove,title)) }
                    })
                }
            }
        }
        item {
            // The total and the oldest update, so a reload shows at once.
            val total = feeds.sumOf { c.count(it.id) }
            val oldest = feeds.minOfOrNull { c.updated(it.id) } ?: 0L
            val summary = when {
                Lists.busy -> string(R.string.updating)
                oldest==0L -> string(R.string.total_new,total)
                else -> string(R.string.total,total,ago(oldest))
            }
            val live = Filter.live
            Section(null,{ Item(it,R.drawable.ic_refresh,string(if(live==null) R.string.update_off else R.string.update),summary,{ live?.reload() },enabled=live!=null && !Lists.busy) })
        }
    }
}

// What a list's last download brought, or that it failed.
@Composable
private fun summary(id:String):String {
    val c = context()
    val updated = c.updated(id)
    return when {
        updated==0L -> string(if(c.failed(id)) R.string.list_failed else R.string.not_downloaded)
        c.failed(id) -> string(R.string.list_stale,c.count(id),ago(updated))
        else -> string(R.string.list_summary,c.count(id),ago(updated))
    }
}

// "Your domains": allowed ones win over every list, blocked ones are added to them.
@Composable
fun DomainsPage() {
    val c = context()

    Screen(string(R.string.domains)) {
        item { Note(string(R.string.domains_note)) }
        item { Kind(string(R.string.allowed),"allowed",c.allowed()) }
        item { Kind(string(R.string.blocked),"blocked",c.blocked()) }
    }
}

// One kind of the user's domains: a field to add one, then each with its remove button.
@Composable
private fun Kind(title:String, key:String, names:Set<String>) {
    val c = context()
    val sorted = names.sorted()
    fun save(set:Set<String>) = c.prefs.edit().putStringSet(key,set).apply()

    Column(verticalArrangement=Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        Heading(title)
        Field(Domains::clean,R.string.example,R.string.invalid) { save(names+it) }
        sorted.forEachIndexed { i,d ->
            Item(segment(i,sorted.size),null,d,trailing={
                IconButton({ save(names-d) }) { Icon(painterResource(R.drawable.ic_close),string(R.string.remove,d)) }
            })
        }
    }
}

// A field to add an entry: what clean returns is saved, null shows the error.
@Composable
private fun Field(clean:(String)->String?, example:Int, invalid:Int, save:(String)->Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var wrong by rememberSaveable { mutableStateOf(false) }
    fun add() {
        val v = clean(text)
        wrong = v==null
        if(v==null) return

        save(v)
        text = ""
    }

    TextField(text,{ text=it; wrong=false },Modifier.fillMaxWidth().padding(bottom=8.dp),placeholder={ Text(string(example)) },
        trailingIcon={ IconButton(::add,enabled=text.isNotBlank()) { Icon(painterResource(R.drawable.ic_add),string(R.string.add)) } },
        supportingText=if(wrong) { { Text(string(invalid)) } } else null,
        isError=wrong,singleLine=true,
        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Uri,imeAction=ImeAction.Done),keyboardActions=KeyboardActions(onDone={ add() }),
        shape=RoundedCornerShape(28.dp),
        colors=TextFieldDefaults.colors(focusedIndicatorColor=Color.Transparent,unfocusedIndicatorColor=Color.Transparent,errorIndicatorColor=Color.Transparent))
}

// Where each list comes from and its licence; the HaGeZi lists share one project.
private val Source.site get() = when(this) {
    Source.StevenBlack -> "https://github.com/StevenBlack/hosts"
    Source.Oisd -> "https://oisd.nl"
    else -> "https://github.com/hagezi/dns-blocklists"
}
private val Source.licence get() = if(this==Source.StevenBlack) R.string.mit else R.string.gpl

// Acknowledgements: each opens a dialog with the licence text. Their texts stay English (legal notices), so they are
// untranslatable resources.
private val apacheLicence = R.string.apache to R.raw.apache
private val notices = listOf(
    Triple(R.string.notice_symbols,R.string.notice_symbols_text,apacheLicence),
    Triple(R.string.notice_androidx,R.string.notice_androidx_text,apacheLicence),
    Triple(R.string.notice_kotlin,R.string.notice_kotlin_text,apacheLicence),
    Triple(R.string.notice_serif,R.string.notice_serif_text,R.string.ofl to R.raw.ofl),
)

@Composable
fun AboutPage() {
    val c = context()
    // Title and text of the licence dialog, when open.
    var open by remember { mutableStateOf<Pair<String,String>?>(null) }
    // Joins hard-wrapped lines so the text reflows; blank lines stay.
    fun raw(id:Int) = c.resources.openRawResource(id).bufferedReader().use { it.readText() }.replace(Regex("(?<!\\n)\\n(?!\\n)[ \\t]*")," ")

    Screen(string(R.string.about)) {
        item {
            Section(null,
                { Item(it,null,string(R.string.version),stringResource(R.string.version_build,c.version,c.build)) },
                { Item(it,null,string(R.string.made_by)) },
            )
        }
        // Debug build only, so not translated: onboarding from the start. Android closes the app, which ends the tunnel.
        if(c.packageName.endsWith(".debug")) item {
            Section(null,{ Item(it,null,"Reset","Deletes all settings and lists and starts onboarding again. Android closes the app.",{
                c.getSystemService(ActivityManager::class.java).clearApplicationUserData()
            }) })
        }
        item {
            Section(string(R.string.sources),*Source.entries.map { s -> @Composable { shapes:ListItemShapes ->
                Item(shapes,null,s.title,string(R.string.source_summary,string(s.licence),s.site.removePrefix("https://")),onClick={ c.browse(s.site) })
            } }.toTypedArray())
        }
        item { Note(string(R.string.around)) }
        item {
            Section(string(R.string.acknowledgements),*notices.map { (title,notice,licence) -> @Composable { s:ListItemShapes ->
                val name = string(title)
                val text = string(notice)
                val kind = string(licence.first)
                Item(s,null,name,kind,{ open = name to text+"\n\n"+kind+"\n"+raw(licence.second) })
            } }.toTypedArray())
        }
    }

    val (title,text) = open ?: return
    AlertDialog({ open=null },{ TextButton({ open=null }) { Text(string(R.string.close)) } },title={ Text(title) },
        text={ Text(text,Modifier.verticalScroll(rememberScrollState()),style=MaterialTheme.typography.bodySmall) })
}
