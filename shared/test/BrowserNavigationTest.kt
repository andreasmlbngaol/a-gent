package id.andreasmlbngaol.agent

import kotlin.test.Test
import kotlin.test.assertEquals

class BrowserNavigationTest {
    @Test
    fun formatsAndParsesBrowserHashes() {
        assertEquals("#/chat", formatBrowserHash(BrowserRoute()))
        assertEquals("#/settings", formatBrowserHash(BrowserRoute(isSettings = true)))
        assertEquals("#/settings/quota", formatBrowserHash(BrowserRoute(isSettings = true, scrollToQuota = true)))
        assertEquals("#/chat/abc-123", formatBrowserHash(BrowserRoute(sessionId = "abc-123")))

        assertEquals(BrowserRoute(), parseBrowserHash(""))
        assertEquals(BrowserRoute(), parseBrowserHash("#/"))
        assertEquals(BrowserRoute(), parseBrowserHash("#/chat"))
        assertEquals(BrowserRoute(isSettings = true), parseBrowserHash("#/settings"))
        assertEquals(BrowserRoute(isSettings = true, scrollToQuota = true), parseBrowserHash("#/settings/quota"))
        assertEquals(BrowserRoute(sessionId = "session 1/2"), parseBrowserHash(formatBrowserHash(BrowserRoute(sessionId = "session 1/2"))))
        assertEquals(BrowserRoute(), parseBrowserHash("#/unknown"))
    }

    @Test
    fun percentEncodesAndDecodesUtf8() {
        val sample = "hello world+notes (1) café.pdf"
        val encoded = percentEncodeUtf8(sample)
        assertEquals("hello%20world%2Bnotes%20%281%29%20caf%C3%A9.pdf", encoded)
        assertEquals(sample, percentDecodeUtf8(encoded))
    }
}
