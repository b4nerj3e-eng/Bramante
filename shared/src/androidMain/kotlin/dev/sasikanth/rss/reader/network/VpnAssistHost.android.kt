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

package dev.sasikanth.rss.reader.network

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import twine.shared.generated.resources.Res
import twine.shared.generated.resources.vpnConnect
import twine.shared.generated.resources.vpnConnectFailed
import twine.shared.generated.resources.vpnConnectMessage
import twine.shared.generated.resources.vpnConnectTitle
import twine.shared.generated.resources.vpnConnected
import twine.shared.generated.resources.vpnDisconnect
import twine.shared.generated.resources.vpnDisconnectMessage
import twine.shared.generated.resources.vpnDisconnectTitle
import twine.shared.generated.resources.vpnLater
import twine.shared.generated.resources.vpnNotNow
import twine.shared.generated.resources.vpnPermissionDenied
import twine.shared.generated.resources.vpnWireGuardMissing

/** Turns WireGuard tunnels on and off through the intents its app accepts from other apps. */
internal object WireGuardControl {
  const val PACKAGE = "com.wireguard.android"
  const val PERMISSION = "com.wireguard.android.permission.CONTROL_TUNNELS"
  private const val ACTION_UP = "com.wireguard.android.action.SET_TUNNEL_UP"
  private const val ACTION_DOWN = "com.wireguard.android.action.SET_TUNNEL_DOWN"

  fun isInstalled(context: Context): Boolean =
    runCatching { context.packageManager.getPackageInfo(PACKAGE, 0) }.isSuccess

  fun hasPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, PERMISSION) == PackageManager.PERMISSION_GRANTED

  fun isVpnActive(context: Context): Boolean {
    val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
    val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
    return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
  }

  fun setTunnel(context: Context, tunnel: String, up: Boolean) {
    val intent =
      Intent(if (up) ACTION_UP else ACTION_DOWN).setPackage(PACKAGE).putExtra("tunnel", tunnel)
    context.sendBroadcast(intent)
  }
}

/**
 * hayahora.futbol publishes the IPs it currently sees blocked by Spanish ISPs, one per line; the
 * file is empty when nothing is blocked. It asks clients not to poll more often than every couple
 * of minutes, so the answer is kept for that long.
 */
internal object HayAhoraFutbol {
  private const val BLOCKED_IPS_URL = "https://hayahora.futbol/estado/blocked-any.txt"
  private const val CACHE_MILLIS = 2 * 60_000L
  private var cached: Set<String>? = null
  private var cachedAt = 0L

  suspend fun blockedIps(): Set<String>? =
    withContext(Dispatchers.IO) {
      val now = SystemClock.elapsedRealtime()
      cached
        ?.takeIf { now - cachedAt < CACHE_MILLIS }
        ?.let {
          return@withContext it
        }
      runCatching {
          val connection = URL(BLOCKED_IPS_URL).openConnection() as HttpURLConnection
          connection.connectTimeout = 5_000
          connection.readTimeout = 5_000
          connection.setRequestProperty("User-Agent", "Bramante RSS reader")
          try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return@runCatching null
            connection.inputStream.bufferedReader().useLines { lines ->
              lines.map { it.trim() }.filter { IP_PATTERN.matches(it) }.toSet()
            }
          } finally {
            connection.disconnect()
          }
        }
        .getOrNull()
        ?.also {
          cached = it
          cachedAt = now
        }
    }

  suspend fun resolve(host: String): List<String> =
    withContext(Dispatchers.IO) {
      runCatching { InetAddress.getAllByName(host).mapNotNull { it.hostAddress } }
        .getOrDefault(emptyList())
    }

  private val IP_PATTERN = Regex("""^[0-9a-fA-F:.]+$""")
}

@Composable
internal actual fun VpnAssistHost() {
  val context = LocalContext.current
  val detector = networkBlockDetector
  val prompt by detector.prompt.collectAsState()
  val coroutineScope = rememberCoroutineScope()

  val connectedMessage = stringResource(Res.string.vpnConnected)
  val connectFailedMessage = stringResource(Res.string.vpnConnectFailed)
  val permissionDeniedMessage = stringResource(Res.string.vpnPermissionDenied)
  val wireGuardMissingMessage = stringResource(Res.string.vpnWireGuardMissing)

  fun connect() {
    connectTunnel(
      context = context,
      scope = coroutineScope,
      tunnel = detector.tunnelName,
      connectedMessage = connectedMessage,
      failedMessage = connectFailedMessage,
    )
  }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        connect()
      } else {
        detector.dismiss()
        Toast.makeText(context, permissionDeniedMessage, Toast.LENGTH_LONG).show()
      }
    }

  LaunchedEffect(detector) {
    detector.isVpnActive = { WireGuardControl.isVpnActive(context) }
    detector.pendingCheck.collect { check ->
      if (check != null) {
        detector.confirm(check, HayAhoraFutbol.blockedIps(), HayAhoraFutbol::resolve)
      }
    }
  }

  LaunchedEffect(detector) {
    while (true) {
      delay(5.minutes)
      if (detector.isConnectedByApp) {
        detector.checkDisconnect(HayAhoraFutbol.blockedIps())
      }
    }
  }

  when (prompt) {
    VpnPrompt.Connect -> {
      AlertDialog(
        onDismissRequest = detector::dismiss,
        title = { Text(stringResource(Res.string.vpnConnectTitle)) },
        text = { Text(stringResource(Res.string.vpnConnectMessage, detector.tunnelName)) },
        confirmButton = {
          TextButton(
            onClick = {
              when {
                !WireGuardControl.isInstalled(context) -> {
                  detector.dismiss()
                  Toast.makeText(context, wireGuardMissingMessage, Toast.LENGTH_LONG).show()
                }
                WireGuardControl.hasPermission(context) -> connect()
                else -> permissionLauncher.launch(WireGuardControl.PERMISSION)
              }
            }
          ) {
            Text(stringResource(Res.string.vpnConnect))
          }
        },
        dismissButton = {
          TextButton(onClick = detector::dismiss) { Text(stringResource(Res.string.vpnNotNow)) }
        },
      )
    }
    VpnPrompt.Disconnect -> {
      AlertDialog(
        onDismissRequest = detector::dismiss,
        title = { Text(stringResource(Res.string.vpnDisconnectTitle)) },
        text = {
          Text(
            stringResource(
              Res.string.vpnDisconnectMessage,
              detector.tunnelName,
              detector.disconnectAfterHours.toString(),
            )
          )
        },
        confirmButton = {
          TextButton(
            onClick = {
              WireGuardControl.setTunnel(context, detector.tunnelName, up = false)
              detector.onDisconnected()
            }
          ) {
            Text(stringResource(Res.string.vpnDisconnect))
          }
        },
        dismissButton = {
          TextButton(onClick = detector::dismiss) { Text(stringResource(Res.string.vpnLater)) }
        },
      )
    }
    null -> Unit
  }
}

private fun connectTunnel(
  context: Context,
  scope: CoroutineScope,
  tunnel: String,
  connectedMessage: String,
  failedMessage: String,
) {
  WireGuardControl.setTunnel(context, tunnel, up = true)
  networkBlockDetector.onConnected()
  scope.launch {
    // WireGuard needs a moment to bring the tunnel up. If it didn't, remote control is probably
    // off in WireGuard's settings or the tunnel name doesn't match.
    repeat(8) {
      delay(1.seconds)
      if (WireGuardControl.isVpnActive(context)) {
        Toast.makeText(context, connectedMessage, Toast.LENGTH_SHORT).show()
        return@launch
      }
    }
    networkBlockDetector.onDisconnected()
    Toast.makeText(context, failedMessage, Toast.LENGTH_LONG).show()
  }
}
