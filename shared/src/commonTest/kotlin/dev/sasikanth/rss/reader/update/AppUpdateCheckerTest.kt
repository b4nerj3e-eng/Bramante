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

package dev.sasikanth.rss.reader.update

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AppUpdateCheckerTest {

  private fun release(tag: String, assetUrl: String) =
    """{"tag_name":"$tag","html_url":"https://github.com/o/r/releases/tag/$tag","draft":false,
      "assets":[{"name":"notes.txt","browser_download_url":"https://github.com/o/r/notes.txt"},
      {"name":"bramante-$tag.apk","size":1,"browser_download_url":"$assetUrl"}]}"""

  @Test
  fun versionCodeIsTheLastNumberOfTheTag() {
    val update = parseAppUpdate(release("v0.1.104", "https://github.com/o/r/bramante.apk"))

    assertEquals(104, update?.versionCode)
    assertEquals("0.1.104", update?.versionName)
    assertEquals("https://github.com/o/r/bramante.apk", update?.apkUrl)
  }

  @Test
  fun releasesWithoutVersionOrFromElsewhereAreIgnored() {
    assertNull(parseAppUpdate(release("prueba", "https://github.com/o/r/bramante.apk")))
    assertNull(parseAppUpdate(release("v0.1.104", "https://example.com/bramante.apk")))
  }
}
