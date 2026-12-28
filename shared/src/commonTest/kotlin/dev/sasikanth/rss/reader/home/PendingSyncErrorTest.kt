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

package dev.sasikanth.rss.reader.home

import dev.sasikanth.rss.reader.data.sync.SyncState
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlinx.coroutines.CancellationException

class PendingSyncErrorTest {

  private val error = RuntimeException("boom")

  @Test
  fun failedSyncIsPending() {
    assertSame(error, pendingSyncError(SyncState.Error(error), current = null))
  }

  @Test
  fun cancelledSyncIsNotAFailure() {
    assertNull(pendingSyncError(SyncState.Error(CancellationException("stop")), current = null))
  }

  @Test
  fun newOrFinishedSyncClearsTheError() {
    assertNull(pendingSyncError(SyncState.InProgress(0f), current = error))
    assertNull(pendingSyncError(SyncState.Complete, current = error))
  }

  @Test
  fun idleKeepsTheError() {
    assertSame(error, pendingSyncError(SyncState.Idle, current = error))
  }
}
