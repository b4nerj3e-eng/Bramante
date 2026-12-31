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

package dev.sasikanth.rss.reader.feedhealth.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.sasikanth.rss.reader.core.model.local.FeedHealthItem
import dev.sasikanth.rss.reader.core.model.local.FeedHealthStatus
import org.jetbrains.compose.resources.stringResource
import twine.shared.generated.resources.Res
import twine.shared.generated.resources.feedAlertDismiss
import twine.shared.generated.resources.feedAlertFailing
import twine.shared.generated.resources.feedAlertInactive
import twine.shared.generated.resources.feedAlertMore
import twine.shared.generated.resources.feedAlertOpen
import twine.shared.generated.resources.feedAlertTitle

private const val MAX_FEEDS_PER_REASON = 5

/** Tells which feeds have stopped publishing or can't be updated. */
@Composable
internal fun FeedAlertDialog(
  feeds: List<FeedHealthItem>,
  onOpenFeedHealth: () -> Unit,
  onDismiss: () -> Unit,
) {
  val (inactive, failing) = feeds.partition { it.status == FeedHealthStatus.Inactive }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(Res.string.feedAlertTitle)) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        FeedNames(reason = stringResource(Res.string.feedAlertInactive), feeds = inactive)
        FeedNames(reason = stringResource(Res.string.feedAlertFailing), feeds = failing)
      }
    },
    confirmButton = {
      TextButton(onClick = onOpenFeedHealth) { Text(stringResource(Res.string.feedAlertOpen)) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(Res.string.feedAlertDismiss)) }
    },
  )
}

@Composable
private fun FeedNames(reason: String, feeds: List<FeedHealthItem>) {
  if (feeds.isEmpty()) return
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(text = reason, style = MaterialTheme.typography.titleSmall)
    feeds.take(MAX_FEEDS_PER_REASON).forEach { feed -> Text("• ${feed.name}") }
    if (feeds.size > MAX_FEEDS_PER_REASON) {
      Text(stringResource(Res.string.feedAlertMore, feeds.size - MAX_FEEDS_PER_REASON))
    }
  }
}
