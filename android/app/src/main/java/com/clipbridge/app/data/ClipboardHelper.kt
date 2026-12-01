package com.clipbridge.app.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

sealed interface ClipboardReadResult {
    data class Text(val value: String) : ClipboardReadResult

    data object NonText : ClipboardReadResult

    data object Unavailable : ClipboardReadResult
}

fun readClipboard(
    context: Context,
    manager: ClipboardManager,
): ClipboardReadResult {
    val clip = manager.primaryClip ?: return ClipboardReadResult.Unavailable
    if (clip.itemCount == 0) {
        return ClipboardReadResult.Unavailable
    }
    return extractClipText(clip.itemCount) { index ->
        val item = clip.getItemAt(index)
        item.text?.toString()
            ?: runCatching { item.coerceToStyledText(context)?.toString() }.getOrNull()
            ?: runCatching { item.coerceToText(context)?.toString() }.getOrNull()
    }
}

internal fun extractClipText(
    itemCount: Int,
    readItem: (Int) -> String?,
): ClipboardReadResult {
    if (itemCount <= 0) {
        return ClipboardReadResult.Unavailable
    }
    for (index in 0 until itemCount) {
        val value = readItem(index)
        if (!value.isNullOrEmpty()) {
            return ClipboardReadResult.Text(value)
        }
    }
    return ClipboardReadResult.NonText
}

fun writeClipboard(
    manager: ClipboardManager,
    text: String,
) {
    manager.setPrimaryClip(ClipData.newPlainText("ClipBridge", text))
}
