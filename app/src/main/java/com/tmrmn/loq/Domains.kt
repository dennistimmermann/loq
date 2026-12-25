package com.tmrmn.loq

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File

// Domain lists: parsing, compiling to sorted 64-bit FNV-1a hashes (8 bytes a domain), and matching with parents.
object Domains {
    // Hosts files (only 0.0.0.0 and :: lines, which drops StevenBlack's localhost header), plain domain lists and Adblock
    // lists' plain ||domain^ rules; exceptions, rules with options or paths and cosmetic rules are skipped, as they
    // aren't whole domains.
    fun parse(lines:Sequence<String>) = lines.mapNotNull { line ->
        val hash = line.indexOf('#')
        val text = line.substringBefore('#').trim()
        val words = text.split(space)
        when {
            // Only the first '#' counts, so a comment may mention a rule: right after a name, ## (or #@#, #?#, #$#, #%#)
            // starts a cosmetic rule (a.com##.ad) that would otherwise read as a.com.
            hash>0 && !line[hash-1].isWhitespace() && cosmetic.find(line,hash)?.range?.first==hash -> null
            text.startsWith("||") && text.endsWith("^") -> clean(text.substring(2,text.length-1))
            words.size==1 -> clean(words[0])
            words.size==2 && (words[0]=="0.0.0.0" || words[0]=="::") -> clean(words[1])
            else -> null
        }
    }

    // A lowercase hostname with at least two labels, or null; also for the user's own domains.
    fun clean(name:String):String? {
        val d = name.trim().lowercase().removePrefix("*.").removeSuffix(".")
        val labels = d.split('.')
        val valid = d.length<=253 && labels.size>=2 && labels.all { label.matches(it) } && !labels.last().all(Char::isDigit)
        return d.takeIf { valid }
    }

    fun compile(names:Sequence<String>):LongArray {
        val all = names.map(::hash).toList().toLongArray().apply { sort() }
        var n = 0
        for(h in all) if(n==0 || all[n-1]!=h) all[n++] = h
        return all.copyOf(n)
    }

    fun write(f:File, hashes:LongArray) {
        val tmp = File(f.path+".tmp")
        DataOutputStream(tmp.outputStream().buffered()).use { out -> hashes.forEach(out::writeLong) }
        if(!tmp.renameTo(f)) error("Can't replace $f")
    }

    fun read(f:File) = DataInputStream(f.inputStream().buffered()).use { inp -> LongArray((f.length()/8).toInt()) { inp.readLong() } }

    // FNV-1a of name from index start, so parents hash without new strings.
    fun hash(name:String, start:Int=0):Long {
        var h = -0x340d631b7bdddcdbL // 0xcbf29ce484222325
        for(i in start until name.length) h = (h xor name[i].code.toLong())*0x100000001b3L
        return h
    }

    private val space = Regex("\\s+")
    private val cosmetic = Regex("#[@?$%]*#")
    private val label = Regex("[a-z0-9_]([a-z0-9_-]{0,61}[a-z0-9_])?")
}

// What Loq blocks: the chosen lists and the user's blocked domains, each with subdomains; allowed domains win.
class Rules(private val lists:List<LongArray>, private val allowed:Set<String>) {
    fun blocks(name:String):Boolean {
        val parents = generateSequence(0) { i -> name.indexOf('.',i).takeIf { it>=0 }?.plus(1) }
        if(parents.any { name.substring(it) in allowed }) return false

        return parents.any { i -> val h = Domains.hash(name,i); lists.any { it.binarySearch(h)>=0 } }
    }
}
