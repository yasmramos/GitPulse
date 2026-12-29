package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.ui.theme.GithubAmber
import com.example.ui.theme.GithubGreenLight
import com.example.ui.theme.GithubPurple
import com.example.ui.theme.GithubRed
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MarkdownView(
  content: String,
  modifier: Modifier = Modifier,
  repoOwner: String? = null,
  repoName: String? = null,
  branch: String = "HEAD"
) {
  val context = LocalContext.current
  val blocks = remember(content) { MarkdownParser.parse(content) }
  val codeBg = MaterialTheme.colorScheme.surfaceVariant
  val codeColor = MaterialTheme.colorScheme.primary
  val linkColor = MaterialTheme.colorScheme.primary
  val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    blocks.forEach { block ->
      when (block) {
        is MdBlock.Heading -> {
          val style = when (block.level) {
            1 -> MaterialTheme.typography.headlineSmall
            2 -> MaterialTheme.typography.titleLarge
            3 -> MaterialTheme.typography.titleMedium
            4 -> MaterialTheme.typography.titleSmall
            else -> MaterialTheme.typography.bodyLarge
          }
          Spacer(modifier = Modifier.height(if (block.level <= 2) 4.dp else 2.dp))
          Text(
            text = buildInlineMarkdown(block.text, codeBg, codeColor, linkColor, mutedColor),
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
            text = buildInlineMarkdown(block.text, codeBg, codeColor, linkColor, mutedColor),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
          )
        }

        is MdBlock.ListItem -> {
          val indent = (block.depth * 14 + 4).dp
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = indent),
            verticalAlignment = Alignment.Top
          ) {
            when {
              block.checked != null -> {
                Icon(
                  imageVector = if (block.checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                  contentDescription = if (block.checked) "Completado" else "Pendiente",
                  tint = if (block.checked) GithubGreenLight else mutedColor,
                  modifier = Modifier
                    .padding(top = 2.dp)
                    .size(16.dp)
                )
              }
              block.orderedIndex != null -> {
                Text(
                  text = "${block.orderedIndex}.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = linkColor,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.widthIn(min = 20.dp)
                )
              }
              else -> {
                Text(
                  text = if (block.depth % 2 == 0) "•" else "◦",
                  style = MaterialTheme.typography.bodyMedium,
                  color = linkColor,
                  fontWeight = FontWeight.Bold
                )
              }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = buildInlineMarkdown(block.text, codeBg, codeColor, linkColor, mutedColor),
              style = MaterialTheme.typography.bodyMedium.copy(
                textDecoration = if (block.checked == true) TextDecoration.LineThrough else TextDecoration.None
              ),
              color = if (block.checked == true) mutedColor else MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f)
            )
          }
        }

        is MdBlock.Quote -> {
          val accentColor = when (block.alertType) {
            MdAlertType.NOTE -> linkColor
            MdAlertType.TIP -> GithubGreenLight
            MdAlertType.IMPORTANT -> GithubPurple
            MdAlertType.WARNING -> GithubAmber
            MdAlertType.CAUTION -> GithubRed
            null -> MaterialTheme.colorScheme.outline
          }
          Surface(
            modifier = Modifier.fillMaxWidth(),
            color = if (block.alertType != null) accentColor.copy(alpha = 0.08f) else codeBg.copy(alpha = 0.5f),
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
          ) {
            Row(modifier = Modifier.height(IntrinsicSize.Min)) {
              Box(
                modifier = Modifier
                  .width(4.dp)
                  .fillMaxHeight()
                  .background(accentColor)
              )
              Column(
                modifier = Modifier
                  .weight(1f)
                  .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                block.alertType?.let { alert ->
                  val icon = when (alert) {
                    MdAlertType.NOTE -> Icons.Default.Info
                    MdAlertType.TIP -> Icons.Default.Lightbulb
                    MdAlertType.IMPORTANT -> Icons.Default.ErrorOutline
                    MdAlertType.WARNING -> Icons.Default.Warning
                    MdAlertType.CAUTION -> Icons.Default.Warning
                  }
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                    Text(
                      text = alert.label,
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.Bold,
                      color = accentColor
                    )
                  }
                }
                block.lines.forEach { qLine ->
                  if (qLine.isNotBlank()) {
                    Text(
                      text = buildInlineMarkdown(qLine, codeBg, codeColor, linkColor, mutedColor),
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                }
              }
            }
          }
        }

        is MdBlock.CodeBlock -> {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            color = codeBg,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
          ) {
            Column(modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f))
                  .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Text(
                  text = block.language.ifBlank { "code" }.uppercase(),
                  fontFamily = JetBrainsMonoFontFamily,
                  style = MaterialTheme.typography.labelSmall,
                  color = mutedColor
                )
                IconButton(
                  onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(ClipData.newPlainText("Code", block.code))
                    Toast.makeText(context, "Código copiado", Toast.LENGTH_SHORT).show()
                  }
                ) {
                  Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = stringResource(R.string.copy_code),
                    tint = mutedColor,
                    modifier = Modifier.size(16.dp)
                  )
                }
              }
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
              Text(
                text = block.code,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState())
                  .padding(12.dp)
              )
            }
          }
        }

        is MdBlock.Table -> {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            color = MaterialTheme.colorScheme.surface
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
            ) {
              // Header row
              Row(
                modifier = Modifier.background(codeBg)
              ) {
                block.headers.forEachIndexed { idx, headerText ->
                  val align = when (block.alignments.getOrNull(idx)) {
                    MdTableAlign.CENTER -> TextAlign.Center
                    MdTableAlign.RIGHT -> TextAlign.End
                    else -> TextAlign.Start
                  }
                  Text(
                    text = buildInlineMarkdown(headerText, codeBg, codeColor, linkColor, mutedColor),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = align,
                    modifier = Modifier
                      .widthIn(min = 96.dp, max = 220.dp)
                      .padding(horizontal = 12.dp, vertical = 9.dp)
                  )
                }
              }
              HorizontalDivider(color = MaterialTheme.colorScheme.outline)
              block.rows.forEachIndexed { rowIdx, row ->
                Row(
                  modifier = Modifier.background(
                    if (rowIdx % 2 == 1) codeBg.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface
                  )
                ) {
                  row.forEachIndexed { colIdx, cell ->
                    val align = when (block.alignments.getOrNull(colIdx)) {
                      MdTableAlign.CENTER -> TextAlign.Center
                      MdTableAlign.RIGHT -> TextAlign.End
                      else -> TextAlign.Start
                    }
                    Text(
                      text = buildInlineMarkdown(cell, codeBg, codeColor, linkColor, mutedColor),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurface,
                      textAlign = align,
                      modifier = Modifier
                        .widthIn(min = 96.dp, max = 220.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                  }
                }
                if (rowIdx < block.rows.lastIndex) {
                  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
              }
            }
          }
        }

        is MdBlock.BadgeRow -> {
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            block.badges.forEach { badge ->
              val label = badge.alt.ifBlank { "Badge" }
              Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = if (!badge.linkUrl.isNullOrBlank()) {
                  Modifier
                    .minimumInteractiveComponentSize()
                    .clip(MaterialTheme.shapes.small)
                    .clickable {
                      runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(badge.linkUrl)))
                      }
                    }
                } else {
                  Modifier
                }
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Icon(
                    imageVector = Icons.Default.Verified,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(13.dp)
                  )
                  Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                  )
                }
              }
            }
          }
        }

        is MdBlock.ImageBlock -> {
          val resolvedUrl = remember(block.url, repoOwner, repoName, branch) {
            MarkdownParser.resolveRepoImageUrl(block.url, repoOwner, repoName, branch)
          }
          val openTarget = block.linkUrl ?: resolvedUrl
          val clickableModifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.small)
            .clickable {
              runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(openTarget)))
              }
            }

          if (MarkdownParser.isLikelyBadge(block)) {
            Surface(
              shape = MaterialTheme.shapes.small,
              color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = clickableModifier
            ) {
              Text(
                text = block.alt.ifBlank { "Insignia" },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
              )
            }
          } else {
            Surface(
              modifier = Modifier.fillMaxWidth().then(clickableModifier),
              shape = MaterialTheme.shapes.small,
              color = codeBg.copy(alpha = 0.35f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
              SubcomposeAsyncImage(
                model = resolvedUrl,
                contentDescription = block.alt.ifBlank { "Imagen de Markdown" },
                contentScale = ContentScale.Fit,
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 60.dp, max = 280.dp),
                error = {
                  Text(
                    text = block.alt.ifBlank { resolvedUrl },
                    style = MaterialTheme.typography.labelSmall,
                    color = mutedColor,
                    modifier = Modifier.padding(12.dp)
                  )
                }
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
