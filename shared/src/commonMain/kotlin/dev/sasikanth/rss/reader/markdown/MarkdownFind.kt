/*
 * Copyright 2026 Sasikanth Miriyampalli
 *
 * Licensed under the GPL, Version 3.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.gnu.org/licenses/gpl-3.0.en.html
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 */

package dev.sasikanth.rss.reader.markdown

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import com.mikepenz.markdown.annotator.AnnotatorSettings
import com.mikepenz.markdown.annotator.buildMarkdownAnnotatedString
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.ast.findChildOfType
import org.intellij.markdown.ast.getTextInNode
import org.intellij.markdown.flavours.gfm.GFMTokenTypes

/**
 * A place in the article where the searched text appears.
 *
 * @param blockIndex index of the top level block, which is an item of the reader's list
 * @param nodeOffset start of the text node (paragraph, heading, cell...) that contains it
 * @param occurrence position among the matches of that same node
 */
@Immutable
internal data class MarkdownFindMatch(val blockIndex: Int, val nodeOffset: Int, val occurrence: Int)

/** Remembers the last jump shown, so scrolling past the current match doesn't pull back to it. */
internal class MarkdownFindScroll {
  var shownStep = 0
}

/** [step] changes on every jump, so asking again for the only match scrolls back to it. */
@Immutable
internal data class MarkdownFindHighlight(
  val query: String,
  val current: MarkdownFindMatch?,
  val step: Int,
  val scroll: MarkdownFindScroll,
)

internal val LocalMarkdownFind = compositionLocalOf<MarkdownFindHighlight?> { null }

private const val FIND_CURRENT_TAG = "bramante_find_current"
private val FindMatchStyle = SpanStyle(color = Color.Black, background = Color(0xFFFFE082))
private val FindCurrentStyle = SpanStyle(color = Color.Black, background = Color(0xFFFF9800))
private val FindScrollMargin = 120.dp

/** Lower case and without accents, one character for each one, so offsets stay the same. */
internal fun foldForFind(text: String): String {
  val folded = StringBuilder(text.length)
  text.forEach { char ->
    folded.append(
      when (val lower = char.lowercaseChar()) {
        'á',
        'à',
        'ä',
        'â',
        'ã',
        'å' -> 'a'
        'é',
        'è',
        'ë',
        'ê' -> 'e'
        'í',
        'ì',
        'ï',
        'î' -> 'i'
        'ó',
        'ò',
        'ö',
        'ô',
        'õ' -> 'o'
        'ú',
        'ù',
        'ü',
        'û' -> 'u'
        'ñ' -> 'n'
        'ç' -> 'c'
        '\u00A0',
        '\n' -> ' '
        '’' -> '\''
        '“',
        '”' -> '"'
        else -> lower
      }
    )
  }
  return folded.toString()
}

/** Start offsets of [query] in [text], ignoring case and accents. */
internal fun findOccurrences(text: String, query: String): List<Int> {
  if (query.isBlank()) return emptyList()
  val foldedText = foldForFind(text)
  val foldedQuery = foldForFind(query)
  val offsets = mutableListOf<Int>()
  var index = foldedText.indexOf(foldedQuery)
  while (index >= 0) {
    offsets += index
    index = foldedText.indexOf(foldedQuery, startIndex = index + foldedQuery.length)
  }
  return offsets
}

/** Finds [query] in the text that the reader shows for each block, in reading order. */
internal fun findInMarkdown(
  content: String,
  blocks: List<ASTNode>,
  query: String,
  annotatorSettings: AnnotatorSettings,
): List<MarkdownFindMatch> {
  if (query.isBlank()) return emptyList()
  val matches = mutableListOf<MarkdownFindMatch>()

  fun addMatches(blockIndex: Int, node: ASTNode, text: String) {
    findOccurrences(text, query).indices.forEach { occurrence ->
      matches += MarkdownFindMatch(blockIndex, node.startOffset, occurrence)
    }
  }

  fun annotatedText(node: ASTNode): String =
    buildAnnotatedString {
        buildMarkdownAnnotatedString(
          content = content,
          node = node,
          annotatorSettings = annotatorSettings,
        )
      }
      .text

  fun visit(blockIndex: Int, node: ASTNode) {
    when (node.type) {
      MarkdownElementTypes.PARAGRAPH,
      GFMTokenTypes.CELL -> addMatches(blockIndex, node, annotatedText(node))
      MarkdownElementTypes.ATX_1,
      MarkdownElementTypes.ATX_2,
      MarkdownElementTypes.ATX_3,
      MarkdownElementTypes.ATX_4,
      MarkdownElementTypes.ATX_5,
      MarkdownElementTypes.ATX_6 -> {
        val title = node.findChildOfType(MarkdownTokenTypes.ATX_CONTENT) ?: node
        addMatches(blockIndex, node, annotatedText(title))
      }
      MarkdownElementTypes.SETEXT_1,
      MarkdownElementTypes.SETEXT_2 -> {
        val title = node.findChildOfType(MarkdownTokenTypes.SETEXT_CONTENT) ?: node
        addMatches(blockIndex, node, annotatedText(title))
      }
      MarkdownElementTypes.CODE_FENCE,
      MarkdownElementTypes.CODE_BLOCK -> addMatches(blockIndex, node, codeText(content, node))
      else -> node.children.forEach { visit(blockIndex, it) }
    }
  }

  blocks.forEachIndexed { index, block -> visit(index, block) }
  return matches
}

private fun codeText(content: String, node: ASTNode): String {
  val language =
    node.findChildOfType(MarkdownTokenTypes.FENCE_LANG)?.getTextInNode(content)?.toString()
  // Videos are written as a code fence, but shown as a player.
  if (language?.trim().equals(TWINE_VIDEO_FENCE_LANGUAGE, ignoreCase = true)) return ""
  return node.children
    .filter {
      it.type == MarkdownTokenTypes.CODE_FENCE_CONTENT || it.type == MarkdownTokenTypes.CODE_LINE
    }
    .joinToString("\n") { it.getTextInNode(content).toString() }
}

/** Marks the matches of the active search in the text of the node that starts at [nodeOffset]. */
@Composable
internal fun AnnotatedString.withFindHighlights(nodeOffset: Int): AnnotatedString {
  val find = LocalMarkdownFind.current
  val query = find?.query
  val current = find?.current?.takeIf { it.nodeOffset == nodeOffset }
  val step = if (current != null) find.step else 0
  val source = this
  return remember(source, query, current, step) {
    if (query == null) source else source.highlightMatches(query, current?.occurrence, step)
  }
}

private fun AnnotatedString.highlightMatches(
  query: String,
  currentOccurrence: Int?,
  step: Int,
): AnnotatedString {
  val source = this
  val offsets = findOccurrences(source.text, query)
  if (offsets.isEmpty()) return source
  return buildAnnotatedString {
    append(source)
    offsets.forEachIndexed { occurrence, start ->
      val end = start + query.length
      val isCurrent = occurrence == currentOccurrence
      addStyle(if (isCurrent) FindCurrentStyle else FindMatchStyle, start, end)
      if (isCurrent) addStringAnnotation(FIND_CURRENT_TAG, step.toString(), start, end)
    }
  }
}

/** [BasicText] that, during a search, scrolls the current match into view when it holds it. */
@Composable
internal fun FindAwareBasicText(
  text: AnnotatedString,
  style: TextStyle,
  color: ColorProducer,
  modifier: Modifier = Modifier,
  inlineContent: Map<String, InlineTextContent> = emptyMap(),
  onTextLayout: ((TextLayoutResult) -> Unit)? = null,
) {
  val current =
    remember(text) { text.getStringAnnotations(FIND_CURRENT_TAG, 0, text.length).firstOrNull() }
  val requester = remember { BringIntoViewRequester() }
  var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
  val find = LocalMarkdownFind.current
  val isFinding = find != null
  val marginPx = with(LocalDensity.current) { FindScrollMargin.toPx() }

  LaunchedEffect(current, layout) {
    val match = current ?: return@LaunchedEffect
    val scroll = find?.scroll ?: return@LaunchedEffect
    val step = match.item.toInt()
    if (step == scroll.shownStep) return@LaunchedEffect
    val result = layout ?: return@LaunchedEffect
    val lastOffset = result.layoutInput.text.length - 1
    if (match.start > lastOffset) return@LaunchedEffect
    val start = result.getBoundingBox(match.start)
    val end = result.getBoundingBox((match.end - 1).coerceIn(match.start, lastOffset))
    requester.bringIntoView(
      Rect(
        left = minOf(start.left, end.left),
        top = start.top - marginPx,
        right = maxOf(start.right, end.right),
        bottom = end.bottom + marginPx,
      )
    )
    scroll.shownStep = step
  }

  BasicText(
    text = text,
    modifier = if (isFinding) modifier.bringIntoViewRequester(requester) else modifier,
    style = style,
    inlineContent = inlineContent,
    onTextLayout =
      if (isFinding || onTextLayout != null) {
        { result ->
          if (isFinding) layout = result
          onTextLayout?.invoke(result)
        }
      } else {
        null
      },
    color = color,
  )
}
