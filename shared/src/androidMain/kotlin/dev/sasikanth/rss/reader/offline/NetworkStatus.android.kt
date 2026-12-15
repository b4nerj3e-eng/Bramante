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
package dev.sasikanth.rss.reader.offline

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import coil3.PlatformContext

private fun PlatformContext.activeNetworkCapabilities(): NetworkCapabilities? {
  val connectivityManager = getSystemService(ConnectivityManager::class.java) ?: return null
  val network = connectivityManager.activeNetwork ?: return null
  return connectivityManager.getNetworkCapabilities(network)
}

internal actual fun PlatformContext.isNetworkAvailable(): Boolean =
  activeNetworkCapabilities()?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

internal actual fun PlatformContext.isOnUnmeteredNetwork(): Boolean {
  val capabilities = activeNetworkCapabilities() ?: return false
  return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
}
