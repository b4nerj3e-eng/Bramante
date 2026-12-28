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
package dev.sasikanth.rss.reader.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import dev.sasikanth.rss.reader.app.AppIcon
import dev.sasikanth.rss.reader.app.AppInfo
import dev.sasikanth.rss.reader.app.LegacyAppIcon
import dev.sasikanth.rss.reader.core.model.local.PostListStyle
import dev.sasikanth.rss.reader.core.model.local.PostsSortOrder
import dev.sasikanth.rss.reader.core.model.local.PostsType
import dev.sasikanth.rss.reader.core.model.local.ThemeVariant
import dev.sasikanth.rss.reader.di.scopes.AppScope
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import me.tatarka.inject.annotations.Inject

@Inject
@AppScope
class SettingsRepository(
  private val dataStore: DataStore<Preferences>,
  private val appInfo: AppInfo,
) {

  private val browserTypeKey = stringPreferencesKey("pref_browser_type")
  private val showUnreadPostsCountKey = booleanPreferencesKey("show_unread_posts_count")
  private val postsDeletionPeriodKey = stringPreferencesKey("posts_cleanup_frequency")
  private val postsTypeKey = stringPreferencesKey("posts_type")
  private val postsSortOrderKey = stringPreferencesKey("posts_sort_order")
  private val showReaderViewKey = booleanPreferencesKey("pref_show_reader_view")
  private val alwaysFetchSourceArticleKey = booleanPreferencesKey("always_fetch_source_article")
  private val feedsSortOrderKey = stringPreferencesKey("pref_feeds_sort_order")
  private val hideFeedsWithoutUnreadPostsKey =
    booleanPreferencesKey("pref_hide_feeds_without_unread_posts")
  private val hideGroupedFeedsKey = booleanPreferencesKey("pref_hide_grouped_feeds")
  private val appThemeModeKey = stringPreferencesKey("pref_app_theme_mode_v2")
  private val useAmoledKey = booleanPreferencesKey("use_amoled")
  private val enableAutoSyncKey = booleanPreferencesKey("enable_auto_sync")
  private val syncOnAppLaunchKey = booleanPreferencesKey("sync_on_app_launch")
  private val showFeedFavIconKey = booleanPreferencesKey("show_feed_fav_icon")
  private val feedFavIconDefaultsAppliedKey =
    booleanPreferencesKey("feed_fav_icon_defaults_applied")
  private val markPostsAsReadOnKey = stringPreferencesKey("mark_posts_as_read_on")
  private val confirmMarkAllAsReadKey = booleanPreferencesKey("confirm_mark_all_as_read")
  private val audioMarkAsReadThresholdKey = stringPreferencesKey("audio_mark_as_read_threshold")
  private val homeViewModeKey = stringPreferencesKey("home_view_mode")
  private val readerFontScaleFactorKey = floatPreferencesKey("reader_font_scale")
  private val readerLineHeightScaleFactorKey = floatPreferencesKey("reader_line_height_scale")
  private val readerFontStyleKey = stringPreferencesKey("reader_font_style")
  private val appFontStyleKey = stringPreferencesKey("app_font_style")
  private val appFontScaleFactorKey = floatPreferencesKey("app_font_scale")
  private val themeVariantKey = stringPreferencesKey("pref_theme_variant")
  private val blockImagesKey = booleanPreferencesKey("block_images")
  private val doubleTapWebViewKey = booleanPreferencesKey("bramante_double_tap_web_view")
  private val fullWidthImagesKey = booleanPreferencesKey("bramante_full_width_images")
  private val inlineVideosKey = booleanPreferencesKey("bramante_inline_videos")
  private val offlineImagesKey = booleanPreferencesKey("bramante_offline_images")
  private val offlineWifiOnlyKey = booleanPreferencesKey("bramante_offline_wifi_only")
  private val webViewFeedIdsKey = stringSetPreferencesKey("bramante_web_view_feed_ids")
  private val readingPositionsKey = stringSetPreferencesKey("bramante_reading_positions")
  private val translateFeedIdsKey = stringSetPreferencesKey("bramante_translate_feed_ids")
  private val listImageBelowTitleKey = booleanPreferencesKey("bramante_list_image_below_title")
  private val listItemDividersKey = booleanPreferencesKey("bramante_list_item_dividers")
  private val listFeedColorBarKey = booleanPreferencesKey("bramante_list_feed_color_bar")
  private val listDaySeparatorsKey = booleanPreferencesKey("bramante_list_day_separators")
  private val readerBarPositionKey = stringPreferencesKey("bramante_reader_bar_position")
  private val vpnAssistKey = booleanPreferencesKey("bramante_vpn_assist")
  private val vpnTunnelKey = stringPreferencesKey("bramante_vpn_tunnel")
  private val vpnDisconnectHoursKey = intPreferencesKey("bramante_vpn_disconnect_hours")
  private val checkUpdatesKey = booleanPreferencesKey("bramante_check_updates")
  private val lastUpdateCheckKey = longPreferencesKey("bramante_last_update_check")
  private val dismissedUpdateKey = intPreferencesKey("bramante_dismissed_update")
  private val autoBackupKey = booleanPreferencesKey("bramante_auto_backup")
  private val lastAutoBackupKey = longPreferencesKey("bramante_last_auto_backup")
  private val autoBackupHashKey = intPreferencesKey("bramante_auto_backup_hash")
  private val feedWatchKey = booleanPreferencesKey("bramante_feed_watch")
  private val lastFeedWatchKey = longPreferencesKey("bramante_last_feed_watch")
  private val reportedFeedIdsKey = stringSetPreferencesKey("bramante_reported_feed_ids")
  private val enableNotificationsKey = booleanPreferencesKey("enable_notifications")
  private val groupByFeedNotificationsKey = booleanPreferencesKey("group_by_feed_notifications")
  private val downloadFullContentKey = booleanPreferencesKey("download_full_content")
  private val lastReviewPromptDateKey = longPreferencesKey("last_review_prompt_date")
  private val installDateKey = longPreferencesKey("install_date")
  private val userSessionCountKey = intPreferencesKey("user_session_count")
  private val appIconKey = stringPreferencesKey("app_icon")
  private val isOnboardingDoneKey = booleanPreferencesKey("is_onboarding_done_v2")
  private val discoveryFeedsLastFetchTimeKey = longPreferencesKey("discovery_feeds_last_fetch_time")
  private val discoveryFeedsCacheKey = stringPreferencesKey("discovery_feeds_cache")
  private val showPinnedSourcesKey = booleanPreferencesKey("show_pinned_sources")
  private val showFeaturedSectionKey = booleanPreferencesKey("show_featured_section")
  private val lastSeenChangelogVersionKey = stringPreferencesKey("last_seen_changelog_version")
  private val defaultSourceIdKey = stringPreferencesKey("default_source_id")
  private val dailyReadingGoalKey = intPreferencesKey("daily_reading_goal")

  val browserType: Flow<BrowserType> =
    dataStore.data
      .map { preferences -> mapToBrowserType(preferences[browserTypeKey]) ?: BrowserType.Default }
      .distinctUntilChanged()

  val showUnreadPostsCount: Flow<Boolean> =
    dataStore.data
      .map { preferences -> preferences[showUnreadPostsCountKey] ?: true }
      .distinctUntilChanged()

  val postsDeletionPeriod: Flow<Period> =
    dataStore.data
      .map { preferences ->
        mapToPostsDeletionPeriod(preferences[postsDeletionPeriodKey]) ?: Period.ONE_MONTH
      }
      .distinctUntilChanged()

  val showReaderView: Flow<Boolean> =
    dataStore.data
      .map { preferences -> preferences[showReaderViewKey] ?: true }
      .distinctUntilChanged()

  val alwaysFetchSourceArticle: Flow<Boolean> =
    dataStore.data
      .map { preferences -> preferences[alwaysFetchSourceArticleKey] ?: false }
      .distinctUntilChanged()

  val postsType: Flow<PostsType> =
    dataStore.data
      .map { preferences -> mapToPostsType(preferences[postsTypeKey]) ?: PostsType.ALL }
      .distinctUntilChanged()

  val postsSortOrder: Flow<PostsSortOrder> =
    dataStore.data
      .map { preferences ->
        mapToPostsSortOrder(preferences[postsSortOrderKey]) ?: PostsSortOrder.Latest
      }
      .distinctUntilChanged()

  val feedsSortOrder: Flow<FeedsOrderBy> =
    dataStore.data
      .map { preferences ->
        mapToFeedsOrderBy(preferences[feedsSortOrderKey]) ?: FeedsOrderBy.Latest
      }
      .distinctUntilChanged()

  val hideFeedsWithoutUnreadPosts: Flow<Boolean> =
    dataStore.data
      .map { preferences -> preferences[hideFeedsWithoutUnreadPostsKey] ?: false }
      .distinctUntilChanged()

  val hideGroupedFeeds: Flow<Boolean> =
    dataStore.data
      .map { preferences -> preferences[hideGroupedFeedsKey] ?: false }
      .distinctUntilChanged()

  val appThemeMode: Flow<AppThemeMode> =
    dataStore.data
      .map { preferences -> mapToAppThemeMode(preferences[appThemeModeKey]) ?: AppThemeMode.Auto }
      .distinctUntilChanged()

  val useAmoled: Flow<Boolean> =
    dataStore.data.map { preferences -> preferences[useAmoledKey] ?: false }.distinctUntilChanged()

  val isOnboardingDone: Flow<Boolean> =
    dataStore.data
      .map { preferences -> preferences[isOnboardingDoneKey] ?: false }
      .distinctUntilChanged()

  val enableAutoSync: Flow<Boolean> =
    dataStore.data
      .map { preferences -> preferences[enableAutoSyncKey] ?: true }
      .distinctUntilChanged()

  val syncOnAppLaunch: Flow<Boolean> =
    dataStore.data
      .map { preferences -> preferences[syncOnAppLaunchKey] ?: true }
      .distinctUntilChanged()

  val showFeedFavIcon: Flow<Boolean> =
    dataStore.data
      .map { preferences -> preferences[showFeedFavIconKey] ?: true }
      .distinctUntilChanged()

  val showPinnedSources: Flow<Boolean> =
    dataStore.data
      .map { preferences -> preferences[showPinnedSourcesKey] ?: true }
      .distinctUntilChanged()

  val showFeaturedSection: Flow<Boolean> =
    dataStore.data
      .map { preferences -> preferences[showFeaturedSectionKey] ?: true }
      .distinctUntilChanged()

  val markAsReadOn: Flow<MarkAsReadOn> =
    dataStore.data
      .map { preferences -> mapToMarkAsReadOnType(preferences[markPostsAsReadOnKey]) }
      .distinctUntilChanged()

  val confirmMarkAllAsRead: Flow<Boolean> =
    dataStore.data
      .map { preferences -> preferences[confirmMarkAllAsReadKey] ?: true }
      .distinctUntilChanged()

  val audioMarkAsReadThreshold: Flow<AudioMarkAsReadThreshold> =
    dataStore.data
      .map { preferences ->
        mapToAudioMarkAsReadThreshold(preferences[audioMarkAsReadThresholdKey])
      }
      .distinctUntilChanged()

  val homeViewMode: Flow<HomeViewMode> =
    dataStore.data
      .map { preferences -> mapToHomeViewMode(preferences[homeViewModeKey]) }
      .distinctUntilChanged()

  val readerFontScaleFactor: Flow<Float> =
    dataStore.data
      .map { preferences -> preferences[readerFontScaleFactorKey] ?: 1f }
      .distinctUntilChanged()

  val readerLineHeightScaleFactor: Flow<Float> =
    dataStore.data
      .map { preferences -> preferences[readerLineHeightScaleFactorKey] ?: 1f }
      .distinctUntilChanged()

  val readerFontStyle: Flow<AppFont?> =
    dataStore.data
      .map { preferences -> mapToReaderFont(preferences[readerFontStyleKey]) }
      .distinctUntilChanged()

  val appFontStyle: Flow<AppFont> =
    dataStore.data
      .map { preferences -> mapToAppFont(preferences[appFontStyleKey]) }
      .distinctUntilChanged()

  val appFontScaleFactor: Flow<Float> =
    dataStore.data
      .map { preferences ->
        (preferences[appFontScaleFactorKey] ?: 1f).coerceIn(APP_FONT_SCALE_MIN, APP_FONT_SCALE_MAX)
      }
      .distinctUntilChanged()

  val themeVariant: Flow<ThemeVariant> =
    dataStore.data
      .map { preferences -> mapToThemeVariant(preferences[themeVariantKey]) }
      .distinctUntilChanged()

  val blockImages: Flow<Boolean> =
    dataStore.data
      .map { preferences -> preferences[blockImagesKey] ?: false }
      .distinctUntilChanged()

  val checkUpdates: Flow<Boolean> =
    dataStore.data
      .map { preferences -> preferences[checkUpdatesKey] ?: true }
      .distinctUntilChanged()

  suspend fun toggleCheckUpdates(value: Boolean) {
    dataStore.edit { preferences -> preferences[checkUpdatesKey] = value }
  }

  suspend fun lastUpdateCheck(): Instant? =
    dataStore.data.first()[lastUpdateCheckKey]?.let { Instant.fromEpochMilliseconds(it) }

  suspend fun updateLastUpdateCheck(value: Instant) {
    dataStore.edit { preferences -> preferences[lastUpdateCheckKey] = value.toEpochMilliseconds() }
  }

  /** Version code of the update the user chose not to install. */
  suspend fun dismissedUpdate(): Int = dataStore.data.first()[dismissedUpdateKey] ?: 0

  suspend fun dismissUpdate(versionCode: Int) {
    dataStore.edit { preferences -> preferences[dismissedUpdateKey] = versionCode }
  }

  val autoBackup: Flow<Boolean> =
    dataStore.data.map { preferences -> preferences[autoBackupKey] ?: true }.distinctUntilChanged()

  suspend fun toggleAutoBackup(value: Boolean) {
    dataStore.edit { preferences -> preferences[autoBackupKey] = value }
  }

  val lastAutoBackup: Flow<Instant?> =
    dataStore.data
      .map { preferences ->
        preferences[lastAutoBackupKey]?.let { Instant.fromEpochMilliseconds(it) }
      }
      .distinctUntilChanged()

  suspend fun autoBackupHash(): Int? = dataStore.data.first()[autoBackupHashKey]

  suspend fun autoBackupSaved(contentHash: Int, savedAt: Instant) {
    dataStore.edit { preferences ->
      preferences[autoBackupHashKey] = contentHash
      preferences[lastAutoBackupKey] = savedAt.toEpochMilliseconds()
    }
  }

  val feedWatch: Flow<Boolean> =
    dataStore.data.map { preferences -> preferences[feedWatchKey] ?: true }.distinctUntilChanged()

  suspend fun toggleFeedWatch(value: Boolean) {
    dataStore.edit { preferences -> preferences[feedWatchKey] = value }
  }

  suspend fun lastFeedWatch(): Instant? =
    dataStore.data.first()[lastFeedWatchKey]?.let { Instant.fromEpochMilliseconds(it) }

  suspend fun updateLastFeedWatch(value: Instant) {
    dataStore.edit { preferences -> preferences[lastFeedWatchKey] = value.toEpochMilliseconds() }
  }

  /** Feeds with problems the user has already been told about. */
  suspend fun reportedFeedIds(): Set<String> = dataStore.data.first()[reportedFeedIdsKey].orEmpty()

  suspend fun updateReportedFeedIds(value: Set<String>) {
    dataStore.edit { preferences -> preferences[reportedFeedIdsKey] = value }
  }

  val vpnAssist: Flow<Boolean> =
    dataStore.data.map { preferences -> preferences[vpnAssistKey] ?: false }.distinctUntilChanged()

  val vpnTunnel: Flow<String> =
    dataStore.data.map { preferences -> preferences[vpnTunnelKey] ?: "" }.distinctUntilChanged()

  val vpnDisconnectHours: Flow<Int> =
    dataStore.data
      .map { preferences -> preferences[vpnDisconnectHoursKey] ?: 2 }
      .distinctUntilChanged()

  suspend fun toggleVpnAssist(value: Boolean) {
    dataStore.edit { preferences -> preferences[vpnAssistKey] = value }
  }

  suspend fun updateVpnTunnel(value: String) {
    dataStore.edit { preferences -> preferences[vpnTunnelKey] = value.trim() }
  }

  suspend fun updateVpnDisconnectHours(value: Int) {
    dataStore.edit { preferences -> preferences[vpnDisconnectHoursKey] = value }
  }

  val doubleTapWebView: Flow<Boolean> =
    dataStore.data
      .map { preferences -> preferences[doubleTapWebViewKey] ?: true }
      .distinctUntilChanged()

  val fullWidthImages: Flow<Boolean> =
    dataStore.data
      .map { preferences -> preferences[fullWidthImagesKey] ?: true }
      .distinctUntilChanged()

  val inlineVideos: Flow<Boolean> =
    dataStore.data
      .map { preferences -> preferences[inlineVideosKey] ?: true }
      .distinctUntilChanged()

  val postListStyle: Flow<PostListStyle> =
    dataStore.data
      .map { preferences ->
        PostListStyle(
          imageBelowTitle = preferences[listImageBelowTitleKey] ?: true,
          itemDividers = preferences[listItemDividersKey] ?: true,
          feedColorBar = preferences[listFeedColorBarKey] ?: false,
          daySeparators = preferences[listDaySeparatorsKey] ?: false,
        )
      }
      .distinctUntilChanged()

  val offlineImages: Flow<Boolean> =
    dataStore.data
      .map { preferences -> preferences[offlineImagesKey] ?: true }
      .distinctUntilChanged()

  val offlineWifiOnly: Flow<Boolean> =
    dataStore.data
      .map { preferences -> preferences[offlineWifiOnlyKey] ?: true }
      .distinctUntilChanged()

  /** Where the reader's action bar sits: "bottom", "left" or "right". */
  val readerBarPosition: Flow<String> =
    dataStore.data
      .map { preferences -> preferences[readerBarPositionKey] ?: "bottom" }
      .distinctUntilChanged()

  /** Feeds whose articles open in the web view instead of the feed content. */
  val webViewFeedIds: Flow<Set<String>> =
    dataStore.data
      .map { preferences -> preferences[webViewFeedIdsKey].orEmpty() }
      .distinctUntilChanged()

  /** Feeds whose articles are translated to Spanish when opened. */
  val translateFeedIds: Flow<Set<String>> =
    dataStore.data
      .map { preferences -> preferences[translateFeedIdsKey].orEmpty() }
      .distinctUntilChanged()

  val enableNotifications: Flow<Boolean> =
    dataStore.data
      .map { preferences -> preferences[enableNotificationsKey] ?: false }
      .distinctUntilChanged()

  val groupByFeedNotifications: Flow<Boolean> =
    dataStore.data
      .map { preferences -> preferences[groupByFeedNotificationsKey] ?: false }
      .distinctUntilChanged()

  val downloadFullContent: Flow<Boolean> =
    dataStore.data
      .map { preferences -> preferences[downloadFullContentKey] ?: false }
      .distinctUntilChanged()

  val lastReviewPromptDate: Flow<Instant?> =
    dataStore.data
      .map { preferences ->
        preferences[lastReviewPromptDateKey]?.let(Instant::fromEpochMilliseconds)
      }
      .distinctUntilChanged()

  val installDate: Flow<Instant?> =
    dataStore.data
      .map { preferences -> preferences[installDateKey]?.let(Instant::fromEpochMilliseconds) }
      .distinctUntilChanged()

  val userSessionCount: Flow<Int> =
    dataStore.data
      .map { preferences -> preferences[userSessionCountKey] ?: 0 }
      .distinctUntilChanged()

  val appIcon: Flow<AppIcon> =
    dataStore.data
      .map { preferences -> mapToAppIcon(preferences[appIconKey]) }
      .distinctUntilChanged()

  val discoveryFeedsCache: Flow<Pair<Instant?, String?>> =
    dataStore.data
      .map { preferences ->
        val lastFetchTime =
          preferences[discoveryFeedsLastFetchTimeKey]?.let(Instant::fromEpochMilliseconds)
        val cache = preferences[discoveryFeedsCacheKey]
        lastFetchTime to cache
      }
      .distinctUntilChanged()

  val lastSeenChangelogVersion: Flow<String?> =
    dataStore.data
      .map { preferences -> preferences[lastSeenChangelogVersionKey] }
      .distinctUntilChanged()

  val defaultSourceId: Flow<String?> =
    dataStore.data.map { preferences -> preferences[defaultSourceIdKey] }.distinctUntilChanged()

  val dailyReadingGoal: Flow<Int> =
    dataStore.data
      .map { preferences -> preferences[dailyReadingGoalKey] ?: 0 }
      .distinctUntilChanged()

  suspend fun enableAutoSyncImmediate(): Boolean {
    return enableAutoSync.first()
  }

  suspend fun updateFeedsSortOrder(value: FeedsOrderBy) {
    dataStore.edit { preferences -> preferences[feedsSortOrderKey] = value.name }
  }

  suspend fun toggleHideFeedsWithoutUnreadPosts(value: Boolean) {
    dataStore.edit { preferences -> preferences[hideFeedsWithoutUnreadPostsKey] = value }
  }

  suspend fun toggleHideGroupedFeeds(value: Boolean) {
    dataStore.edit { preferences -> preferences[hideGroupedFeedsKey] = value }
  }

  suspend fun postsDeletionPeriodImmediate(): Period {
    return postsDeletionPeriod.first()
  }

  suspend fun updateBrowserType(browserType: BrowserType) {
    dataStore.edit { preferences -> preferences[browserTypeKey] = browserType.name }
  }

  suspend fun toggleShowUnreadPostsCount(value: Boolean) {
    dataStore.edit { preferences -> preferences[showUnreadPostsCountKey] = value }
  }

  suspend fun updatePostsDeletionPeriod(postsDeletionPeriod: Period) {
    dataStore.edit { preferences -> preferences[postsDeletionPeriodKey] = postsDeletionPeriod.name }
  }

  suspend fun updatePostsType(postsType: PostsType) {
    dataStore.edit { preferences -> preferences[postsTypeKey] = postsType.name }
  }

  suspend fun updatePostsSortOrder(postsSortOrder: PostsSortOrder) {
    dataStore.edit { preferences -> preferences[postsSortOrderKey] = postsSortOrder.name }
  }

  suspend fun toggleShowReaderView(value: Boolean) {
    dataStore.edit { preferences -> preferences[showReaderViewKey] = value }
  }

  suspend fun toggleAlwaysFetchSourceArticle(value: Boolean) {
    dataStore.edit { preferences -> preferences[alwaysFetchSourceArticleKey] = value }
  }

  suspend fun updateAppTheme(value: AppThemeMode) {
    dataStore.edit { preferences -> preferences[appThemeModeKey] = value.name }
  }

  suspend fun updateAppIcon(value: AppIcon) {
    dataStore.edit { preferences -> preferences[appIconKey] = value.name }
  }

  suspend fun toggleAmoled(value: Boolean) {
    dataStore.edit { preferences -> preferences[useAmoledKey] = value }
  }

  suspend fun completeOnboarding() {
    dataStore.edit { preferences ->
      preferences[isOnboardingDoneKey] = true
      preferences[lastSeenChangelogVersionKey] = appInfo.versionName
    }
  }

  suspend fun toggleAutoSync(value: Boolean) {
    dataStore.edit { preferences -> preferences[enableAutoSyncKey] = value }
  }

  suspend fun toggleSyncOnAppLaunch(value: Boolean) {
    dataStore.edit { preferences -> preferences[syncOnAppLaunchKey] = value }
  }

  suspend fun toggleShowFeedFavIcon(value: Boolean) {
    dataStore.edit { preferences -> preferences[showFeedFavIconKey] = value }
  }

  suspend fun toggleShowPinnedSources(value: Boolean) {
    dataStore.edit { preferences -> preferences[showPinnedSourcesKey] = value }
  }

  suspend fun toggleShowFeaturedSection(value: Boolean) {
    dataStore.edit { preferences -> preferences[showFeaturedSectionKey] = value }
  }

  suspend fun updateMarkAsReadOn(value: MarkAsReadOn) {
    dataStore.edit { preferences -> preferences[markPostsAsReadOnKey] = value.name }
  }

  suspend fun toggleConfirmMarkAllAsRead(value: Boolean) {
    dataStore.edit { preferences -> preferences[confirmMarkAllAsReadKey] = value }
  }

  suspend fun updateAudioMarkAsReadThreshold(value: AudioMarkAsReadThreshold) {
    dataStore.edit { preferences -> preferences[audioMarkAsReadThresholdKey] = value.name }
  }

  suspend fun updateHomeViewMode(value: HomeViewMode) {
    dataStore.edit { preferences -> preferences[homeViewModeKey] = value.name }
  }

  suspend fun updateReaderFontScaleFactor(value: Float) {
    dataStore.edit { preferences -> preferences[readerFontScaleFactorKey] = value }
  }

  suspend fun updateReaderLineHeightScaleFactor(value: Float) {
    dataStore.edit { preferences -> preferences[readerLineHeightScaleFactorKey] = value }
  }

  suspend fun updateReaderFont(value: AppFont?) {
    dataStore.edit { preferences ->
      if (value == null) {
        preferences.remove(readerFontStyleKey)
      } else {
        preferences[readerFontStyleKey] = value.name
      }
    }
  }

  suspend fun updateAppFont(value: AppFont) {
    dataStore.edit { preferences -> preferences[appFontStyleKey] = value.name }
  }

  suspend fun updateAppFontScaleFactor(value: Float) {
    dataStore.edit { preferences ->
      preferences[appFontScaleFactorKey] = value.coerceIn(APP_FONT_SCALE_MIN, APP_FONT_SCALE_MAX)
    }
  }

  suspend fun updateThemeVariant(value: ThemeVariant) {
    dataStore.edit { preferences -> preferences[themeVariantKey] = value.name }
  }

  suspend fun toggleBlockImages(value: Boolean) {
    dataStore.edit { preferences -> preferences[blockImagesKey] = value }
  }

  suspend fun toggleDoubleTapWebView(value: Boolean) {
    dataStore.edit { preferences -> preferences[doubleTapWebViewKey] = value }
  }

  suspend fun toggleFullWidthImages(value: Boolean) {
    dataStore.edit { preferences -> preferences[fullWidthImagesKey] = value }
  }

  suspend fun toggleInlineVideos(value: Boolean) {
    dataStore.edit { preferences -> preferences[inlineVideosKey] = value }
  }

  suspend fun toggleListImageBelowTitle(value: Boolean) {
    dataStore.edit { preferences -> preferences[listImageBelowTitleKey] = value }
  }

  suspend fun toggleListItemDividers(value: Boolean) {
    dataStore.edit { preferences -> preferences[listItemDividersKey] = value }
  }

  suspend fun toggleListFeedColorBar(value: Boolean) {
    dataStore.edit { preferences -> preferences[listFeedColorBarKey] = value }
  }

  suspend fun toggleListDaySeparators(value: Boolean) {
    dataStore.edit { preferences -> preferences[listDaySeparatorsKey] = value }
  }

  suspend fun toggleOfflineImages(value: Boolean) {
    dataStore.edit { preferences -> preferences[offlineImagesKey] = value }
  }

  suspend fun updateReaderBarPosition(position: String) {
    dataStore.edit { preferences -> preferences[readerBarPositionKey] = position }
  }

  suspend fun toggleOfflineWifiOnly(value: Boolean) {
    dataStore.edit { preferences -> preferences[offlineWifiOnlyKey] = value }
  }

  suspend fun setFeedOpensInWebView(feedId: String, openInWebView: Boolean) {
    dataStore.edit { preferences ->
      val current = preferences[webViewFeedIdsKey].orEmpty()
      preferences[webViewFeedIdsKey] = if (openInWebView) current + feedId else current - feedId
    }
  }

  /** Returns the saved list item index and scroll offset for [postId], if any. */
  suspend fun readingPosition(postId: String): Pair<Int, Int>? {
    val entries = dataStore.data.first()[readingPositionsKey].orEmpty()
    return entries.firstNotNullOfOrNull { entry ->
      val parts = entry.split(READING_POSITION_SEPARATOR)
      if (parts.size == 4 && parts[0] == postId) {
        val index = parts[1].toIntOrNull()
        val offset = parts[2].toIntOrNull()
        if (index != null && offset != null) index to offset else null
      } else {
        null
      }
    }
  }

  suspend fun saveReadingPosition(postId: String, index: Int, offset: Int) {
    val now = Clock.System.now().toEpochMilliseconds()
    dataStore.edit { preferences ->
      val others =
        preferences[readingPositionsKey].orEmpty().filterNot {
          it.startsWith(postId + READING_POSITION_SEPARATOR)
        }
      val kept =
        others
          .sortedByDescending { it.substringAfterLast(READING_POSITION_SEPARATOR).toLongOrNull() }
          .take(MAX_READING_POSITIONS - 1)
      preferences[readingPositionsKey] =
        (kept + listOf(postId, index, offset, now).joinToString(READING_POSITION_SEPARATOR)).toSet()
    }
  }

  suspend fun clearReadingPosition(postId: String) {
    dataStore.edit { preferences ->
      val current = preferences[readingPositionsKey].orEmpty()
      val updated = current.filterNot { it.startsWith(postId + READING_POSITION_SEPARATOR) }.toSet()
      if (updated.size != current.size) preferences[readingPositionsKey] = updated
    }
  }

  suspend fun setFeedTranslates(feedId: String, translate: Boolean) {
    dataStore.edit { preferences ->
      val current = preferences[translateFeedIdsKey].orEmpty()
      preferences[translateFeedIdsKey] = if (translate) current + feedId else current - feedId
    }
  }

  suspend fun toggleNotifications(value: Boolean) {
    dataStore.edit { preferences -> preferences[enableNotificationsKey] = value }
  }

  suspend fun toggleGroupByFeedNotifications(value: Boolean) {
    dataStore.edit { preferences -> preferences[groupByFeedNotificationsKey] = value }
  }

  suspend fun toggleDownloadFullContent(value: Boolean) {
    dataStore.edit { preferences -> preferences[downloadFullContentKey] = value }
  }

  suspend fun updateLastReviewPromptDate(value: Instant) {
    dataStore.edit { preferences ->
      preferences[lastReviewPromptDateKey] = value.toEpochMilliseconds()
    }
  }

  suspend fun updateInstallDate(value: Instant) {
    dataStore.edit { preferences -> preferences[installDateKey] = value.toEpochMilliseconds() }
  }

  suspend fun incrementUserSessionCount() {
    dataStore.edit { preferences ->
      val currentSessionCount = preferences[userSessionCountKey] ?: 0
      preferences[userSessionCountKey] = currentSessionCount + 1
    }
  }

  suspend fun updateDiscoveryFeedsCache(cache: String, lastFetchTime: Instant) {
    dataStore.edit { preferences ->
      preferences[discoveryFeedsCacheKey] = cache
      preferences[discoveryFeedsLastFetchTimeKey] = lastFetchTime.toEpochMilliseconds()
    }
  }

  suspend fun updateLastSeenChangelogVersion(versionName: String) {
    dataStore.edit { preferences -> preferences[lastSeenChangelogVersionKey] = versionName }
  }

  suspend fun updateDefaultSourceId(sourceId: String?) {
    dataStore.edit { preferences ->
      if (sourceId != null) {
        preferences[defaultSourceIdKey] = sourceId
      } else {
        preferences.remove(defaultSourceIdKey)
      }
    }
  }

  suspend fun updateDailyReadingGoal(goal: Int) {
    dataStore.edit { preferences -> preferences[dailyReadingGoalKey] = goal.coerceIn(0, 100) }
  }

  /** Every stored preference by key name, leaving out the ones tied to this install. */
  suspend fun preferencesForBackup(): Map<String, Any> {
    return dataStore.data
      .first()
      .asMap()
      .mapKeys { (key, _) -> key.name }
      .filterKeys { it !in preferencesExcludedFromBackup }
  }

  suspend fun restorePreferencesFromBackup(values: Map<String, Any>) {
    dataStore.edit { preferences ->
      values.forEach { (name, value) ->
        if (name in preferencesExcludedFromBackup) return@forEach
        @Suppress("UNCHECKED_CAST")
        when (value) {
          is Boolean -> preferences[booleanPreferencesKey(name)] = value
          is Int -> preferences[intPreferencesKey(name)] = value
          is Long -> preferences[longPreferencesKey(name)] = value
          is Float -> preferences[floatPreferencesKey(name)] = value
          is String -> preferences[stringPreferencesKey(name)] = value
          is Set<*> -> preferences[stringSetPreferencesKey(name)] = value as Set<String>
        }
      }
    }
  }

  suspend fun replaceFeedViewPreferences(
    webViewFeedIds: Set<String>,
    translateFeedIds: Set<String>,
  ) {
    dataStore.edit { preferences ->
      preferences[webViewFeedIdsKey] = preferences[webViewFeedIdsKey].orEmpty() + webViewFeedIds
      preferences[translateFeedIdsKey] =
        preferences[translateFeedIdsKey].orEmpty() + translateFeedIds
    }
  }

  private val preferencesExcludedFromBackup: Set<String>
    get() =
      setOf(
        webViewFeedIdsKey.name,
        translateFeedIdsKey.name,
        readingPositionsKey.name,
        installDateKey.name,
        userSessionCountKey.name,
        lastReviewPromptDateKey.name,
        lastUpdateCheckKey.name,
        dismissedUpdateKey.name,
        lastAutoBackupKey.name,
        autoBackupHashKey.name,
        lastFeedWatchKey.name,
        reportedFeedIdsKey.name,
        discoveryFeedsCacheKey.name,
        discoveryFeedsLastFetchTimeKey.name,
        lastSeenChangelogVersionKey.name,
        // Written by RefreshPolicy in this same store on every sync.
        "pref_last_updated_at",
        "pref_last_sync_time",
      )

  suspend fun clear() {
    dataStore.edit { it.clear() }
  }

  suspend fun resetOnboarding() {
    dataStore.edit { preferences -> preferences[isOnboardingDoneKey] = false }
  }

  suspend fun clearLastSeenChangelogVersion() {
    dataStore.edit { preferences -> preferences.remove(lastSeenChangelogVersionKey) }
  }

  suspend fun clearDiscoveryFeedsCache() {
    dataStore.edit { preferences ->
      preferences.remove(discoveryFeedsCacheKey)
      preferences.remove(discoveryFeedsLastFetchTimeKey)
    }
  }

  suspend fun resetInAppRatingState() {
    dataStore.edit { preferences ->
      preferences.remove(lastReviewPromptDateKey)
      preferences[installDateKey] = (Clock.System.now() - 3.days).toEpochMilliseconds()
      preferences[userSessionCountKey] = 5
    }
  }

  private fun mapToAppThemeMode(pref: String?): AppThemeMode? {
    if (pref.isNullOrBlank()) return null
    return runCatching { AppThemeMode.valueOf(pref) }.getOrNull()
  }

  private fun mapToFeedsOrderBy(pref: String?): FeedsOrderBy? {
    if (pref.isNullOrBlank()) return null
    return FeedsOrderBy.valueOf(pref)
  }

  private fun mapToBrowserType(pref: String?): BrowserType? {
    if (pref.isNullOrBlank()) return null
    return BrowserType.valueOf(pref)
  }

  private fun mapToPostsDeletionPeriod(pref: String?): Period? {
    if (pref.isNullOrBlank()) return null
    return Period.valueOf(pref)
  }

  private fun mapToPostsType(pref: String?): PostsType? {
    if (pref.isNullOrBlank()) return null
    return PostsType.valueOf(pref)
  }

  private fun mapToPostsSortOrder(pref: String?): PostsSortOrder? {
    if (pref.isNullOrBlank()) return null
    return try {
      when (pref) {
        "UploadedLatest" -> PostsSortOrder.AddedLatest
        "UploadedOldest" -> PostsSortOrder.AddedOldest
        else -> PostsSortOrder.valueOf(pref)
      }
    } catch (e: Exception) {
      null
    }
  }

  private fun mapToMarkAsReadOnType(pref: String?): MarkAsReadOn {
    if (pref.isNullOrBlank()) return MarkAsReadOn.Open
    return MarkAsReadOn.valueOf(pref)
  }

  private fun mapToAudioMarkAsReadThreshold(pref: String?): AudioMarkAsReadThreshold {
    if (pref.isNullOrBlank()) return AudioMarkAsReadThreshold.Fifty
    return try {
      AudioMarkAsReadThreshold.valueOf(pref)
    } catch (e: Exception) {
      AudioMarkAsReadThreshold.Fifty
    }
  }

  private fun mapToHomeViewMode(pref: String?): HomeViewMode {
    if (pref.isNullOrBlank()) return HomeViewMode.Default
    return runCatching { HomeViewMode.valueOf(pref) }.getOrDefault(HomeViewMode.Default)
  }

  private fun mapToAppFont(pref: String?): AppFont {
    if (pref.isNullOrBlank()) return AppFont.Outfit
    return runCatching { AppFont.valueOf(pref) }.getOrDefault(AppFont.Outfit)
  }

  private fun mapToReaderFont(pref: String?): AppFont? {
    if (pref.isNullOrBlank()) return null
    return runCatching { AppFont.valueOf(pref) }.getOrNull()
  }

  private fun mapToThemeVariant(pref: String?): ThemeVariant {
    val defaultThemeVariant =
      if (isDynamicThemeSupported) ThemeVariant.Dynamic else ThemeVariant.Forest
    if (pref.isNullOrBlank()) return defaultThemeVariant
    val themeVariant =
      try {
        ThemeVariant.valueOf(pref)
      } catch (e: Exception) {
        defaultThemeVariant
      }
    val isDynamicVariant =
      themeVariant == ThemeVariant.Dynamic || themeVariant == ThemeVariant.SystemDynamic
    return if (isDynamicVariant && !isDynamicThemeSupported) {
      ThemeVariant.Forest
    } else {
      themeVariant
    }
  }

  /**
   * Rewrites a stored [LegacyAppIcon] to its replacement, returning it so callers can re-apply the
   * icon. Returns null once the stored value is already current.
   */
  /**
   * The fav icon setting used to override every feed. Feeds own that choice now, so the setting's
   * value is written to the existing feeds once and then only applies to newly added ones.
   */
  suspend fun consumeFeedFavIconDefaultToBackfill(): Boolean? {
    val preferences = dataStore.data.first()
    if (preferences[feedFavIconDefaultsAppliedKey] == true) return null

    dataStore.edit { it[feedFavIconDefaultsAppliedKey] = true }
    return preferences[showFeedFavIconKey] ?: true
  }

  suspend fun migrateLegacyAppIcon(): AppIcon? {
    val stored = dataStore.data.first()[appIconKey]
    val replacement =
      runCatching { LegacyAppIcon.valueOf(stored.orEmpty()) }.getOrNull()?.replacement
    return replacement?.also { updateAppIcon(it) }
  }

  private fun mapToAppIcon(pref: String?): AppIcon {
    if (pref.isNullOrBlank()) return AppIcon.Default
    return runCatching { AppIcon.valueOf(pref) }
      .recoverCatching { LegacyAppIcon.valueOf(pref).replacement }
      .getOrDefault(AppIcon.Default)
  }
}

enum class AppThemeMode {
  Auto,
  Light,
  Dark,
}

enum class BrowserType {
  Default,
  InApp,
}

enum class Period {
  ONE_WEEK,
  ONE_MONTH,
  THREE_MONTHS,
  SIX_MONTHS,
  ONE_YEAR,
  NEVER,
}

enum class MarkAsReadOn {
  Open,
  Scroll,
}

enum class AudioMarkAsReadThreshold(val value: Float) {
  TwentyFive(0.25f),
  Fifty(0.50f),
  SeventyFive(0.75f),
  Ninety(0.90f),
  Hundred(1f),
}

enum class HomeViewMode {
  Expanded,
  Default,
  Simple,
  Compact,
}

const val APP_FONT_SCALE_MIN = 0.8f
const val APP_FONT_SCALE_MAX = 1.3f

enum class AppFont(val value: String) {
  System("System"),
  Outfit("Outfit"),
  Golos("Golos Text"),
  ComicNeue("Comic Neue"),
  RobotoSerif("Roboto Serif"),
  GoogleSans("Google Sans"),
  Lora("Lora"),
  Merriweather("Merriweather"),
}

val AppFont.isPremium: Boolean
  get() =
    when (this) {
      AppFont.Lora,
      AppFont.Merriweather,
      AppFont.GoogleSans -> true
      else -> false
    }

private const val READING_POSITION_SEPARATOR = "\t"
private const val MAX_READING_POSITIONS = 300
