package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.example.ui.theme.JetBrainsMonoFontFamily

internal fun buildInlineMarkdown(
  rawText: String,
  codeBg: Color,
  codeColor: Color,
  linkColor: Color,
  mutedColor: Color
): AnnotatedString {
  return buildAnnotatedString {
    appendFormattedSegment(
      text = rawText,
      codeBg = codeBg,
      codeColor = codeColor,
      linkColor = linkColor,
      mutedColor = mutedColor
    )
  }
}

private fun AnnotatedString.Builder.appendFormattedSegment(
  text: String,
  codeBg: Color,
  codeColor: Color,
  linkColor: Color,
  mutedColor: Color
) {
  var i = 0
  val len = text.length

  while (i < len) {
    val ch = text[i]

    // 1. Backslash escapes (\*, \_, \`, \[, \], \\, etc.)
    if (ch == '\\' && i + 1 < len && text[i + 1] in charArrayOf('\\', '`', '*', '_', '{', '}', '[', ']', '(', ')', '#', '+', '-', '.', '!', '|', '~', '<', '>')) {
      append(text[i + 1])
      i += 2
      continue
    }

    // 2. Inline code (`code` or ``code``)
    if (ch == '`') {
      var tickCount = 0
      while (i + tickCount < len && text[i + tickCount] == '`') tickCount++
      val delimiter = "`".repeat(tickCount)
      val end = text.indexOf(delimiter, i + tickCount)
      if (end != -1) {
        val codeContent = text.substring(i + tickCount, end).trim()
        pushStyle(
          SpanStyle(
            fontFamily = JetBrainsMonoFontFamily,
            background = codeBg,
            color = codeColor
          )
        )
        append(" $codeContent ")
        pop()
        i = end + tickCount
        continue
      } else {
        append(delimiter)
        i += tickCount
        continue
      }
    }

    // 3. Inline image ![alt](url) inside paragraph
    if (ch == '!' && i + 1 < len && text[i + 1] == '[') {
      val parsed = parseBracketAndParen(text, i + 1)
      if (parsed != null) {
        val (alt, _, nextIdx) = parsed
        val display = alt.trim().ifBlank { "imagen" }
        pushStyle(SpanStyle(color = mutedColor, fontStyle = FontStyle.Italic))
        append("[$display]")
        pop()
        i = nextIdx
        continue
      }
    }

    // 4. Markdown link [label](url) (including nested [![img](src)](href) fallback)
    if (ch == '[') {
      val parsed = parseBracketAndParen(text, i)
      if (parsed != null) {
        val (label, url, nextIdx) = parsed
        val cleanUrl = url.trim().substringBefore(" ")
        if (cleanUrl.startsWith("http://", ignoreCase = true) ||
          cleanUrl.startsWith("https://", ignoreCase = true) ||
          cleanUrl.startsWith("mailto:", ignoreCase = true)
        ) {
          val linkStyle = TextLinkStyles(
            style = SpanStyle(
              color = linkColor,
              fontWeight = FontWeight.Medium,
              textDecoration = TextDecoration.Underline
            )
          )
          pushLink(LinkAnnotation.Url(url = cleanUrl, styles = linkStyle))
          appendFormattedSegment(label, codeBg, codeColor, linkColor, mutedColor)
          pop()
        } else {
          pushStyle(SpanStyle(color = linkColor, fontWeight = FontWeight.Medium))
          appendFormattedSegment(label, codeBg, codeColor, linkColor, mutedColor)
          pop()
        }
        i = nextIdx
        continue
      }
    }

    // 5. Autolink <https://...>
    if (ch == '<') {
      val closeIdx = text.indexOf('>', i + 1)
      if (closeIdx != -1) {
        val inner = text.substring(i + 1, closeIdx).trim()
        if (inner.startsWith("http://", ignoreCase = true) || inner.startsWith("https://", ignoreCase = true)) {
          val linkStyle = TextLinkStyles(
            style = SpanStyle(
              color = linkColor,
              fontWeight = FontWeight.Medium,
              textDecoration = TextDecoration.Underline
            )
          )
          pushLink(LinkAnnotation.Url(url = inner, styles = linkStyle))
          append(inner)
          pop()
          i = closeIdx + 1
          continue
        }
      }
    }

    // 6. Bare URLs (https://... or http://...)
    if ((text.startsWith("https://", i) || text.startsWith("http://", i)) &&
      (i == 0 || text[i - 1].isWhitespace() || text[i - 1] == '(')
    ) {
      var end = i
      while (end < len && !text[end].isWhitespace()) end++
      var candidate = text.substring(i, end)
      while (candidate.isNotEmpty() && candidate.last() in charArrayOf('.', ',', ';', ':', ')', ']', '!', '?')) {
        candidate = candidate.dropLast(1)
        end--
      }
      if (candidate.length > 10) {
        val linkStyle = TextLinkStyles(
          style = SpanStyle(
            color = linkColor,
            textDecoration = TextDecoration.Underline
          )
        )
        pushLink(LinkAnnotation.Url(url = candidate, styles = linkStyle))
        append(candidate)
        pop()
        i = end
        continue
      }
    }

    // 7. Bold + Italic (***text*** or ___text___)
    if (text.startsWith("***", i) || text.startsWith("___", i)) {
      val marker = text.substring(i, i + 3)
      val end = text.indexOf(marker, i + 3)
      if (end != -1 && end > i + 3) {
        pushStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic))
        appendFormattedSegment(text.substring(i + 3, end), codeBg, codeColor, linkColor, mutedColor)
        pop()
        i = end + 3
        continue
      }
    }

    // 8. Bold (**text** or __text__)
    if (text.startsWith("**", i) || (text.startsWith("__", i) && isWordBoundaryStart(text, i))) {
      val marker = text.substring(i, i + 2)
      val end = findClosingMarker(text, marker, i + 2, requireBoundary = marker == "__")
      if (end != -1) {
        pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
        appendFormattedSegment(text.substring(i + 2, end), codeBg, codeColor, linkColor, mutedColor)
        pop()
        i = end + 2
        continue
      }
    }

    // 9. Strikethrough (~~text~~)
    if (text.startsWith("~~", i)) {
      val end = text.indexOf("~~", i + 2)
      if (end != -1 && end > i + 2) {
        pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = mutedColor))
        appendFormattedSegment(text.substring(i + 2, end), codeBg, codeColor, linkColor, mutedColor)
        pop()
        i = end + 2
        continue
      }
    }

    // 10. Italic (*text* or _text_)
    if ((ch == '*' || (ch == '_' && isWordBoundaryStart(text, i))) &&
      i + 1 < len &&
      !text[i + 1].isWhitespace() &&
      text[i + 1] != ch
    ) {
      val marker = ch.toString()
      val end = findClosingMarker(text, marker, i + 1, requireBoundary = ch == '_')
      if (end != -1 && !text[end - 1].isWhitespace()) {
        pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
        appendFormattedSegment(text.substring(i + 1, end), codeBg, codeColor, linkColor, mutedColor)
        pop()
        i = end + 1
        continue
      }
    }

    append(ch)
    i++
  }
}

private fun isWordBoundaryStart(text: String, index: Int): Boolean {
  if (index == 0) return true
  val prev = text[index - 1]
  return !prev.isLetterOrDigit()
}

private fun findClosingMarker(
  text: String,
  marker: String,
  startFrom: Int,
  requireBoundary: Boolean
): Int {
  var searchIdx = startFrom
  while (searchIdx < text.length) {
    val found = text.indexOf(marker, searchIdx)
    if (found == -1) return -1
    if (found > startFrom) {
      val afterIdx = found + marker.length
      val boundaryOk = !requireBoundary || afterIdx >= text.length || !text[afterIdx].isLetterOrDigit()
      if (boundaryOk) return found
    }
    searchIdx = found + 1
  }
  return -1
}

private fun parseBracketAndParen(text: String, openBracketIdx: Int): Triple<String, String, Int>? {
  if (openBracketIdx < 0 || openBracketIdx >= text.length || text[openBracketIdx] != '[') return null
  var depth = 0
  var closeBracket = -1
  var idx = openBracketIdx
  while (idx < text.length) {
    if (text[idx] == '\\') {
      idx += 2
      continue
    }
    if (text[idx] == '[') depth++
    else if (text[idx] == ']') {
      depth--
      if (depth == 0) {
        closeBracket = idx
        break
      }
    }
    idx++
  }
  if (closeBracket == -1 || closeBracket + 1 >= text.length || text[closeBracket + 1] != '(') return null

  var parenDepth = 0
  var closeParen = -1
  var pIdx = closeBracket + 1
  while (pIdx < text.length) {
    if (text[pIdx] == '\\') {
      pIdx += 2
      continue
    }
    if (text[pIdx] == '(') parenDepth++
    else if (text[pIdx] == ')') {
      parenDepth--
      if (parenDepth == 0) {
        closeParen = pIdx
        break
      }
    }
    pIdx++
  }
  if (closeParen == -1) return null

  val label = text.substring(openBracketIdx + 1, closeBracket)
  val url = text.substring(closeBracket + 2, closeParen)
  return Triple(label, url, closeParen + 1)
}
