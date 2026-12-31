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

package dev.sasikanth.rss.reader.reader.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sasikanth.rss.reader.components.CircularIconButton
import dev.sasikanth.rss.reader.resources.icons.ArrowDown
import dev.sasikanth.rss.reader.resources.icons.ArrowUp
import dev.sasikanth.rss.reader.resources.icons.Close
import dev.sasikanth.rss.reader.resources.icons.TwineIcons
import dev.sasikanth.rss.reader.ui.AppTheme
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import org.jetbrains.compose.resources.stringResource
import twine.shared.generated.resources.Res
import twine.shared.generated.resources.buttonClose
import twine.shared.generated.resources.readerFind
import twine.shared.generated.resources.readerFindNext
import twine.shared.generated.resources.readerFindPrevious

/**
 * Search inside the article on screen. The page being shown, either the article or its web view,
 * looks for [query], reports what it finds and follows [steps].
 */
@Stable
internal class ReaderFindState {
  var isActive by mutableStateOf(false)
    private set

  var query by mutableStateOf("")

  var matchCount by mutableIntStateOf(0)
    private set

  /** Index of the match being shown, or -1 when there are none. */
  var currentMatch by mutableIntStateOf(-1)
    private set

  private val _steps = MutableSharedFlow<Boolean>(extraBufferCapacity = 8)

  /** Jumps to another match: true for the next one, false for the previous one. */
  val steps: SharedFlow<Boolean> = _steps

  fun open() {
    isActive = true
  }

  fun close() {
    isActive = false
    query = ""
    onResults(matchCount = 0, currentMatch = -1)
  }

  fun step(forward: Boolean) {
    _steps.tryEmit(forward)
  }

  fun onResults(matchCount: Int, currentMatch: Int) {
    this.matchCount = matchCount
    this.currentMatch = currentMatch
  }
}

internal val LocalReaderFind = staticCompositionLocalOf<ReaderFindState?> { null }

internal const val READER_FIND_DEBOUNCE_MILLIS = 200L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReaderFindBar(
  state: ReaderFindState,
  buttonBackground: Color,
  modifier: Modifier = Modifier,
) {
  val colorScheme = AppTheme.colorScheme
  val focusRequester = remember { FocusRequester() }
  val keyboardController = LocalSoftwareKeyboardController.current
  LaunchedEffect(focusRequester) { focusRequester.requestFocus() }

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .windowInsetsPadding(TopAppBarDefaults.windowInsets)
        .height(56.dp)
        .padding(horizontal = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      modifier =
        Modifier.weight(1f)
          .heightIn(min = 40.dp)
          .clip(RoundedCornerShape(50))
          .background(colorScheme.surfaceContainerHigh)
          .padding(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      BasicTextField(
        value = state.query,
        onValueChange = { state.query = it },
        modifier = Modifier.weight(1f).focusRequester(focusRequester),
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colorScheme.onSurface),
        cursorBrush = SolidColor(colorScheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
        decorationBox = { textField ->
          Box(contentAlignment = Alignment.CenterStart) {
            if (state.query.isEmpty()) {
              Text(
                text = stringResource(Res.string.readerFind),
                style = MaterialTheme.typography.bodyLarge,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            textField()
          }
        },
      )

      if (state.query.isNotBlank()) {
        Text(
          text = "${state.currentMatch + 1}/${state.matchCount}",
          style = MaterialTheme.typography.labelMedium,
          color = colorScheme.onSurfaceVariant,
          maxLines = 1,
        )
      }
    }

    CircularIconButton(
      backgroundColor = buttonBackground,
      icon = TwineIcons.ArrowUp,
      label = stringResource(Res.string.readerFindPrevious),
      enabled = state.matchCount > 0,
      onClick = { state.step(forward = false) },
    )
    CircularIconButton(
      backgroundColor = buttonBackground,
      icon = TwineIcons.ArrowDown,
      label = stringResource(Res.string.readerFindNext),
      enabled = state.matchCount > 0,
      onClick = { state.step(forward = true) },
    )
    CircularIconButton(
      backgroundColor = buttonBackground,
      icon = TwineIcons.Close,
      label = stringResource(Res.string.buttonClose),
      onClick = state::close,
    )
  }
}
