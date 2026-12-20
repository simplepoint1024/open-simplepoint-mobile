package org.simplepoint.mobile.android.ui.common

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.simplepoint.mobile.android.theme.LocalSimplePointTheme

private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data class CodeBlock(val language: String, val code: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class BulletItem(val marker: String, val text: String) : MdBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MdBlock
    data object Divider : MdBlock
}

/**
 * Lightweight, safe GFM Markdown renderer for Jetpack Compose covering headings, bold/italic/code,
 * clickable links, fenced code blocks with copy, blockquotes, lists, dividers, and pipe tables.
 */
@Suppress("DEPRECATION")
@Composable
fun SimpleMarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    onLinkClick: ((String) -> Unit)? = null
) {
    val sp = LocalSimplePointTheme.current
    val context = LocalContext.current
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        2 -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        else -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    }
                    InlineMarkdownLine(
                        text = block.text,
                        style = style,
                        color = sp.onSurfaceColor,
                        linkColor = sp.primaryColor,
                        codeBg = sp.surfaceContainerColor,
                        onLinkClick = onLinkClick
                    )
                }
                is MdBlock.Paragraph -> {
                    InlineMarkdownLine(
                        text = block.text,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                        color = sp.onSurfaceColor,
                        linkColor = sp.primaryColor,
                        codeBg = sp.surfaceContainerColor,
                        onLinkClick = onLinkClick
                    )
                }
                is MdBlock.Quote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .clip(RoundedCornerShape(8.dp))
                            .background(sp.surfaceContainerColor.copy(alpha = 0.7f))
                            .padding(end = 10.dp, top = 8.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(20.dp)
                                .background(sp.primaryColor)
                        )
                        InlineMarkdownLine(
                            text = block.text,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontStyle = FontStyle.Italic,
                                lineHeight = 20.sp
                            ),
                            color = sp.onSurfaceVariantColor,
                            linkColor = sp.primaryColor,
                            codeBg = sp.surfaceColor,
                            onLinkClick = onLinkClick
                        )
                    }
                }
                is MdBlock.BulletItem -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = block.marker,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = sp.primaryColor
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            InlineMarkdownLine(
                                text = block.text,
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                                color = sp.onSurfaceColor,
                                linkColor = sp.primaryColor,
                                codeBg = sp.surfaceContainerColor,
                                onLinkClick = onLinkClick
                            )
                        }
                    }
                }
                is MdBlock.CodeBlock -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = sp.surfaceContainerColor,
                        border = BorderStroke(1.dp, sp.outlineVariantColor)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(sp.outlineVariantColor.copy(alpha = 0.25f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = block.language.ifBlank { "code" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sp.onSurfaceVariantColor,
                                    fontFamily = FontFamily.Monospace
                                )
                                IconButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("code", block.code))
                                        Toast.makeText(context, "已复制代码", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = "Copy",
                                        tint = sp.onSurfaceVariantColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            Text(
                                text = block.code,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 18.sp
                                ),
                                color = sp.onSurfaceColor,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(10.dp)
                            )
                        }
                    }
                }
                is MdBlock.Table -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = sp.surfaceColor,
                        border = BorderStroke(1.dp, sp.outlineVariantColor)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            Row(
                                modifier = Modifier
                                    .background(sp.surfaceContainerColor)
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                block.headers.forEach { header ->
                                    Text(
                                        text = header,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = sp.onSurfaceColor,
                                        modifier = Modifier.width(120.dp)
                                    )
                                }
                            }
                            block.rows.forEach { rowCells ->
                                HorizontalDivider(color = sp.outlineVariantColor.copy(alpha = 0.6f))
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    block.headers.indices.forEach { colIdx ->
                                        Text(
                                            text = rowCells.getOrElse(colIdx) { "" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = sp.onSurfaceColor,
                                            modifier = Modifier.width(120.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                MdBlock.Divider -> {
                    HorizontalDivider(color = sp.outlineVariantColor)
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun InlineMarkdownLine(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    color: Color,
    linkColor: Color,
    codeBg: Color,
    onLinkClick: ((String) -> Unit)?
) {
    val annotated = remember(text, linkColor, codeBg) {
        parseInlineMarkdown(text, linkColor, codeBg)
    }
    if (onLinkClick != null && annotated.getStringAnnotations("URL", 0, annotated.length).isNotEmpty()) {
        ClickableText(
            text = annotated,
            style = style.copy(color = color),
            onClick = { offset ->
                annotated.getStringAnnotations("URL", offset, offset)
                    .firstOrNull()?.item?.let(onLinkClick)
            }
        )
    } else {
        Text(
            text = annotated,
            style = style,
            color = color
        )
    }
}

private fun parseInlineMarkdown(
    input: String,
    linkColor: Color,
    codeBg: Color
): AnnotatedString = buildAnnotatedString {
    var i = 0
    val n = input.length
    while (i < n) {
        when {
            // Inline code `...`
            input[i] == '`' -> {
                val end = input.indexOf('`', i + 1)
                if (end > i + 1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = codeBg,
                            fontSize = 13.sp
                        )
                    ) {
                        append(input.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    append(input[i++])
                }
            }
            // Bold **...**
            input.startsWith("**", i) -> {
                val end = input.indexOf("**", i + 2)
                if (end > i + 2) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(input.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    append("**")
                    i += 2
                }
            }
            // Markdown link [label](url)
            input[i] == '[' -> {
                val closeBracket = input.indexOf(']', i + 1)
                if (closeBracket > i + 1 && closeBracket + 1 < n && input[closeBracket + 1] == '(') {
                    val closeParen = input.indexOf(')', closeBracket + 2)
                    if (closeParen > closeBracket + 2) {
                        val label = input.substring(i + 1, closeBracket)
                        val url = input.substring(closeBracket + 2, closeParen).trim()
                        val safe = url.startsWith("/") ||
                            url.startsWith("https://", ignoreCase = true) ||
                            url.startsWith("http://", ignoreCase = true)
                        if (safe) {
                            pushStringAnnotation(tag = "URL", annotation = url)
                            withStyle(
                                SpanStyle(
                                    color = linkColor,
                                    textDecoration = TextDecoration.Underline,
                                    fontWeight = FontWeight.Medium
                                )
                            ) {
                                append(label)
                            }
                            pop()
                        } else {
                            append(label)
                        }
                        i = closeParen + 1
                    } else {
                        append(input[i++])
                    }
                } else {
                    append(input[i++])
                }
            }
            // Italic *...* (single asterisk not followed by space)
            input[i] == '*' && i + 1 < n && input[i + 1] != ' ' -> {
                val end = input.indexOf('*', i + 1)
                if (end > i + 1) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(input.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    append(input[i++])
                }
            }
            else -> append(input[i++])
        }
    }
}

private fun parseMarkdownBlocks(raw: String): List<MdBlock> {
    val lines = raw.replace("\r\n", "\n").lines()
    val result = mutableListOf<MdBlock>()
    var i = 0
    val paraBuf = mutableListOf<String>()

    fun flushPara() {
        if (paraBuf.isNotEmpty()) {
            result.add(MdBlock.Paragraph(paraBuf.joinToString("\n")))
            paraBuf.clear()
        }
    }

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()
        when {
            trimmed.isEmpty() -> {
                flushPara()
                i++
            }
            trimmed.startsWith("```") -> {
                flushPara()
                val lang = trimmed.removePrefix("```").trim()
                val codeLines = mutableListOf<String>()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    codeLines.add(lines[i])
                    i++
                }
                if (i < lines.size) i++
                result.add(MdBlock.CodeBlock(lang, codeLines.joinToString("\n")))
            }
            trimmed == "---" || trimmed == "***" || trimmed == "___" -> {
                flushPara()
                result.add(MdBlock.Divider)
                i++
            }
            trimmed.startsWith("### ") -> {
                flushPara()
                result.add(MdBlock.Heading(3, trimmed.removePrefix("### ").trim()))
                i++
            }
            trimmed.startsWith("## ") -> {
                flushPara()
                result.add(MdBlock.Heading(2, trimmed.removePrefix("## ").trim()))
                i++
            }
            trimmed.startsWith("# ") -> {
                flushPara()
                result.add(MdBlock.Heading(1, trimmed.removePrefix("# ").trim()))
                i++
            }
            trimmed.startsWith("> ") -> {
                flushPara()
                val quoteLines = mutableListOf<String>()
                while (i < lines.size && lines[i].trim().startsWith(">")) {
                    quoteLines.add(lines[i].trim().removePrefix(">").trim())
                    i++
                }
                result.add(MdBlock.Quote(quoteLines.joinToString("\n")))
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") -> {
                flushPara()
                result.add(MdBlock.BulletItem("•", trimmed.drop(2).trim()))
                i++
            }
            ORDERED_LIST_REGEX.matches(trimmed) -> {
                flushPara()
                val m = ORDERED_LIST_REGEX.matchEntire(trimmed)!!
                result.add(MdBlock.BulletItem("${m.groupValues[1]}.", m.groupValues[2].trim()))
                i++
            }
            trimmed.startsWith("|") && i + 1 < lines.size && isTableSeparatorLine(lines[i + 1]) -> {
                flushPara()
                val headers = splitTableRow(trimmed)
                i += 2
                val rows = mutableListOf<List<String>>()
                while (i < lines.size && lines[i].trim().startsWith("|")) {
                    rows.add(splitTableRow(lines[i].trim()))
                    i++
                }
                result.add(MdBlock.Table(headers, rows))
            }
            else -> {
                paraBuf.add(line)
                i++
            }
        }
    }
    flushPara()
    return result
}

private val ORDERED_LIST_REGEX = Regex("^(\\d+)\\.\\s+(.+)$")

private fun isTableSeparatorLine(line: String): Boolean {
    val t = line.trim()
    return t.startsWith("|") && t.contains("---")
}

private fun splitTableRow(line: String): List<String> =
    line.trim().removePrefix("|").removeSuffix("|").split("|").map { it.trim() }
