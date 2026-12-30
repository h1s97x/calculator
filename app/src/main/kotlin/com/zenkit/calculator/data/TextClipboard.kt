package com.zenkit.calculator.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

/** 系统剪贴板抽象：让 ViewModel 的复制逻辑与 Android ClipboardManager 解耦，便于单测。 */
interface TextClipboard {
    /** 写入纯文本，返回是否写入成功。 */
    fun copy(text: String): Boolean
}

/** 无系统剪贴板环境的空实现（默认 / 预览）。 */
object NoopTextClipboard : TextClipboard {
    override fun copy(text: String): Boolean = false
}

/** 系统剪贴板实现：使用 ClipboardManager 写入纯文本（Android 8+ 兼容）。 */
class AndroidTextClipboard(context: Context) : TextClipboard {
    private val manager = context.applicationContext
        .getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

    override fun copy(text: String): Boolean {
        val clipboard = manager ?: return false
        return runCatching {
            clipboard.setPrimaryClip(ClipData.newPlainText("计算结果", text))
            true
        }.getOrDefault(false)
    }
}
