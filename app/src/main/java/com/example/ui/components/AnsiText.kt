package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.theme.TerminalColorScheme

private val ANSI_REGEX = Regex("""\u001B\[([0-9;]*)m""")

/**
 * Parses common ANSI SGR color & bold escape sequences into Compose AnnotatedString.
 */
fun parseAnsiString(
    raw: String,
    defaultColor: Color,
    scheme: TerminalColorScheme
): AnnotatedString {
    if (!raw.contains('\u001B')) {
        return AnnotatedString(raw, SpanStyle(color = defaultColor))
    }

    return buildAnnotatedString {
        var currentColor = defaultColor
        var isBold = false
        var lastIndex = 0

        for (match in ANSI_REGEX.findAll(raw)) {
            if (match.range.first > lastIndex) {
                val segment = raw.substring(lastIndex, match.range.first)
                pushStyle(
                    SpanStyle(
                        color = currentColor,
                        fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal
                    )
                )
                append(segment)
                pop()
            }

            val codes = match.groupValues[1]
                .split(';')
                .mapNotNull { it.toIntOrNull() }
                .ifEmpty { listOf(0) }

            for (code in codes) {
                when (code) {
                    0 -> {
                        currentColor = defaultColor
                        isBold = false
                    }
                    1 -> isBold = true
                    22 -> isBold = false
                    30, 90 -> currentColor = defaultColor.copy(alpha = 0.65f)
                    31, 91 -> currentColor = scheme.ansiRed
                    32, 92 -> currentColor = scheme.ansiGreen
                    33, 93 -> currentColor = scheme.ansiYellow
                    34, 94 -> currentColor = scheme.ansiBlue
                    35, 95 -> currentColor = scheme.ansiMagenta
                    36, 96 -> currentColor = scheme.ansiCyan
                    37, 97 -> currentColor = scheme.foreground
                }
            }
            lastIndex = match.range.last + 1
        }

        if (lastIndex < raw.length) {
            pushStyle(
                SpanStyle(
                    color = currentColor,
                    fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal
                )
            )
            append(raw.substring(lastIndex))
            pop()
        }
    }
}

fun stripAnsi(raw: String): String = raw.replace(ANSI_REGEX, "")
