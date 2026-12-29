package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFontFamily

private sealed interface MdBlock {
  data class Heading(val level: Int, val text: String) : MdBlock
  data class Paragraph(val text: String) : MdBlock
  data class Bullet(val text: String) : MdBlock
  data class Quote(val text: String) : MdBlock
  data class CodeBlock(val language: String, val code: String) : MdBlock
  data object Divider : MdBlock
}

private fun parseMarkdownBlocks(raw: String): List<MdBlock> {
  val blocks = mutableListOf<MdBlock>()
  val lines = raw.lines()
  var i = 0
  val paragraphBuffer = mutableListOf<String>()

  fun flushParagraph() {
    if (paragraphBuffer.isNotEmpty()) {
      blocks.add(MdBlock.Paragraph(paragraphBuffer.joinToString(" ").trim()))
      paragraphBuffer.clear()
    }
  }

  while (i < lines.size) {
    val line = lines[i]
    val trimmed = line.trim()

    if (trimmed.startsWith("```")) {
      flushParagraph()
      val lang = trimmed.removePrefix("```").trim()
      val codeLines = mutableListOf<String>()
      i++
      while (i < lines.size && !lines[i].trim().startsWith("```")) {
        codeLines.add(lines[i])
        i++
      }
      blocks.add(MdBlock.CodeBlock(lang, codeLines.joinToString("\n")))
      i++
      continue
    }

    when {
      trimmed.isEmpty() -> flushParagraph()
      trimmed.matches(Regex("^[-*_]{3,}$")) -> {
        flushParagraph()
        blocks.add(MdBlock.Divider)
      }
      trimmed.startsWith("#") -> {
        flushParagraph()
        val level = trimmed.takeWhile { it == '#' }.length.coerceIn(1, 4)
        val text = trimmed.drop(level).trim()
        if (text.isNotEmpty()) blocks.add(MdBlock.Heading(level, text))
      }
      trimmed.startsWith(">") -> {
        flushParagraph()
        blocks.add(MdBlock.Quote(trimmed.removePrefix(">").trim()))
      }
      trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("+ ") -> {
        flushParagraph()
        blocks.add(MdBlock.Bullet(trimmed.drop(2).trim()))
      }
      else -> {
        paragraphBuffer.add(trimmed)
      }
    }
    i++
  }
  flushParagraph()
  return blocks
}

@Composable
fun MarkdownView(
  content: String,
  modifier: Modifier = Modifier
) {
  val blocks = remember(content) { parseMarkdownBlocks(content) }
  val codeBg = MaterialTheme.colorScheme.surfaceVariant
  val codeColor = MaterialTheme.colorScheme.primary

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    blocks.forEach { block ->
      when (block) {
        is MdBlock.Heading -> {
          val style = when (block.level) {
            1 -> MaterialTheme.typography.headlineSmall
            2 -> MaterialTheme.typography.titleLarge
            3 -> MaterialTheme.typography.titleMedium
            else -> MaterialTheme.typography.titleSmall
          }
          Spacer(modifier = Modifier.height(if (block.level <= 2) 6.dp else 2.dp))
          Text(
            text = formatInlineMarkdown(block.text, codeBg, codeColor),
            style = style,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
          )
          if (block.level <= 2) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          }
        }
        is MdBlock.Paragraph -> {
          Text(
            text = formatInlineMarkdown(block.text, codeBg, codeColor),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
          )
        }
        is MdBlock.Bullet -> {
          Row(modifier = Modifier.fillMaxWidth().padding(start = 6.dp)) {
            Text(
              text = "•",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = formatInlineMarkdown(block.text, codeBg, codeColor),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f)
            )
          }
        }
        is MdBlock.Quote -> {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
          ) {
            Text(
              text = formatInlineMarkdown(block.text, codeBg, codeColor),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
          }
        }
        is MdBlock.CodeBlock -> {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
          ) {
            Column(modifier = Modifier.padding(12.dp)) {
              if (block.language.isNotBlank()) {
                Text(
                  text = block.language.uppercase(),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
              }
              Text(
                text = block.code,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.horizontalScroll(rememberScrollState())
              )
            }
          }
        }
        MdBlock.Divider -> {
          HorizontalDivider(
            modifier = Modifier.padding(vertical = 4.dp),
            color = MaterialTheme.colorScheme.outline
          )
        }
      }
    }
  }
}

private fun formatInlineMarkdown(
  text: String,
  codeBg: androidx.compose.ui.graphics.Color,
  codeColor: androidx.compose.ui.graphics.Color
): AnnotatedString {
  // Clean markdown image/link syntax cleanly: [label](url) -> label
  val normalized = text
    .replace(Regex("!\\[([^\\]]*)]\\([^)]+\\)"), "")
    .replace(Regex("\\[([^\\]]+)]\\([^)]+\\)"), "$1")

  return buildAnnotatedString {
    var i = 0
    while (i < normalized.length) {
      when {
        normalized.startsWith("**", i) -> {
          val end = normalized.indexOf("**", i + 2)
          if (end != -1) {
            pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
            append(normalized.substring(i + 2, end))
            pop()
            i = end + 2
          } else {
            append(normalized[i])
            i++
          }
        }
        normalized[i] == '`' -> {
          val end = normalized.indexOf('`', i + 1)
          if (end != -1) {
            pushStyle(
              SpanStyle(
                fontFamily = JetBrainsMonoFontFamily,
                background = codeBg,
                color = codeColor
              )
            )
            append(" ${normalized.substring(i + 1, end)} ")
            pop()
            i = end + 1
          } else {
            append(normalized[i])
            i++
          }
        }
        else -> {
          append(normalized[i])
          i++
        }
      }
    }
  }
}
