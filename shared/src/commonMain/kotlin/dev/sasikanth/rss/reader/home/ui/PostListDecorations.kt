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

package dev.sasikanth.rss.reader.home.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.sasikanth.rss.reader.ui.AppTheme
import dev.sasikanth.rss.reader.utils.LocalRelativeDateFormatter
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import twine.shared.generated.resources.Res
import twine.shared.generated.resources.postsToday
import twine.shared.generated.resources.postsYesterday

private val FeedColorBarWidth = 3.dp
private val FeedColorBarVerticalInset = 18.dp

internal fun Instant.localDay(): LocalDate = toLocalDateTime(TimeZone.currentSystemDefault()).date

internal fun feedAccentColor(sourceId: String): Color {
  val hue = ((sourceId.hashCode().toLong() and 0xFFFFFFFFL) % 360L).toFloat()
  return Color.hsl(hue = hue, saturation = 0.55f, lightness = 0.58f)
}

internal fun Modifier.feedColorBar(color: Color?, start: Dp): Modifier =
  if (color == null) {
    this
  } else {
    drawBehind {
      val width = FeedColorBarWidth.toPx()
      val inset = FeedColorBarVerticalInset.toPx()
      val barHeight = size.height - inset * 2
      if (barHeight > 0f) {
        drawRoundRect(
          color = color,
          topLeft = Offset(start.toPx(), inset),
          size = Size(width, barHeight),
          cornerRadius = CornerRadius(width / 2f),
        )
      }
    }
  }

@Composable
internal fun PostItemDivider(horizontalPadding: Dp, modifier: Modifier = Modifier) {
  val color = AppTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = horizontalPadding, vertical = 6.dp)
        .height(1.dp)
        .drawBehind { drawRect(color) }
  )
}

@Composable
internal fun PostDayHeader(day: LocalDate, horizontalPadding: Dp, modifier: Modifier = Modifier) {
  val today = remember { Clock.System.now().localDay() }
  val formatter = LocalRelativeDateFormatter.current
  val label =
    when (day) {
      today -> stringResource(Res.string.postsToday)
      today.minus(DatePeriod(days = 1)) -> stringResource(Res.string.postsYesterday)
      else -> remember(day, formatter) { formatter.format(day.atTime(0, 0)) }
    }
  Text(
    text = label,
    style = MaterialTheme.typography.titleSmall,
    fontWeight = FontWeight.SemiBold,
    color = AppTheme.colorScheme.primary,
    modifier =
      modifier.padding(
        start = horizontalPadding,
        end = horizontalPadding,
        top = 16.dp,
        bottom = 4.dp,
      ),
  )
}
