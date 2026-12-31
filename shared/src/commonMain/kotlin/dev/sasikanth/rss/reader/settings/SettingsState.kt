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
package dev.sasikanth.rss.reader.settings

import androidx.compose.runtime.Immutable
import dev.sasikanth.rss.reader.app.AppIcon
import dev.sasikanth.rss.reader.app.AppInfo
import dev.sasikanth.rss.reader.billing.SubscriptionResult
import dev.sasikanth.rss.reader.core.model.local.PostListStyle
import dev.sasikanth.rss.reader.core.model.local.ServiceType
import dev.sasikanth.rss.reader.core.model.local.Source
import dev.sasikanth.rss.reader.core.model.local.ThemeVariant
import dev.sasikanth.rss.reader.data.backup.SettingsBackupResult
import dev.sasikanth.rss.reader.data.opml.OpmlFeed
import dev.sasikanth.rss.reader.data.opml.OpmlResult
import dev.sasikanth.rss.reader.data.repository.AppFont
import dev.sasikanth.rss.reader.data.repository.AppThemeMode
import dev.sasikanth.rss.reader.data.repository.AudioMarkAsReadThreshold
import dev.sasikanth.rss.reader.data.repository.BrowserType
import dev.sasikanth.rss.reader.data.repository.HomeViewMode
import dev.sasikanth.rss.reader.data.repository.MarkAsReadOn
import dev.sasikanth.rss.reader.data.repository.Period
import dev.sasikanth.rss.reader.update.AppUpdateStatus
import kotlin.time.Instant

@Immutable
data class SettingsState(
  val browserType: BrowserType,
  val showUnreadPostsCount: Boolean,
  val hasFeeds: Boolean,
  val appInfo: AppInfo,
  val opmlResult: OpmlResult?,
  val postsDeletionPeriod: Period?,
  val showReaderView: Boolean,
  val alwaysFetchSourceArticle: Boolean,
  val appThemeMode: AppThemeMode,
  val themeVariant: ThemeVariant,
  val useAmoled: Boolean,
  val appFont: AppFont,
  val appFontScaleFactor: Float,
  val enableAutoSync: Boolean,
  val syncOnAppLaunch: Boolean,
  val showFeedFavIcon: Boolean,
  val showFeaturedSection: Boolean,
  val showPinnedSources: Boolean,
  val markAsReadOn: MarkAsReadOn,
  val audioMarkAsReadThreshold: AudioMarkAsReadThreshold,
  val confirmMarkAllAsRead: Boolean,
  val subscriptionResult: SubscriptionResult?,
  val openPaywall: Boolean,
  val homeViewMode: HomeViewMode,
  val blockImages: Boolean,
  val doubleTapWebView: Boolean,
  val fullWidthImages: Boolean,
  val inlineVideos: Boolean,
  val postListStyle: PostListStyle,
  val offlineImages: Boolean,
  val offlineWifiOnly: Boolean,
  val vpnAssist: Boolean = false,
  val vpnTunnel: String = "",
  val vpnDisconnectHours: Int = 2,
  val checkUpdates: Boolean = true,
  val appUpdateStatus: AppUpdateStatus = AppUpdateStatus.Idle,
  val autoBackup: Boolean = true,
  val lastAutoBackupAt: Instant? = null,
  val feedWatch: Boolean = true,
  val imageCacheSizeBytes: Long,
  val imageCacheMaxSizeBytes: Long,
  val settingsBackupResult: SettingsBackupResult?,
  val enableNotifications: Boolean,
  val groupByFeedNotifications: Boolean,
  val downloadFullContent: Boolean,
  val syncProgress: SyncProgress,
  val lastSyncedAt: Instant?,
  val hasCloudServiceSignedIn: Boolean,
  val signedInService: ServiceType?,
  val authUrlToOpen: String?,
  val appIcon: AppIcon,
  val canSubscribe: Boolean,
  val opmlFeedsToSelect: List<OpmlFeed>?,
  val opmlFeedSelectionLimit: Int,
  val showFreeFeedLimitWarning: Boolean,
  val blockedWordsCount: Int,
  val defaultSource: Source?,
) {

  val isSubscribed: Boolean
    get() = subscriptionResult == SubscriptionResult.Subscribed

  sealed interface SyncProgress {
    data object Idle : SyncProgress

    data object Syncing : SyncProgress

    data object Success : SyncProgress

    data class Failure(val exception: Exception) : SyncProgress
  }

  companion object {

    fun default(appInfo: AppInfo) =
      SettingsState(
        browserType = BrowserType.Default,
        showUnreadPostsCount = false,
        hasFeeds = false,
        appInfo = appInfo,
        opmlResult = null,
        postsDeletionPeriod = null,
        showReaderView = true,
        alwaysFetchSourceArticle = false,
        appThemeMode = AppThemeMode.Auto,
        themeVariant = ThemeVariant.Dynamic,
        useAmoled = false,
        appFont = AppFont.Outfit,
        appFontScaleFactor = 1f,
        enableAutoSync = true,
        syncOnAppLaunch = true,
        showFeedFavIcon = true,
        showFeaturedSection = true,
        showPinnedSources = true,
        markAsReadOn = MarkAsReadOn.Open,
        audioMarkAsReadThreshold = AudioMarkAsReadThreshold.Fifty,
        confirmMarkAllAsRead = true,
        subscriptionResult = null,
        openPaywall = false,
        homeViewMode = HomeViewMode.Default,
        blockImages = false,
        doubleTapWebView = true,
        fullWidthImages = true,
        inlineVideos = true,
        postListStyle = PostListStyle.DEFAULT,
        offlineImages = true,
        offlineWifiOnly = true,
        imageCacheSizeBytes = 0L,
        imageCacheMaxSizeBytes = 0L,
        settingsBackupResult = null,
        enableNotifications = false,
        groupByFeedNotifications = false,
        downloadFullContent = false,
        syncProgress = SyncProgress.Idle,
        lastSyncedAt = null,
        hasCloudServiceSignedIn = false,
        signedInService = null,
        authUrlToOpen = null,
        appIcon = AppIcon.Default,
        canSubscribe = false,
        opmlFeedsToSelect = null,
        opmlFeedSelectionLimit = 0,
        showFreeFeedLimitWarning = false,
        blockedWordsCount = 0,
        defaultSource = null,
      )
  }
}
