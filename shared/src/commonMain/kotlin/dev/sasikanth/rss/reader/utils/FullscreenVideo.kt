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

package dev.sasikanth.rss.reader.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Whether a web video covers the whole screen. The video belongs to a web view inside the article,
 * so the article must keep its layout underneath while the device is turned: switching panes or
 * moving the web view would end the video.
 */
internal object FullscreenVideo {
  var isShowing by mutableStateOf(false)
}

/** Returns [value], or the last one from before the video while a video is in fullscreen. */
@Composable
internal fun <T> heldDuringFullscreenVideo(value: T): T {
  val held = remember { HeldValue(value) }
  if (!FullscreenVideo.isShowing) held.value = value
  return held.value
}

private class HeldValue<T>(var value: T)
