package com.clipbridge.app

import com.clipbridge.app.data.ClipboardReadResult
import com.clipbridge.app.data.extractClipText
import org.junit.Assert.assertEquals
import org.junit.Test

class ClipboardHelperTest {
    @Test
    fun zeroItemsReturnsUnavailable() {
        assertEquals(ClipboardReadResult.Unavailable, extractClipText(0) { null })
    }

    @Test
    fun returnsFirstNonEmptyItem() {
        val items = listOf(null, "", "https://example.com")
        assertEquals(
            ClipboardReadResult.Text("https://example.com"),
            extractClipText(items.size) { index -> items[index] },
        )
    }

    @Test
    fun allEmptyItemsReturnsNonText() {
        val items = listOf(null, "")
        assertEquals(
            ClipboardReadResult.NonText,
            extractClipText(items.size) { index -> items[index] },
        )
    }
}
