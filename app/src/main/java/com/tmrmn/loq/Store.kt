package com.tmrmn.loq

import android.content.Context
import android.content.SharedPreferences

// The settings, all that Android's backup takes (res/xml/data_extraction_rules.xml); local holds what belongs to this phone.
val Context.prefs:SharedPreferences get() {
    tick.intValue // so whatever a page reads here, it reads again on a change
    return getSharedPreferences("loq",0)
}
val Context.local get() = getSharedPreferences("local",0)

// The lists Loq can download; each entry also blocks its subdomains (Domains).
enum class Source(val id:String, val title:String, val url:String, val default:Boolean=false) {
    StevenBlack("stevenblack","StevenBlack unified","https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts"),
    Oisd("oisd","OISD big","https://big.oisd.nl/domainswild2"),
    Light("light","HaGeZi Light",hagezi("light"),true),
    Normal("normal","HaGeZi Normal",hagezi("multi")),
    Pro("pro","HaGeZi Pro",hagezi("pro")),
    // The full TIF is 871k domains and 15.6 MB, so only medium.
    Threats("tif","HaGeZi Threat Intelligence Feeds",hagezi("tif.medium")),
}

private fun hagezi(name:String) = "https://raw.githubusercontent.com/hagezi/dns-blocklists/main/wildcard/$name-onlydomains.txt"

object Tuning {
    const val ttl = 60 // s, of a blocked answer
    const val refresh = 24*60*60*1000L // ms between list downloads while Loq runs
    const val retry = 60*60*1000L // ms between checks for lists that are due or failed, e.g. after a first start offline
    const val timeout = 30_000 // ms, connect and read of a list download
    // shortcut: answers above it are truncated and the lookup fails (no TCP); 8 KiB is Android's resolver buffer.
    const val mtu = 8192
    const val recent = 100 // blocked names kept in memory for the Activity page
    const val top = 1000 // distinct blocked names counted in memory
    const val ranked = 10 // most blocked names shown
    const val redraw = 500L // ms, at most this often Activity saves its counts and pages redraw
    const val latest = 6 // lookups kept in memory as the status card's rows
    const val arrive = 450 // ms, new rows moving in and the marker crossing them; below redraw, so one arrival ends before the next
}

// Local: a backup restored on another phone has no VPN consent there.
fun Context.on() = local.getBoolean("on",false)
// Android's VPN consent was given once, so Loq is listed in Android's VPN settings.
fun Context.granted() = local.getBoolean("granted",false)
fun Context.chosen():Set<Source> = prefs.getStringSet("lists",null)?.let { ids -> Source.entries.filterTo(mutableSetOf()) { it.id in ids } }
    ?: Source.entries.filterTo(mutableSetOf()) { it.default }
fun Context.allowed():Set<String> = prefs.getStringSet("allowed",null) ?: emptySet()
fun Context.blocked():Set<String> = prefs.getStringSet("blocked",null) ?: emptySet()
// Package names whose lookups bypass the tunnel (Filter).
fun Context.excluded():Set<String> = prefs.getStringSet("excluded",null) ?: emptySet()

// Per downloaded list: its domain count, when it was last fetched (ms) and its ETag.
fun Context.count(s:Source) = local.getInt(s.id+"Count",0)
fun Context.updated(s:Source) = local.getLong(s.id+"Updated",0)
fun Context.etag(s:Source) = local.getString(s.id+"Etag",null)

// The disclosure version the user agreed to (Setup), 0 for none.
fun Context.consent() = local.getInt("consent",0)
