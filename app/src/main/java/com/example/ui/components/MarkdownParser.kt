package com.example.ui.components

internal enum class MdTableAlign {
  LEFT,
  CENTER,
  RIGHT
}

internal enum class MdAlertType(val label: String) {
  NOTE("Nota"),
  TIP("Consejo"),
  IMPORTANT("Importante"),
  WARNING("Advertencia"),
  CAUTION("Precaución")
}

internal sealed interface MdBlock {
  data class Heading(val level: Int, val text: String) : MdBlock
  data class Paragraph(val text: String) : MdBlock
  data class ListItem(
    val depth: Int,
    val orderedIndex: Int?,
    val checked: Boolean?,
    val text: String
  ) : MdBlock
  data class Quote(val alertType: MdAlertType?, val lines: List<String>) : MdBlock
  data class CodeBlock(val language: String, val code: String) : MdBlock
  data class Table(
    val headers: List<String>,
    val alignments: List<MdTableAlign>,
    val rows: List<List<String>>
  ) : MdBlock
  data class ImageBlock(
    val alt: String,
    val url: String,
    val linkUrl: String? = null
  ) : MdBlock
  data class BadgeRow(val badges: List<ImageBlock>) : MdBlock
  data object Divider : MdBlock
}

internal object MarkdownParser {

  private val htmlCommentRegex = Regex("<!--[\\s\\S]*?-->")
  private val refDefRegex = Regex("^\\[([^\\]]+)]\\s*:\\s*(\\S+)(?:\\s+\"[^\"]*\")?\\s*$")
  private val atxHeadingRegex = Regex("^(#{1,6})\\s+(.+?)\\s*#*$")
  private val dividerRegex = Regex("^[-*_]{3,}\\s*$")
  private val orderedListRegex = Regex("^(\\d{1,4})[.)]\\s+(.+)$")
  private val unorderedListRegex = Regex("^[-*+]\\s+(.+)$")
  private val taskPrefixRegex = Regex("^\\[([ xX])]\\s+(.*)$")
  private val linkedImageRegex = Regex("^\\[!\\[([^\\]]*)]\\(([^)\\s]+)(?:\\s+\"[^\"]*\")?\\)]\\(([^)\\s]+)(?:\\s+\"[^\"]*\")?\\)$")
  private val standaloneImageRegex = Regex("^!\\[([^\\]]*)]\\(([^)\\s]+)(?:\\s+\"[^\"]*\")?\\)$")
  private val htmlHeadingRegex = Regex("(?i)<h([1-6])(?:\\s[^>]*)?>(.*?)</h\\1>")
  private val htmlImgAnchorRegex = Regex("(?is)<a\\s+[^>]*href=[\"']([^\"']+)[\"'][^>]*>\\s*<img\\s+([^>]*)/?>\\s*</a>")
  private val htmlImgRegex = Regex("(?is)<img\\s+([^>]*)/?>")
  private val htmlAnchorRegex = Regex("(?is)<a\\s+[^>]*href=[\"']([^\"']+)[\"'][^>]*>(.*?)</a>")
  private val htmlSummaryRegex = Regex("(?is)<summary[^>]*>(.*?)</summary>")
  private val htmlListItemRegex = Regex("(?is)<li[^>]*>(.*?)</li>")
  private val htmlAttrSrcRegex = Regex("(?is)\\bsrc=[\"']([^\"']+)[\"']")
  private val htmlAttrAltRegex = Regex("(?is)\\balt=[\"']([^\"']*)[\"']")

  fun parse(rawInput: String): List<MdBlock> {
    if (rawInput.isBlank()) return emptyList()

    val normalizedLines = preprocessOutsideCodeFences(rawInput.replace("\r\n", "\n"))
    val (contentLines, refLinks) = extractReferenceDefinitions(normalizedLines)

    val blocks = mutableListOf<MdBlock>()
    val paragraphBuffer = mutableListOf<String>()
    var i = 0

    fun flushParagraph() {
      if (paragraphBuffer.isEmpty()) return
      val joined = buildString {
        paragraphBuffer.forEachIndexed { idx, part ->
          if (idx > 0) {
            if (paragraphBuffer[idx - 1].endsWith("  ") || paragraphBuffer[idx - 1].endsWith("\\")) {
              append('\n')
            } else {
              append(' ')
            }
          }
          append(part.removeSuffix("\\").trimEnd())
        }
      }.trim()
      if (joined.isNotEmpty()) {
        blocks.add(MdBlock.Paragraph(resolveRefLinks(joined, refLinks)))
      }
      paragraphBuffer.clear()
    }

    while (i < contentLines.size) {
      val line = contentLines[i]
      val trimmed = line.trim()

      // 1. Fenced code blocks (``` or ~~~ of length >= 3)
      val fenceMatch = Regex("^(`{3,}|~{3,})(.*)$").find(trimmed)
      if (fenceMatch != null) {
        flushParagraph()
        val fence = fenceMatch.groupValues[1]
        val fenceChar = fence.first()
        val fenceLen = fence.length
        val lang = fenceMatch.groupValues[2].trim().substringBefore(" ")
        val codeLines = mutableListOf<String>()
        i++
        while (i < contentLines.size) {
          val candidate = contentLines[i].trim()
          if (candidate.length >= fenceLen &&
            candidate.all { it == fenceChar }
          ) {
            i++
            break
          }
          codeLines.add(contentLines[i])
          i++
        }
        blocks.add(MdBlock.CodeBlock(lang, codeLines.joinToString("\n")))
        continue
      }

      // 2. Empty line
      if (trimmed.isEmpty()) {
        flushParagraph()
        i++
        continue
      }

      // 3. Setext Heading (Title followed by === or ---)
      if (i + 1 < contentLines.size) {
        val nextTrimmed = contentLines[i + 1].trim()
        val isSetextH1 = nextTrimmed.matches(Regex("^={3,}$"))
        val isSetextH2 = nextTrimmed.matches(Regex("^-{3,}$")) && !trimmed.startsWith("|") &&
          !trimmed.startsWith(">") && !unorderedListRegex.matches(trimmed) && !orderedListRegex.matches(trimmed)
        if ((isSetextH1 || isSetextH2) && !trimmed.startsWith("#")) {
          val titleText = if (paragraphBuffer.isNotEmpty()) {
            val prev = paragraphBuffer.joinToString(" ").trim()
            paragraphBuffer.clear()
            "$prev $trimmed".trim()
          } else {
            trimmed
          }
          blocks.add(MdBlock.Heading(if (isSetextH1) 1 else 2, resolveRefLinks(titleText, refLinks)))
          i += 2
          continue
        }
      }

      // 4. Horizontal Divider
      if (dividerRegex.matches(trimmed)) {
        flushParagraph()
        blocks.add(MdBlock.Divider)
        i++
        continue
      }

      // 5. ATX Headings (# Title)
      val atxMatch = atxHeadingRegex.find(trimmed)
      if (atxMatch != null) {
        flushParagraph()
        val level = atxMatch.groupValues[1].length.coerceIn(1, 6)
        val text = resolveRefLinks(atxMatch.groupValues[2].trim(), refLinks)
        if (text.isNotEmpty()) {
          blocks.add(MdBlock.Heading(level, text))
        }
        i++
        continue
      }

      // 6. GFM Pipe Table
      if (i + 1 < contentLines.size &&
        trimmed.contains("|") &&
        isTableSeparatorRow(contentLines[i + 1].trim())
      ) {
        flushParagraph()
        val headers = splitTableRow(trimmed).map { resolveRefLinks(it, refLinks) }
        val alignments = parseTableAlignments(contentLines[i + 1].trim(), headers.size)
        val rows = mutableListOf<List<String>>()
        i += 2
        while (i < contentLines.size) {
          val rowTrimmed = contentLines[i].trim()
          if (rowTrimmed.isEmpty() || !rowTrimmed.contains("|") || rowTrimmed.startsWith("```") || rowTrimmed.startsWith("~~~")) {
            break
          }
          val cells = splitTableRow(rowTrimmed).map { resolveRefLinks(it, refLinks) }
          if (cells.isNotEmpty()) {
            val normalizedCells = if (cells.size < headers.size) {
              cells + List(headers.size - cells.size) { "" }
            } else {
              cells.take(headers.size)
            }
            rows.add(normalizedCells)
          }
          i++
        }
        if (headers.isNotEmpty()) {
          blocks.add(MdBlock.Table(headers, alignments, rows))
        }
        continue
      }

      // 7. Grouped Blockquote & GitHub Callout Alerts (> [!NOTE])
      if (trimmed.startsWith(">")) {
        flushParagraph()
        val quoteLines = mutableListOf<String>()
        while (i < contentLines.size) {
          val qTrim = contentLines[i].trim()
          if (!qTrim.startsWith(">")) break
          val stripped = qTrim.removePrefix(">").trimStart()
          if (stripped.isNotEmpty() || quoteLines.isNotEmpty()) {
            quoteLines.add(resolveRefLinks(stripped, refLinks))
          }
          i++
        }
        val firstLine = quoteLines.firstOrNull()?.trim().orEmpty()
        val alertType = when {
          firstLine.equals("[!NOTE]", ignoreCase = true) -> MdAlertType.NOTE
          firstLine.equals("[!TIP]", ignoreCase = true) -> MdAlertType.TIP
          firstLine.equals("[!IMPORTANT]", ignoreCase = true) -> MdAlertType.IMPORTANT
          firstLine.equals("[!WARNING]", ignoreCase = true) -> MdAlertType.WARNING
          firstLine.equals("[!CAUTION]", ignoreCase = true) -> MdAlertType.CAUTION
          else -> null
        }
        val bodyLines = if (alertType != null) quoteLines.drop(1) else quoteLines
        val cleanLines = bodyLines.dropWhile { it.isBlank() }.dropLastWhile { it.isBlank() }
        if (cleanLines.isNotEmpty() || alertType != null) {
          blocks.add(MdBlock.Quote(alertType, cleanLines))
        }
        continue
      }

      // 8. Standalone / Badge Images (supports consecutive badge lines grouped into a BadgeRow)
      val inlineBadges = extractImageRowIfOnlyImages(resolveRefLinks(trimmed, refLinks))
      if (inlineBadges != null) {
        flushParagraph()
        val collectedBadges = mutableListOf<MdBlock.ImageBlock>()
        val isBadgeLike = inlineBadges.size > 1 || inlineBadges.all { isLikelyBadge(it) }
        if (isBadgeLike) {
          collectedBadges.addAll(inlineBadges)
          var lookahead = i + 1
          while (lookahead < contentLines.size) {
            val nextTrim = contentLines[lookahead].trim()
            if (nextTrim.isEmpty()) {
              lookahead++
              continue
            }
            val nextBadges = extractImageRowIfOnlyImages(resolveRefLinks(nextTrim, refLinks))
            if (nextBadges != null && (nextBadges.size > 1 || nextBadges.all { isLikelyBadge(it) })) {
              collectedBadges.addAll(nextBadges)
              i = lookahead
              lookahead++
            } else {
              break
            }
          }
          blocks.add(MdBlock.BadgeRow(collectedBadges))
        } else {
          blocks.add(inlineBadges.first())
        }
        i++
        continue
      }

      // 9. Ordered & Unordered & Task Lists
      val leadingSpaces = line.takeWhile { it == ' ' || it == '\t' }.sumOf { if (it == '\t') 2 else 1 }
      val depth = (leadingSpaces / 2).coerceIn(0, 4)

      val unorderedMatch = unorderedListRegex.find(trimmed)
      if (unorderedMatch != null) {
        flushParagraph()
        val itemBody = unorderedMatch.groupValues[1].trim()
        val taskMatch = taskPrefixRegex.find(itemBody)
        if (taskMatch != null) {
          val checked = taskMatch.groupValues[1].equals("x", ignoreCase = true)
          val text = resolveRefLinks(taskMatch.groupValues[2].trim(), refLinks)
          blocks.add(MdBlock.ListItem(depth, orderedIndex = null, checked = checked, text = text))
        } else {
          blocks.add(MdBlock.ListItem(depth, orderedIndex = null, checked = null, text = resolveRefLinks(itemBody, refLinks)))
        }
        i++
        continue
      }

      val orderedMatch = orderedListRegex.find(trimmed)
      if (orderedMatch != null) {
        flushParagraph()
        val indexNum = orderedMatch.groupValues[1].toIntOrNull() ?: 1
        val itemBody = resolveRefLinks(orderedMatch.groupValues[2].trim(), refLinks)
        blocks.add(MdBlock.ListItem(depth, orderedIndex = indexNum, checked = null, text = itemBody))
        i++
        continue
      }

      // 10. Regular paragraph line
      paragraphBuffer.add(line.trimStart())
      i++
    }

    flushParagraph()
    return blocks
  }

  fun resolveRepoImageUrl(url: String, repoOwner: String?, repoName: String?, branch: String = "HEAD"): String {
    val clean = url.trim()
    if (clean.startsWith("http://", ignoreCase = true) ||
      clean.startsWith("https://", ignoreCase = true) ||
      clean.startsWith("data:", ignoreCase = true)
    ) {
      return clean
    }
    if (repoOwner.isNullOrBlank() || repoName.isNullOrBlank()) return clean
    val normalizedPath = clean.removePrefix("./").removePrefix("/")
    return "https://raw.githubusercontent.com/$repoOwner/$repoName/$branch/$normalizedPath"
  }

  fun isLikelyBadge(image: MdBlock.ImageBlock): Boolean {
    val lowerUrl = image.url.lowercase()
    return lowerUrl.contains("shields.io") ||
      lowerUrl.contains("badgen.net") ||
      lowerUrl.contains("badge.svg") ||
      lowerUrl.contains("/workflows/") ||
      lowerUrl.contains("codecov.io") ||
      lowerUrl.contains("coveralls.io") ||
      lowerUrl.endsWith(".svg") ||
      lowerUrl.contains(".svg?")
  }

  private fun extractImageRowIfOnlyImages(trimmed: String): List<MdBlock.ImageBlock>? {
    linkedImageRegex.find(trimmed)?.let { m ->
      return listOf(
        MdBlock.ImageBlock(
          alt = m.groupValues[1].trim(),
          url = m.groupValues[2].trim(),
          linkUrl = m.groupValues[3].trim()
        )
      )
    }
    standaloneImageRegex.find(trimmed)?.let { m ->
      return listOf(
        MdBlock.ImageBlock(
          alt = m.groupValues[1].trim(),
          url = m.groupValues[2].trim(),
          linkUrl = null
        )
      )
    }

    // Multiple images/badges on one line separated by whitespace
    val tokenPattern = Regex("""\[!\[([^\]]*)]\(([^)\s]+)(?:\s+"[^"]*")?\)]\(([^)\s]+)(?:\s+"[^"]*")?\)|!\[([^\]]*)]\(([^)\s]+)(?:\s+"[^"]*")?\)""")
    val matches = tokenPattern.findAll(trimmed).toList()
    if (matches.isEmpty()) return null
    val remainder = tokenPattern.replace(trimmed, "").trim()
    if (remainder.isNotEmpty()) return null

    return matches.map { m ->
      if (m.groupValues[2].isNotEmpty()) {
        MdBlock.ImageBlock(
          alt = m.groupValues[1].trim(),
          url = m.groupValues[2].trim(),
          linkUrl = m.groupValues[3].trim()
        )
      } else {
        MdBlock.ImageBlock(
          alt = m.groupValues[4].trim(),
          url = m.groupValues[5].trim(),
          linkUrl = null
        )
      }
    }
  }

  private fun preprocessOutsideCodeFences(raw: String): List<String> {
    // Split into fenced code segments and non-code segments so we don't alter code examples.
    val rawLines = raw.split('\n')
    val segments = mutableListOf<Pair<Boolean, MutableList<String>>>()
    var inFence = false
    var fenceChar = '`'
    var fenceLen = 0

    for (line in rawLines) {
      val trimmed = line.trim()
      if (!inFence) {
        val m = Regex("^(`{3,}|~{3,})").find(trimmed)
        if (m != null) {
          inFence = true
          fenceChar = m.groupValues[1].first()
          fenceLen = m.groupValues[1].length
          segments.add(true to mutableListOf(line))
          continue
        }
        if (segments.isEmpty() || segments.last().first) {
          segments.add(false to mutableListOf(line))
        } else {
          segments.last().second.add(line)
        }
      } else {
        segments.last().second.add(line)
        if (trimmed.length >= fenceLen && trimmed.all { it == fenceChar }) {
          inFence = false
        }
      }
    }

    val output = mutableListOf<String>()
    for ((isCode, lines) in segments) {
      if (isCode) {
        output.addAll(lines)
      } else {
        val cleaned = normalizeHtmlInText(lines.joinToString("\n"))
        output.addAll(cleaned.split('\n'))
      }
    }
    return output
  }

  private fun normalizeHtmlInText(text: String): String {
    var s = text
      .replace(htmlCommentRegex, "")
      .replace(Regex("(?is)<br\\s*/?>"), "\n")
      .replace(Regex("(?is)<hr\\s*/?>"), "\n---\n")
      .replace(Regex("(?is)</?(?:p|div|center|section|article|picture|figure|figcaption|ul|ol|details|thead|tbody|tr)(?:\\s[^>]*)?>"), "\n")
      .replace(Regex("(?is)<source(?:\\s[^>]*)?/?>"), "")

    s = htmlHeadingRegex.replace(s) { m ->
      val level = m.groupValues[1].toIntOrNull()?.coerceIn(1, 6) ?: 2
      val inner = m.groupValues[2].replace(Regex("<[^>]+>"), "").trim()
      "\n${"#".repeat(level)} $inner\n"
    }
    s = htmlSummaryRegex.replace(s) { m ->
      "\n**${m.groupValues[1].trim()}**\n"
    }
    s = htmlListItemRegex.replace(s) { m ->
      "\n- ${m.groupValues[1].trim()}\n"
    }
    s = htmlImgAnchorRegex.replace(s) { m ->
      val href = m.groupValues[1].trim()
      val attrs = m.groupValues[2]
      val src = htmlAttrSrcRegex.find(attrs)?.groupValues?.get(1)?.trim().orEmpty()
      val alt = htmlAttrAltRegex.find(attrs)?.groupValues?.get(1)?.trim().orEmpty()
      if (src.isNotEmpty()) "[![$alt]($src)]($href)" else "[$alt]($href)"
    }
    s = htmlImgRegex.replace(s) { m ->
      val attrs = m.groupValues[1]
      val src = htmlAttrSrcRegex.find(attrs)?.groupValues?.get(1)?.trim().orEmpty()
      val alt = htmlAttrAltRegex.find(attrs)?.groupValues?.get(1)?.trim().orEmpty()
      if (src.isNotEmpty()) "![$alt]($src)" else ""
    }
    s = htmlAnchorRegex.replace(s) { m ->
      val href = m.groupValues[1].trim()
      val label = m.groupValues[2].replace(Regex("<[^>]+>"), "").trim().ifBlank { href }
      "[$label]($href)"
    }

    // Inline formatting tags
    s = s
      .replace(Regex("(?is)<(?:strong|b)(?:\\s[^>]*)?>(.*?)</(?:strong|b)>"), "**$1**")
      .replace(Regex("(?is)<(?:em|i)(?:\\s[^>]*)?>(.*?)</(?:em|i)>"), "*$1*")
      .replace(Regex("(?is)<(?:code|kbd|samp|var)(?:\\s[^>]*)?>(.*?)</(?:code|kbd|samp|var)>"), "`$1`")
      .replace(Regex("(?is)<(?:del|s|strike)(?:\\s[^>]*)?>(.*?)</(?:del|s|strike)>"), "~~$1~~")
      // Remove remaining stray container tags like <span>, <sub>, <sup>, <td ...>, etc. cleanly
      .replace(Regex("(?is)</?(?:span|sub|sup|small|big|font|table|th|td)(?:\\s[^>]*)?>"), " ")

    return decodeHtmlEntities(s)
  }

  private fun decodeHtmlEntities(input: String): String =
    input
      .replace("&nbsp;", " ")
      .replace("&amp;", "&")
      .replace("&lt;", "<")
      .replace("&gt;", ">")
      .replace("&quot;", "\"")
      .replace("&#39;", "'")
      .replace("&apos;", "'")
      .replace("&mdash;", "—")
      .replace("&ndash;", "–")

  private fun extractReferenceDefinitions(lines: List<String>): Pair<List<String>, Map<String, String>> {
    val refs = mutableMapOf<String, String>()
    val kept = mutableListOf<String>()
    var inFence = false
    for (line in lines) {
      val trimmed = line.trim()
      if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
        inFence = !inFence
        kept.add(line)
        continue
      }
      if (!inFence) {
        val m = refDefRegex.find(trimmed)
        if (m != null) {
          refs[m.groupValues[1].lowercase()] = m.groupValues[2].trim()
          continue
        }
      }
      kept.add(line)
    }
    return kept to refs
  }

  private fun resolveRefLinks(text: String, refs: Map<String, String>): String {
    if (refs.isEmpty()) return text
    // [label][id] or [label][]
    return Regex("\\[([^\\]]+)]\\[([^\\]]*)]").replace(text) { m ->
      val label = m.groupValues[1]
      val key = m.groupValues[2].ifBlank { label }.lowercase()
      val url = refs[key]
      if (url != null) "[$label]($url)" else m.value
    }
  }

  private fun isTableSeparatorRow(trimmed: String): Boolean {
    if (!trimmed.contains("|") && !trimmed.contains("-")) return false
    val parts = splitTableRow(trimmed)
    if (parts.isEmpty()) return false
    return parts.all { cell ->
      val c = cell.trim()
      c.isNotEmpty() && c.matches(Regex("^:?-{2,}:?$"))
    }
  }

  private fun parseTableAlignments(trimmed: String, colCount: Int): List<MdTableAlign> {
    val parts = splitTableRow(trimmed)
    return (0 until colCount).map { idx ->
      val cell = parts.getOrNull(idx)?.trim().orEmpty()
      when {
        cell.startsWith(":") && cell.endsWith(":") -> MdTableAlign.CENTER
        cell.endsWith(":") -> MdTableAlign.RIGHT
        else -> MdTableAlign.LEFT
      }
    }
  }

  private fun splitTableRow(trimmed: String): List<String> {
    val stripped = trimmed.removePrefix("|").removeSuffix("|")
    // Split on unescaped '|'
    val cells = mutableListOf<String>()
    val current = StringBuilder()
    var i = 0
    while (i < stripped.length) {
      if (stripped[i] == '\\' && i + 1 < stripped.length && stripped[i + 1] == '|') {
        current.append('|')
        i += 2
      } else if (stripped[i] == '|') {
        cells.add(current.toString().trim())
        current.clear()
        i++
      } else {
        current.append(stripped[i])
        i++
      }
    }
    cells.add(current.toString().trim())
    return cells
  }
}
