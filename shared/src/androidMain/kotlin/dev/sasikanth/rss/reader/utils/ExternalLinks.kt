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

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build

/**
 * Links that pages hand to the system instead of loading: intent:// links (used by X, Instagram,
 * etc. to open their app), other app schemes, and pages of sites whose app the user has installed.
 */
internal object ExternalLinks {

  // Sites whose links are better opened in their own app when it is installed.
  private val APP_SITES = setOf("x.com", "twitter.com", "t.co", "instagram.com", "threads.net")

  /**
   * Handles a non-web link. Returns the web address to load instead when the app isn't there and
   * the link names one, or null when it was handed to the system (or can't be opened at all).
   */
  fun openAppLink(context: Context, url: String): String? {
    if (url.startsWith("intent:", ignoreCase = true)) {
      val intent =
        try {
          Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
        } catch (e: Exception) {
          return null
        }
      intent.addCategory(Intent.CATEGORY_BROWSABLE)
      intent.component = null
      intent.selector = null
      val fallback = intent.getStringExtra("browser_fallback_url")
      // Links to the Play Store page of an app the user already has open that app instead.
      val storeTarget =
        intent.data?.takeIf { it.host == "play.google.com" }?.getQueryParameter("id")
      if (storeTarget != null) {
        val launch = context.packageManager.getLaunchIntentForPackage(storeTarget)
        if (launch != null && start(context, launch)) return null
      }
      if (start(context, intent)) return null
      return fallback?.takeIf { it.startsWith("http") }
    }
    start(
      context,
      Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE),
    )
    return null
  }

  fun isAppSite(url: String): Boolean {
    val host = Uri.parse(url).host?.lowercase()?.removePrefix("www.")?.removePrefix("mobile.")
    return host != null && host in APP_SITES
  }

  /** Opens a web link in an installed app that claims it (never in a browser). */
  fun openInNativeApp(context: Context, url: String): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
    val intent =
      Intent(Intent.ACTION_VIEW, Uri.parse(url))
        .addCategory(Intent.CATEGORY_BROWSABLE)
        .addFlags(Intent.FLAG_ACTIVITY_REQUIRE_NON_BROWSER)
    return start(context, intent)
  }

  private fun start(context: Context, intent: Intent): Boolean =
    try {
      if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(intent)
      true
    } catch (e: ActivityNotFoundException) {
      false
    } catch (e: SecurityException) {
      false
    }
}
