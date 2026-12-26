package com.tmrmn.loq

import android.content.Context
import android.content.SharedPreferences
import java.net.URI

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
    // Domains in one list; above it the download fails, as compiling 2M takes about 70 MB and the largest public lists have
    // under 1M (HaGeZi's full TIF 871k).
    const val entries = 2_000_000
    const val label = 40 // chars of an added list's address before it is shortened in the middle
    // shortcut: answers above it are truncated and the lookup fails (no TCP); 8 KiB is Android's resolver buffer.
    const val mtu = 8192
    const val recent = 100 // blocked names kept in memory for the Activity page
    const val top = 1000 // distinct blocked names counted in memory
    const val ranked = 10 // most blocked names shown
    const val redraw = 500L // ms, at most this often Activity saves its counts and pages redraw
    const val settle = 400 // ms the main page gets to land after onboarding before its card turns on
    const val turn = 200 // ms, the card's word and figures changing with its switch
    const val thumb = 120 // ms the switch's thumb takes to the other side, where the haptic comes
}

// Local: a backup restored on another phone has no VPN consent there.
fun Context.on() = local.getBoolean("on",false)
// Android's VPN consent was given once, so Loq is listed in Android's VPN settings.
fun Context.granted() = local.getBoolean("granted",false)
fun Context.chosen():Set<Source> = prefs.getStringSet("lists",null)?.let { ids -> Source.entries.filterTo(mutableSetOf()) { it.id in ids } }
    ?: Source.entries.filterTo(mutableSetOf()) { it.default }
fun Context.allowed():Set<String> = prefs.getStringSet("allowed",null) ?: emptySet()
fun Context.blocked():Set<String> = prefs.getStringSet("blocked",null) ?: emptySet()
// The addresses of the lists the user added; one is on while it is there.
fun Context.custom():Set<String> = prefs.getStringSet("custom",null) ?: emptySet()
// What Loq downloads and uses: the chosen lists and the added ones.
fun Context.feeds() = chosen().map { Feed(it.id,it.url) }+custom().map { Feed(feed(it),it) }
// Package names whose lookups bypass the tunnel (Filter).
fun Context.excluded():Set<String> = prefs.getStringSet("excluded",null) ?: emptySet()

// Per downloaded list: its domain count, when it was last fetched (ms), its ETag and whether the last download failed.
fun Context.count(id:String) = local.getInt(id+"Count",0)
fun Context.updated(id:String) = local.getLong(id+"Updated",0)
fun Context.etag(id:String) = local.getString(id+"Etag",null)
fun Context.failed(id:String) = local.getBoolean(id+"Failed",false)
// The oldest download among the lists in use, 0 while one was never downloaded.
fun Context.oldest() = feeds().minOfOrNull { updated(it.id) } ?: 0L

class Feed(val id:String, val url:String)

// An added list's address as stored: trimmed, https with a host, without its fragment (the query stays); otherwise null.
fun address(text:String):String? {
    val s = text.trim().substringBefore('#')
    val u = try { URI(s) } catch(e:Exception) { return null }
    return s.takeIf { u.scheme.equals("https",true) && !u.host.isNullOrEmpty() }?.let { "https"+it.substring(5) }
}

// An added list's id, from its address; "u" keeps it apart from the Source ids.
fun feed(url:String) = "u"+Domains.hash(url).toULong().toString(16)

// An added list's title: host, path and query, shortened in the middle when long.
fun label(url:String):String {
    val u = URI(url)
    val s = u.host+u.rawPath+(u.rawQuery?.let { "?$it" } ?: "")
    val half = (Tuning.label-1)/2
    return if(s.length<=Tuning.label) s else s.take(half)+"…"+s.takeLast(Tuning.label-1-half)
}

// The disclosure version the user agreed to (Setup), 0 for none.
fun Context.consent() = local.getInt("consent",0)
