package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.DiffLine
import com.example.ai.DiffType
import com.example.ui.theme.ArtyBg
import com.example.ui.theme.ArtyCyan
import com.example.ui.theme.ArtyError
import com.example.ui.theme.ArtyErrorDim
import com.example.ui.theme.ArtyHairline
import com.example.ui.theme.ArtyLime
import com.example.ui.theme.ArtyMuted
import com.example.ui.theme.ArtySuccess
import com.example.ui.theme.ArtySuccessDim
import com.example.ui.theme.ArtySurface
import com.example.ui.theme.ArtySurfaceAlt
import com.example.ui.theme.ArtyText
import com.example.ui.theme.ArtyWarn
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.SyntaxComment
import com.example.ui.theme.SyntaxDecorator
import com.example.ui.theme.SyntaxKeyword
import com.example.ui.theme.SyntaxNumber
import com.example.ui.theme.SyntaxString
import com.example.ui.theme.SyntaxType

@Composable
fun SwissActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Color = ArtyLime,
    filled: Boolean = false,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val bg = when {
        !enabled -> ArtySurfaceAlt
        filled -> accent
        else -> accent.copy(alpha = 0.12f)
    }
    val fg = when {
        !enabled -> ArtyMuted
        filled -> ArtyBg
        else -> accent
    }
    val borderColor = when {
        !enabled -> ArtyHairline
        filled -> accent.copy(alpha = 0.9f)
        else -> accent.copy(alpha = 0.52f)
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StatusTag(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    bgColor: Color = color.copy(alpha = 0.16f)
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bgColor)
            .border(1.dp, color.copy(alpha = 0.58f), RoundedCornerShape(20.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = color,
            maxLines = 1
        )
    }
}

@Composable
fun SectionHeader(
    eyebrow: String,
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.horizontalGradient(
                    listOf(ArtySurface, ArtySurfaceAlt.copy(alpha = 0.92f))
                )
            )
            .border(width = 1.dp, color = ArtyHairline)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = eyebrow.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = ArtyCyan,
                maxLines = 1
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = ArtyText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        trailing?.invoke()
    }
}

fun highlightSyntax(code: String): AnnotatedString {
    val keywords = setOf(
        "import", "export", "from", "default", "function", "return", "const", "let", "var",
        "async", "await", "try", "catch", "if", "else", "interface", "type", "class", "new",
        "true", "false", "null", "undefined", "instanceof", "describe", "it", "test", "expect",
        "for", "while", "switch", "case", "break", "continue", "typeof", "as", "extends"
    )
    return buildAnnotatedString {
        append(code)
        // Strings (single, double, backtick)
        Regex("""'[^'\n]*'|"[^"\n]*"|`[^`\n]*`""").findAll(code).forEach {
            addStyle(SpanStyle(color = SyntaxString), it.range.first, it.range.last + 1)
        }
        // Decorators
        Regex("""@\w+""").findAll(code).forEach {
            addStyle(SpanStyle(color = SyntaxDecorator, fontWeight = FontWeight.Bold), it.range.first, it.range.last + 1)
        }
        // Numbers
        Regex("""\b\d+\b""").findAll(code).forEach {
            addStyle(SpanStyle(color = SyntaxNumber), it.range.first, it.range.last + 1)
        }
        // Keywords & Types
        Regex("""\b([a-zA-Z_]\w*)\b""").findAll(code).forEach { m ->
            val word = m.groupValues[1]
            if (word in keywords) {
                addStyle(SpanStyle(color = SyntaxKeyword), m.range.first, m.range.last + 1)
            } else if (word.first().isUpperCase() && word.length > 1) {
                addStyle(SpanStyle(color = SyntaxType), m.range.first, m.range.last + 1)
            }
        }
        // Comments applied last so comments always win visually
        Regex("""//[^\n]*""").findAll(code).forEach {
            addStyle(SpanStyle(color = SyntaxComment), it.range.first, it.range.last + 1)
        }
    }
}

class SyntaxHighlightTransformation : androidx.compose.ui.text.input.VisualTransformation {
    override fun filter(text: AnnotatedString): androidx.compose.ui.text.input.TransformedText {
        val raw = text.text
        val highlighted = if (raw.length <= 24_000) highlightSyntax(raw) else text
        return androidx.compose.ui.text.input.TransformedText(
            highlighted,
            androidx.compose.ui.text.input.OffsetMapping.Identity
        )
    }
}

@Composable
fun MarkdownProseView(
    raw: String,
    textColor: Color = ArtyText,
    modifier: Modifier = Modifier
) {
    // Strip fenced patch blocks from prose view since Patch Cards render them interactively
    val fenceStripRegex = Regex("""```[a-zA-Z0-9_+-]+\s+(?:file|path)=["']?[^\s"'`]+["']?\s*\n[\s\S]*?```""")
    val cleaned = fenceStripRegex.replace(raw, "").trim()
    val displayLines = cleaned.lines()

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        var inGenericCode = false
        val codeBuf = StringBuilder()

        displayLines.forEach { rawLine ->
            val line = rawLine.trimEnd()
            if (line.trimStart().startsWith("```")) {
                if (inGenericCode) {
                    Text(
                        text = highlightSyntax(codeBuf.toString().trimEnd()),
                        fontFamily = JetBrainsMono,
                        fontSize = 10.sp,
                        lineHeight = 15.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ArtyBg.copy(alpha = 0.9f))
                            .border(1.dp, ArtyHairline, RoundedCornerShape(10.dp))
                            .horizontalScroll(rememberScrollState())
                            .padding(10.dp)
                    )
                    codeBuf.clear()
                    inGenericCode = false
                } else {
                    inGenericCode = true
                }
                return@forEach
            }
            if (inGenericCode) {
                codeBuf.appendLine(line)
                return@forEach
            }
            when {
                line.isBlank() -> Spacer(Modifier.height(2.dp))
                line.startsWith("### ") || line.startsWith("## ") || line.startsWith("# ") -> {
                    val heading = line.trimStart('#').trim()
                    Text(
                        text = heading,
                        style = MaterialTheme.typography.titleMedium,
                        color = ArtyLime
                    )
                }
                line.startsWith("- ") || line.startsWith("• ") || line.startsWith("* ") -> {
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = "▪ ",
                            fontFamily = JetBrainsMono,
                            fontSize = 12.sp,
                            color = ArtyCyan
                        )
                        Text(
                            text = formatInlineMarkdown(line.drop(2).trim()),
                            style = MaterialTheme.typography.bodyMedium,
                            color = textColor
                        )
                    }
                }
                else -> {
                    Text(
                        text = formatInlineMarkdown(line),
                        style = MaterialTheme.typography.bodyMedium,
                        color = textColor
                    )
                }
            }
        }
        if (inGenericCode && codeBuf.isNotEmpty()) {
            Text(
                text = highlightSyntax(codeBuf.toString().trimEnd()),
                fontFamily = JetBrainsMono,
                fontSize = 10.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ArtyBg)
                    .border(1.dp, ArtyHairline)
                    .padding(8.dp)
            )
        }
    }
}

private fun formatInlineMarkdown(text: String): AnnotatedString {
    val result = StringBuilder()
    val boldRanges = mutableListOf<IntRange>()
    val codeRanges = mutableListOf<IntRange>()

    var i = 0
    while (i < text.length) {
        if (i + 1 < text.length && text[i] == '*' && text[i + 1] == '*') {
            val end = text.indexOf("**", i + 2)
            if (end > i + 2) {
                val startIdx = result.length
                val inner = text.substring(i + 2, end)
                result.append(inner)
                boldRanges.add(startIdx until result.length)
                i = end + 2
                continue
            }
        }
        if (text[i] == '`') {
            val end = text.indexOf('`', i + 1)
            if (end > i + 1) {
                val startIdx = result.length
                val inner = text.substring(i + 1, end)
                result.append(inner)
                codeRanges.add(startIdx until result.length)
                i = end + 1
                continue
            }
        }
        result.append(text[i])
        i++
    }

    return buildAnnotatedString {
        append(result.toString())
        boldRanges.forEach { r ->
            addStyle(SpanStyle(fontWeight = FontWeight.Bold, color = ArtyText), r.first, r.last + 1)
        }
        codeRanges.forEach { r ->
            addStyle(
                SpanStyle(
                    fontFamily = JetBrainsMono,
                    fontSize = 11.sp,
                    color = ArtyCyan,
                    background = ArtySurfaceAlt
                ),
                r.first,
                r.last + 1
            )
        }
    }
}

@Composable
fun UnifiedDiffView(
    lines: List<DiffLine>,
    modifier: Modifier = Modifier
) {
    val vScroll = rememberScrollState()
    val hScroll = rememberScrollState()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ArtyBg.copy(alpha = 0.92f))
            .border(1.dp, ArtyHairline, RoundedCornerShape(10.dp))
            .verticalScroll(vScroll)
            .horizontalScroll(hScroll)
            .padding(vertical = 4.dp)
    ) {
        lines.forEach { dl ->
            val bg = when (dl.type) {
                DiffType.ADD -> ArtySuccessDim
                DiffType.REMOVE -> ArtyErrorDim
                DiffType.CONTEXT -> Color.Transparent
            }
            val fg = when (dl.type) {
                DiffType.ADD -> ArtySuccess
                DiffType.REMOVE -> ArtyError
                DiffType.CONTEXT -> ArtyText.copy(alpha = 0.8f)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(bg)
                    .padding(horizontal = 8.dp, vertical = 1.dp)
            ) {
                Text(
                    text = dl.lineNumber.padStart(5),
                    fontFamily = JetBrainsMono,
                    fontSize = 10.sp,
                    color = ArtyMuted,
                    modifier = Modifier.width(44.dp)
                )
                Text(
                    text = dl.text.ifEmpty { " " },
                    fontFamily = JetBrainsMono,
                    fontSize = 11.sp,
                    color = fg,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
fun MetricCell(
    label: String,
    value: String,
    accent: Color = ArtyLime,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ArtySurfaceAlt)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = ArtyMuted,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = accent,
            maxLines = 1
        )
    }
}

@Composable
fun HairlineDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(ArtyHairline.copy(alpha = 0.8f))
    )
}

@Composable
fun PeerAvatarChip(
    name: String,
    color: Color,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = name,
            fontFamily = JetBrainsMono,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1
        )
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = subtitle,
                fontFamily = JetBrainsMono,
                fontSize = 9.sp,
                color = ArtyMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
fun EmptyPanelHint(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ArtyCyan.copy(alpha = 0.7f),
            modifier = Modifier.size(28.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = ArtyText
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = ArtyMuted
        )
    }
}
