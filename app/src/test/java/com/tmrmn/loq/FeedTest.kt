package com.tmrmn.loq

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FeedTest {
    @Test fun address() {
        assertEquals("https://a.com/l.txt?x=1",address("  HTTPS://a.com/l.txt?x=1#top "))
        assertEquals("https://a.com",address("https://a.com"))
        listOf("","http://a.com/l.txt","a.com/l.txt","https:///l.txt","https://a b.com","ftp://a.com","https:a.com").forEach { assertNull(it,address(it)) }
    }

    @Test fun id() {
        assertEquals(feed("https://a.com/l?x=1"),feed(address("https://a.com/l?x=1#y")!!))
        assertNotEquals(feed("https://a.com/l?x=1"),feed("https://a.com/l?x=2"))
        assertEquals('u',feed("https://a.com").first())
    }

    @Test fun label() {
        assertEquals("a.com/l.txt?x=1",label("https://a.com/l.txt?x=1"))
        assertEquals("raw.githubuserconte…/pro-onlydomains.txt",label("https://raw.githubusercontent.com/hagezi/dns-blocklists/main/wildcard/pro-onlydomains.txt"))
    }
}
