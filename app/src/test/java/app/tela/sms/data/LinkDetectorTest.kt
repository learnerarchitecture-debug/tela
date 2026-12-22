package app.tela.sms.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkDetectorTest {

    @Test
    fun findsHttpsLinkWithCorrectSpanAndDisplay() {
        val text = "Offer: https://example.com/offer today"
        val links = LinkDetector.findAll(text)
        assertEquals(1, links.size)
        val link = links.first()
        assertEquals("https://example.com/offer", link.url)
        assertEquals("example.com", link.domain)
        assertEquals("example.com/offer", link.display)
        assertEquals(text.indexOf("https://"), link.start)
        assertEquals(link.start + "https://example.com/offer".length, link.end)
        assertEquals("https://example.com/offer", text.substring(link.start, link.end))
    }

    @Test
    fun normalizesWwwAndBareDomainsToHttps() {
        val links = LinkDetector.findAll("Visit www.tela.app or example.in/sale")
        assertEquals(2, links.size)
        assertEquals("https://www.tela.app", links[0].url)
        assertEquals("tela.app", links[0].domain)
        assertEquals("tela.app", links[0].display)
        assertEquals("https://example.in/sale", links[1].url)
        assertEquals("example.in", links[1].domain)
        assertEquals("example.in/sale", links[1].display)
    }

    @Test
    fun trimsTrailingSentencePunctuationAndKeepsSpanInsideText() {
        val text = "See https://example.com/path. Thanks!"
        val link = LinkDetector.first(text)!!
        assertEquals("https://example.com/path", link.url)
        assertEquals("https://example.com/path", text.substring(link.start, link.end))
        assertEquals("example.com", link.domain)
    }

    @Test
    fun handlesMultipleLinksAndFindsFirst() {
        val text = "a example.com/x b https://two.org/y?q=1 c"
        val links = LinkDetector.findAll(text)
        assertEquals(2, links.size)
        assertEquals("example.com", links[0].domain)
        assertEquals("two.org", links[1].domain)
        assertEquals("https://two.org/y?q=1", links[1].url)
        assertEquals("example.com", LinkDetector.first(text)!!.domain)
    }

    @Test
    fun ignoresPlainTextEmailsAndDangerousSchemes() {
        assertTrue(LinkDetector.findAll("No links here, call 9876543210.").isEmpty())
        assertTrue(LinkDetector.findAll("Mail hello@example.com for details").isEmpty())
        assertTrue(LinkDetector.findAll("javascript:alert(1)").isEmpty())
        assertTrue(LinkDetector.findAll("ftp://example.com/file").isEmpty())
        assertNull(LinkDetector.first(""))
        assertNull(LinkDetector.first("Version 2.0 is out"))
    }

    @Test
    fun keepsHttpLinksAsHttp() {
        val link = LinkDetector.first("Legacy http://example.org/info")!!
        assertEquals("http://example.org/info", link.url)
        assertEquals("example.org", link.domain)
        assertEquals("example.org/info", link.display)
    }

    @Test
    fun domainExtractionIsCaseInsensitiveAndStripsPortAndWww() {
        assertEquals("example.com", LinkDetector.domainOf("https://www.Example.com:8443/path"))
        assertEquals("sub.example.co.in", LinkDetector.domainOf("HTTPS://Sub.Example.CO.IN/path"))
        assertEquals("tela.app", LinkDetector.domainOf("www.tela.app"))
        val link = LinkDetector.first("HTTPS://Example.COM/Foo")!!
        assertEquals("example.com", link.domain)
        assertEquals("https://Example.COM/Foo", link.url)
    }
}
