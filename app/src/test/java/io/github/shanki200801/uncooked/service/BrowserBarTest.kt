package io.github.shanki200801.uncooked.service

import io.github.shanki200801.uncooked.core.FULL
import io.github.shanki200801.uncooked.core.FakeNode
import io.github.shanki200801.uncooked.core.screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BrowserBarTest {
    @Test
    fun readsTheBarByViewId() {
        val s = screen("com.android.chrome", FakeNode("url_bar", text = "reddit.com/r/all", focused = true))
        assertEquals(AddressBar("reddit.com/r/all", true, FULL), BrowserBar.read(s))
    }

    @Test
    fun readsTheTextInsideFirefoxsTaggedBox() {
        val box = FakeNode(tag = "ADDRESSBAR_URL_BOX", children = listOf(FakeNode(text = "youtube.com")))
        val s = screen("org.mozilla.firefox", FakeNode(children = listOf(box)))
        assertEquals(AddressBar("youtube.com", false, FULL), BrowserBar.read(s))
    }

    @Test
    fun aWebPageCannotPoseAsTheBar() {
        val fake = FakeNode(tag = "ADDRESSBAR_URL_BOX", text = "youtube.com")
        val page = FakeNode(cls = "android.webkit.WebView", children = listOf(fake))
        assertNull(BrowserBar.read(screen("org.mozilla.firefox", page)))
    }

    @Test
    fun otherAppsHaveNoBar() {
        assertNull(BrowserBar.read(screen("com.instagram.android", FakeNode("url_bar", text = "reddit.com"))))
    }
}
