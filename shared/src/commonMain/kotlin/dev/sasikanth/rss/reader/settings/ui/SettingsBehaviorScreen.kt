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
package dev.sasikanth.rss.reader.settings.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import dev.sasikanth.rss.reader.app.AppInfo
import dev.sasikanth.rss.reader.app.AppPlatform
import dev.sasikanth.rss.reader.components.SimpleTopAppBar
import dev.sasikanth.rss.reader.components.SubHeader
import dev.sasikanth.rss.reader.core.model.local.Source
import dev.sasikanth.rss.reader.data.backup.SettingsBackupResult
import dev.sasikanth.rss.reader.data.repository.BrowserType
import dev.sasikanth.rss.reader.resources.icons.Platform
import dev.sasikanth.rss.reader.resources.icons.platform
import dev.sasikanth.rss.reader.settings.SettingsEvent
import dev.sasikanth.rss.reader.settings.SettingsState
import dev.sasikanth.rss.reader.settings.SettingsViewModel
import dev.sasikanth.rss.reader.settings.ui.items.AudioMarkAsReadThresholdSettingItem
import dev.sasikanth.rss.reader.settings.ui.items.BlockedWordsSettingItem
import dev.sasikanth.rss.reader.settings.ui.items.DefaultSourceSelectionSheet
import dev.sasikanth.rss.reader.settings.ui.items.DefaultSourceSettingItem
import dev.sasikanth.rss.reader.settings.ui.items.MarkAsReadOnSettingItem
import dev.sasikanth.rss.reader.settings.ui.items.OpmlFeedSelectionSheet
import dev.sasikanth.rss.reader.settings.ui.items.PostsDeletionPeriodSettingItem
import dev.sasikanth.rss.reader.settings.ui.items.SettingItem
import dev.sasikanth.rss.reader.ui.AppTheme
import dev.sasikanth.rss.reader.ui.FloatingEnterEffectSpec
import dev.sasikanth.rss.reader.ui.FloatingExitEffectSpec
import dev.sasikanth.rss.reader.ui.edgeToEdgeBottomFade
import dev.sasikanth.rss.reader.ui.floatingSpatialSpring
import dev.sasikanth.rss.reader.utils.formatRelativeTime
import dev.sasikanth.rss.reader.utils.restrictContentWidth
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import twine.shared.generated.resources.Res
import twine.shared.generated.resources.buttonCancel
import twine.shared.generated.resources.buttonSave
import twine.shared.generated.resources.settingsAlwaysFetchSourceArticleSubtitle
import twine.shared.generated.resources.settingsAlwaysFetchSourceArticleTitle
import twine.shared.generated.resources.settingsAutoBackupSubtitle
import twine.shared.generated.resources.settingsAutoBackupSubtitleLast
import twine.shared.generated.resources.settingsAutoBackupTitle
import twine.shared.generated.resources.settingsBackupExportSubtitle
import twine.shared.generated.resources.settingsBackupExportTitle
import twine.shared.generated.resources.settingsBackupExported
import twine.shared.generated.resources.settingsBackupFailed
import twine.shared.generated.resources.settingsBackupImportSubtitle
import twine.shared.generated.resources.settingsBackupImportTitle
import twine.shared.generated.resources.settingsBackupImported
import twine.shared.generated.resources.settingsBrowserTypeSubtitle
import twine.shared.generated.resources.settingsBrowserTypeTitle
import twine.shared.generated.resources.settingsConfirmMarkAllAsReadSubtitle
import twine.shared.generated.resources.settingsConfirmMarkAllAsReadTitle
import twine.shared.generated.resources.settingsDoubleTapWebViewSubtitle
import twine.shared.generated.resources.settingsDoubleTapWebViewTitle
import twine.shared.generated.resources.settingsFeaturesAndBehaviors
import twine.shared.generated.resources.settingsFeedWatchSubtitle
import twine.shared.generated.resources.settingsFeedWatchTitle
import twine.shared.generated.resources.settingsFreeFeedLimitReached
import twine.shared.generated.resources.settingsFullWidthImagesSubtitle
import twine.shared.generated.resources.settingsFullWidthImagesTitle
import twine.shared.generated.resources.settingsHeaderBehaviour
import twine.shared.generated.resources.settingsHeaderGesturesAndMedia
import twine.shared.generated.resources.settingsHeaderOffline
import twine.shared.generated.resources.settingsHeaderReadingAndBrowsing
import twine.shared.generated.resources.settingsHeaderSettingsBackup
import twine.shared.generated.resources.settingsHeaderVpn
import twine.shared.generated.resources.settingsImageCacheClear
import twine.shared.generated.resources.settingsImageCacheSubtitle
import twine.shared.generated.resources.settingsImageCacheTitle
import twine.shared.generated.resources.settingsInlineVideosSubtitle
import twine.shared.generated.resources.settingsInlineVideosTitle
import twine.shared.generated.resources.settingsOfflineImagesSubtitle
import twine.shared.generated.resources.settingsOfflineImagesTitle
import twine.shared.generated.resources.settingsOfflineWifiOnlySubtitle
import twine.shared.generated.resources.settingsOfflineWifiOnlyTitle
import twine.shared.generated.resources.settingsShowReaderViewSubtitle
import twine.shared.generated.resources.settingsShowReaderViewTitle
import twine.shared.generated.resources.settingsUpgradeToPremium
import twine.shared.generated.resources.settingsVpnAssistSubtitle
import twine.shared.generated.resources.settingsVpnAssistTitle
import twine.shared.generated.resources.settingsVpnDisconnectSubtitle
import twine.shared.generated.resources.settingsVpnDisconnectTitle
import twine.shared.generated.resources.settingsVpnTunnelChange
import twine.shared.generated.resources.settingsVpnTunnelEmpty
import twine.shared.generated.resources.settingsVpnTunnelTitle

@Composable
internal fun SettingsBehaviorScreen(
  viewModel: SettingsViewModel,
  goBack: () -> Unit,
  openBlockedWords: () -> Unit,
  modifier: Modifier = Modifier,
  showNavigationIcon: Boolean = true,
) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }
  val freeFeedLimitReachedString = stringResource(Res.string.settingsFreeFeedLimitReached)
  val upgradeToPremiumString = stringResource(Res.string.settingsUpgradeToPremium)

  LaunchedEffect(state.showFreeFeedLimitWarning) {
    if (state.showFreeFeedLimitWarning) {
      launch {
        delay(2.seconds)
        viewModel.dispatch(SettingsEvent.MarkFreeFeedLimitWarningAsDone)
      }

      snackbarHostState.showSnackbar(
        message = freeFeedLimitReachedString,
        actionLabel = upgradeToPremiumString,
      )
    }
  }

  SettingsBehaviorContent(
    state = state,
    sources = { viewModel.sources },
    dispatch = viewModel::dispatch,
    snackbarHostState = snackbarHostState,
    goBack = goBack,
    openBlockedWords = openBlockedWords,
    modifier = modifier,
    showNavigationIcon = showNavigationIcon,
  )
}

@Composable
private fun SettingsBehaviorContent(
  state: SettingsState,
  sources: () -> Flow<PagingData<Source>>,
  dispatch: (SettingsEvent) -> Unit,
  snackbarHostState: SnackbarHostState,
  goBack: () -> Unit,
  openBlockedWords: () -> Unit,
  modifier: Modifier = Modifier,
  showNavigationIcon: Boolean = true,
) {
  val layoutDirection = LocalLayoutDirection.current
  var showDefaultSourcePicker by remember { mutableStateOf(false) }
  val sourceFlow = remember(sources) { sources() }
  val defaultSources = sourceFlow.collectAsLazyPagingItems()
  val defaultSourceListState = rememberLazyListState()
  val listState = rememberLazyListState()

  Scaffold(
    modifier = modifier,
    topBar = {
      SimpleTopAppBar(
        title = stringResource(Res.string.settingsFeaturesAndBehaviors),
        onBackClick = goBack,
        showNavigationIcon = showNavigationIcon,
      )
    },
    snackbarHost = {
      SnackbarHost(hostState = snackbarHostState) { snackbarData ->
        Snackbar(
          modifier = Modifier.padding(12.dp),
          content = {
            Text(
              text = snackbarData.visuals.message,
              maxLines = 4,
              overflow = TextOverflow.Ellipsis,
            )
          },
          action = {
            snackbarData.visuals.actionLabel?.let { actionLabel ->
              TextButton(
                onClick = { snackbarHostState.currentSnackbarData?.performAction() },
                colors =
                  ButtonDefaults.textButtonColors(contentColor = AppTheme.colorScheme.primary),
                shape = MaterialTheme.shapes.medium,
              ) {
                Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
              }
            }
          },
          containerColor = AppTheme.colorScheme.inverseSurface,
          contentColor = AppTheme.colorScheme.inverseOnSurface,
        )
      }
    },
    containerColor = Color.Transparent,
    contentColor = Color.Unspecified,
    content = { padding ->
      if (state.opmlFeedsToSelect != null) {
        OpmlFeedSelectionSheet(
          feeds = state.opmlFeedsToSelect,
          selectionLimit = state.opmlFeedSelectionLimit,
          onFeedsSelected = { dispatch(SettingsEvent.OnOpmlFeedsSelected(it)) },
          onDismiss = { dispatch(SettingsEvent.ClearOpmlFeedsToSelect) },
        )
      }

      if (showDefaultSourcePicker) {
        DefaultSourceSelectionSheet(
          sources = sourceFlow,
          defaultSources = defaultSources,
          listState = defaultSourceListState,
          selectedSourceId = state.defaultSource?.id,
          onSourceSelected = { dispatch(SettingsEvent.OnDefaultSourceChanged(it)) },
          onDismiss = { showDefaultSourcePicker = false },
        )
      }

      LazyColumn(
        state = listState,
        modifier =
          Modifier.restrictContentWidth()
            .padding(top = padding.calculateTopPadding())
            .edgeToEdgeBottomFade(scrollableState = listState),
        contentPadding =
          PaddingValues(
            start = padding.calculateStartPadding(layoutDirection),
            top = 8.dp,
            end = padding.calculateEndPadding(layoutDirection),
            bottom = padding.calculateBottomPadding() + 80.dp,
          ),
      ) {
        item { SubHeader(text = stringResource(Res.string.settingsHeaderReadingAndBrowsing)) }

        item {
          SettingsSwitchItem(
            title = stringResource(Res.string.settingsShowReaderViewTitle),
            subtitle = stringResource(Res.string.settingsShowReaderViewSubtitle),
            checked = state.showReaderView,
            onValueChanged = { newValue -> dispatch(SettingsEvent.ToggleShowReaderView(newValue)) },
          )
        }

        item {
          AnimatedVisibility(
            visible = state.showReaderView,
            enter =
              fadeIn(animationSpec = FloatingEnterEffectSpec) +
                expandVertically(animationSpec = floatingSpatialSpring()),
            exit =
              fadeOut(animationSpec = FloatingExitEffectSpec) +
                shrinkVertically(animationSpec = floatingSpatialSpring()),
          ) {
            SettingsSwitchItem(
              title = stringResource(Res.string.settingsAlwaysFetchSourceArticleTitle),
              subtitle = stringResource(Res.string.settingsAlwaysFetchSourceArticleSubtitle),
              checked = state.alwaysFetchSourceArticle,
              onValueChanged = { newValue ->
                dispatch(SettingsEvent.ToggleAlwaysFetchSourceArticle(newValue))
              },
            )
          }
        }

        if (platform !is Platform.Desktop) {
          item {
            SettingsSwitchItem(
              title = stringResource(Res.string.settingsBrowserTypeTitle),
              subtitle = stringResource(Res.string.settingsBrowserTypeSubtitle),
              checked = state.browserType == BrowserType.InApp,
              onValueChanged = { useInAppBrowser ->
                val newBrowserType =
                  if (useInAppBrowser) {
                    BrowserType.InApp
                  } else {
                    BrowserType.Default
                  }
                dispatch(SettingsEvent.UpdateBrowserType(newBrowserType))
              },
            )
          }
        }

        item { SubHeader(text = stringResource(Res.string.settingsHeaderGesturesAndMedia)) }

        item {
          SettingsSwitchItem(
            title = stringResource(Res.string.settingsDoubleTapWebViewTitle),
            subtitle = stringResource(Res.string.settingsDoubleTapWebViewSubtitle),
            checked = state.doubleTapWebView,
            onValueChanged = { newValue ->
              dispatch(SettingsEvent.ToggleDoubleTapWebView(newValue))
            },
          )
        }

        item {
          SettingsSwitchItem(
            title = stringResource(Res.string.settingsFullWidthImagesTitle),
            subtitle = stringResource(Res.string.settingsFullWidthImagesSubtitle),
            checked = state.fullWidthImages,
            onValueChanged = { newValue -> dispatch(SettingsEvent.ToggleFullWidthImages(newValue)) },
          )
        }

        item {
          SettingsSwitchItem(
            title = stringResource(Res.string.settingsInlineVideosTitle),
            subtitle = stringResource(Res.string.settingsInlineVideosSubtitle),
            checked = state.inlineVideos,
            onValueChanged = { newValue -> dispatch(SettingsEvent.ToggleInlineVideos(newValue)) },
          )
        }

        item { SubHeader(text = stringResource(Res.string.settingsHeaderVpn)) }

        item {
          SettingsSwitchItem(
            title = stringResource(Res.string.settingsVpnAssistTitle),
            subtitle = stringResource(Res.string.settingsVpnAssistSubtitle),
            checked = state.vpnAssist,
            onValueChanged = { newValue -> dispatch(SettingsEvent.ToggleVpnAssist(newValue)) },
          )
        }

        if (state.vpnAssist) {
          item {
            var showTunnelDialog by remember { mutableStateOf(false) }
            SettingItem(
              title = stringResource(Res.string.settingsVpnTunnelTitle),
              subtitle =
                state.vpnTunnel.ifBlank { stringResource(Res.string.settingsVpnTunnelEmpty) },
              action = {
                TextButton(onClick = { showTunnelDialog = true }) {
                  Text(stringResource(Res.string.settingsVpnTunnelChange))
                }
              },
              onClick = { showTunnelDialog = true },
            )
            if (showTunnelDialog) {
              VpnTunnelDialog(
                initialName = state.vpnTunnel,
                onDismiss = { showTunnelDialog = false },
                onSave = { name ->
                  dispatch(SettingsEvent.UpdateVpnTunnel(name))
                  showTunnelDialog = false
                },
              )
            }
          }

          item {
            val nextHours = state.vpnDisconnectHours % 4 + 1
            SettingItem(
              title = stringResource(Res.string.settingsVpnDisconnectTitle),
              subtitle =
                stringResource(
                  Res.string.settingsVpnDisconnectSubtitle,
                  state.vpnDisconnectHours.toString(),
                ),
              action = {
                TextButton(
                  onClick = { dispatch(SettingsEvent.UpdateVpnDisconnectHours(nextHours)) }
                ) {
                  Text("${state.vpnDisconnectHours} h")
                }
              },
              onClick = { dispatch(SettingsEvent.UpdateVpnDisconnectHours(nextHours)) },
            )
          }
        }

        item { SubHeader(text = stringResource(Res.string.settingsHeaderOffline)) }

        item {
          SettingsSwitchItem(
            title = stringResource(Res.string.settingsOfflineImagesTitle),
            subtitle = stringResource(Res.string.settingsOfflineImagesSubtitle),
            checked = state.offlineImages,
            onValueChanged = { newValue -> dispatch(SettingsEvent.ToggleOfflineImages(newValue)) },
          )
        }

        item {
          SettingsSwitchItem(
            title = stringResource(Res.string.settingsOfflineWifiOnlyTitle),
            subtitle = stringResource(Res.string.settingsOfflineWifiOnlySubtitle),
            checked = state.offlineWifiOnly,
            onValueChanged = { newValue -> dispatch(SettingsEvent.ToggleOfflineWifiOnly(newValue)) },
          )
        }

        item {
          LaunchedEffect(Unit) { dispatch(SettingsEvent.RefreshImageCacheSize) }
          SettingItem(
            title = stringResource(Res.string.settingsImageCacheTitle),
            subtitle =
              stringResource(
                Res.string.settingsImageCacheSubtitle,
                formatByteSize(state.imageCacheSizeBytes),
                formatByteSize(state.imageCacheMaxSizeBytes),
              ),
            action = {
              TextButton(onClick = { dispatch(SettingsEvent.ClearImageCache) }) {
                Text(
                  text = stringResource(Res.string.settingsImageCacheClear),
                  color = AppTheme.colorScheme.error,
                )
              }
            },
            onClick = { dispatch(SettingsEvent.RefreshImageCacheSize) },
          )
        }

        item { SubHeader(text = stringResource(Res.string.settingsHeaderSettingsBackup)) }

        item {
          SettingItem(
            title = stringResource(Res.string.settingsBackupExportTitle),
            subtitle = stringResource(Res.string.settingsBackupExportSubtitle),
            onClick = { dispatch(SettingsEvent.ExportSettingsBackup) },
          )
        }

        item {
          val result = state.settingsBackupResult
          SettingItem(
            title = stringResource(Res.string.settingsBackupImportTitle),
            subtitle =
              when (result) {
                is SettingsBackupResult.Exported ->
                  stringResource(Res.string.settingsBackupExported, result.feedCount)
                is SettingsBackupResult.Imported ->
                  stringResource(Res.string.settingsBackupImported, result.feedCount)
                SettingsBackupResult.Failed -> stringResource(Res.string.settingsBackupFailed)
                SettingsBackupResult.Cancelled,
                null -> stringResource(Res.string.settingsBackupImportSubtitle)
              },
            onClick = { dispatch(SettingsEvent.ImportSettingsBackup) },
          )
        }

        if (state.appInfo.platform == AppPlatform.Android) {
          item {
            val lastBackupAt = state.lastAutoBackupAt
            SettingsSwitchItem(
              title = stringResource(Res.string.settingsAutoBackupTitle),
              subtitle =
                if (lastBackupAt == null) {
                  stringResource(Res.string.settingsAutoBackupSubtitle)
                } else {
                  stringResource(
                    Res.string.settingsAutoBackupSubtitleLast,
                    stringResource(Res.string.settingsAutoBackupSubtitle),
                    lastBackupAt.formatRelativeTime(),
                  )
                },
              checked = state.autoBackup,
              onValueChanged = { dispatch(SettingsEvent.ToggleAutoBackup(it)) },
            )
          }
        }

        item { SubHeader(text = stringResource(Res.string.settingsHeaderBehaviour)) }

        item {
          SettingsSwitchItem(
            title = stringResource(Res.string.settingsFeedWatchTitle),
            subtitle = stringResource(Res.string.settingsFeedWatchSubtitle),
            checked = state.feedWatch,
            onValueChanged = { dispatch(SettingsEvent.ToggleFeedWatch(it)) },
          )
        }

        item {
          DefaultSourceSettingItem(
            defaultSource = state.defaultSource,
            onClick = { showDefaultSourcePicker = true },
          )
        }

        item {
          SettingsSwitchItem(
            title = stringResource(Res.string.settingsConfirmMarkAllAsReadTitle),
            subtitle = stringResource(Res.string.settingsConfirmMarkAllAsReadSubtitle),
            checked = state.confirmMarkAllAsRead,
            onValueChanged = { newValue ->
              dispatch(SettingsEvent.ToggleConfirmMarkAllAsRead(newValue))
            },
          )
        }

        item {
          MarkAsReadOnSettingItem(articleMarkAsReadOn = state.markAsReadOn) {
            dispatch(SettingsEvent.MarkAsReadOnChanged(it))
          }
        }

        item {
          AudioMarkAsReadThresholdSettingItem(
            threshold = state.audioMarkAsReadThreshold,
            onThresholdChanged = { dispatch(SettingsEvent.AudioMarkAsReadThresholdChanged(it)) },
          )
        }

        item {
          PostsDeletionPeriodSettingItem(
            postsDeletionPeriod = state.postsDeletionPeriod,
            onValueChanged = { newValue ->
              dispatch(SettingsEvent.PostsDeletionPeriodChanged(newValue))
            },
          )
        }

        item {
          BlockedWordsSettingItem(blockedWordsCount = state.blockedWordsCount) {
            openBlockedWords()
          }
        }
      }
    },
  )
}

@Preview(locale = "en")
@Composable
private fun SettingsBehaviorPreview() {
  AppTheme {
    SettingsBehaviorContent(
      state =
        SettingsState.default(
          appInfo =
            AppInfo(
              versionCode = 1,
              versionName = "1.0.0",
              isDebugBuild = true,
              isFoss = false,
              isGoogleDriveSupported = true,
              cachePath = { "" },
              platform = AppPlatform.Android,
            )
        ),
      sources = { emptyFlow() },
      dispatch = {},
      snackbarHostState = remember { SnackbarHostState() },
      goBack = {},
      openBlockedWords = {},
    )
  }
}

private fun formatByteSize(bytes: Long): String {
  val megabytes = bytes / (1024.0 * 1024.0)
  return if (megabytes >= 1024.0) {
    val tenthsOfGigabyte = (megabytes / 1024.0 * 10).toLong()
    "${tenthsOfGigabyte / 10},${tenthsOfGigabyte % 10} GB"
  } else {
    "${megabytes.toLong()} MB"
  }
}

@Composable
private fun VpnTunnelDialog(initialName: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
  var name by remember { mutableStateOf(initialName) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(Res.string.settingsVpnTunnelTitle)) },
    text = {
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        singleLine = true,
        placeholder = { Text("wg0") },
      )
    },
    confirmButton = {
      TextButton(onClick = { onSave(name) }) { Text(stringResource(Res.string.buttonSave)) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(Res.string.buttonCancel)) }
    },
  )
}
