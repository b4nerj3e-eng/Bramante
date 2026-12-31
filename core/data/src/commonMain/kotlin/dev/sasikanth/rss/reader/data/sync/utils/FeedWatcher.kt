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

package dev.sasikanth.rss.reader.data.sync.utils

import dev.sasikanth.rss.reader.core.model.local.FeedFetchErrorType
import dev.sasikanth.rss.reader.core.model.local.FeedHealthItem
import dev.sasikanth.rss.reader.core.model.local.FeedHealthStatus
import dev.sasikanth.rss.reader.core.model.local.ServiceType
import dev.sasikanth.rss.reader.core.network.fetcher.FeedFetchResult
import dev.sasikanth.rss.reader.core.network.fetcher.FeedFetcher
import dev.sasikanth.rss.reader.data.repository.FeedProbeResult
import dev.sasikanth.rss.reader.data.repository.FeedSyncMetadataUpdate
import dev.sasikanth.rss.reader.data.repository.RssRepository
import dev.sasikanth.rss.reader.data.repository.SettingsRepository
import dev.sasikanth.rss.reader.data.repository.UserRepository
import dev.sasikanth.rss.reader.di.scopes.AppScope
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.fold
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeout
import me.tatarka.inject.annotations.Inject

/**
 * Looks once a day for feeds that stopped publishing or that fail, and tells the user about each of
 * them once.
 *
 * FreshRSS and BazQux don't say which feeds they fail to update. For those, the feeds that have
 * been quiet for a while are also fetched from this device, and reported after failing several days
 * in a row.
 */
@Inject
@AppScope
class FeedWatcher(
  private val feedFetcher: FeedFetcher,
  private val rssRepository: RssRepository,
  private val settingsRepository: SettingsRepository,
  private val userRepository: UserRepository,
) {

  private val mutex = Mutex()

  private val _alert = MutableStateFlow<List<FeedHealthItem>>(emptyList())
  val alert: StateFlow<List<FeedHealthItem>> = _alert

  suspend fun checkIfDue() {
    if (!mutex.tryLock()) return
    try {
      if (!settingsRepository.feedWatch.first()) return
      val now = Clock.System.now()
      val lastCheck = settingsRepository.lastFeedWatch()
      if (lastCheck != null && now - lastCheck < CHECK_INTERVAL) return

      val serviceType = userRepository.user().first()?.serviceType
      val needsProbing = serviceType == ServiceType.FRESH_RSS || serviceType == ServiceType.BAZQUX
      if (needsProbing && !probeQuietFeeds(now)) return
      settingsRepository.updateLastFeedWatch(now)

      val feedsWithProblems =
        rssRepository.feedsWithHealthMetrics().first().filter { feed ->
          when (feed.status) {
            FeedHealthStatus.Inactive -> true
            FeedHealthStatus.Issues ->
              needsProbing ||
                !feed.syncError.isNullOrBlank() ||
                feed.consecutiveFetchErrors >= MIN_FAILURES
            else -> false
          }
        }
      val reportedFeedIds = settingsRepository.reportedFeedIds()
      _alert.value = feedsWithProblems.filter { it.id !in reportedFeedIds }

      // A feed that recovers is forgotten, so it's reported again if it fails later.
      val stillReported = feedsWithProblems.map { it.id }.filter { it in reportedFeedIds }.toSet()
      if (stillReported != reportedFeedIds) {
        settingsRepository.updateReportedFeedIds(stillReported)
      }
    } finally {
      mutex.unlock()
    }
  }

  suspend fun alertSeen() {
    val feedIds = _alert.value.map { it.id }
    _alert.value = emptyList()
    settingsRepository.updateReportedFeedIds(settingsRepository.reportedFeedIds() + feedIds)
  }

  /**
   * Returns false when nothing could be reached, which says more of the connection than of feeds.
   */
  @OptIn(ExperimentalCoroutinesApi::class)
  private suspend fun probeQuietFeeds(now: Instant): Boolean {
    val feeds = rssRepository.feedsWithHealthMetrics().first().filterNot { it.isPaused }
    val storedProbes = rssRepository.feedProbes().associateBy { it.feedId }
    val (quietFeeds, activeFeeds) =
      feeds.partition { feed -> feed.lastPostDate.let { it == null || it < now - QUIET_AFTER } }

    val results =
      quietFeeds
        .asFlow()
        .flatMapMerge(concurrency = PROBE_CONCURRENCY) { feed -> flow { emit(probe(feed)) } }
        .toList()
    if (results.size >= MIN_FEEDS_TO_JUDGE_NETWORK && results.none { it.reachedServer }) {
      return false
    }

    val probes =
      results.map { result ->
        val previous = storedProbes[result.feedId]
        if (result.error == null) {
          FeedProbeResult(result.feedId, latestPostAt = result.latestPostAt, failures = 0)
        } else {
          FeedProbeResult(
            feedId = result.feedId,
            latestPostAt = previous?.latestPostAt,
            failures = (previous?.failures ?: 0) + 1,
          )
        }
      }
    rssRepository.saveFeedProbes(probes)

    val failuresByFeed = probes.associate { it.feedId to it.failures }
    val updates =
      results.mapNotNull { result ->
        val error = result.error
        when {
          error == null ->
            FeedSyncMetadataUpdate(
              feedId = result.feedId,
              fetchSucceeded = true,
              fetchAttemptedAt = now,
            )
          failuresByFeed.getValue(result.feedId) >= MIN_FAILURES ->
            FeedSyncMetadataUpdate(
              feedId = result.feedId,
              fetchSucceeded = false,
              fetchAttemptedAt = now,
              fetchErrorType = error.first,
              fetchErrorMessage = error.second,
            )
          else -> null
        }
      }
    // The server is getting posts from these again, whatever this device found before.
    val recovered =
      activeFeeds
        .filter { it.consecutiveFetchErrors > 0 }
        .map {
          FeedSyncMetadataUpdate(feedId = it.id, fetchSucceeded = true, fetchAttemptedAt = now)
        }
    rssRepository.applyFeedsSyncMetadata(updates + recovered)
    return true
  }

  private suspend fun probe(feed: FeedHealthItem): ProbeResult {
    return try {
      withTimeout(PROBE_TIMEOUT) {
        val result = feedFetcher.fetch(feed.link)
        if (result is FeedFetchResult.Success) {
          val latestPostAt =
            result.feedPayload.posts.fold(null as Long?) { latest, post ->
              maxOf(latest ?: post.date, post.date)
            }
          ProbeResult(
            feedId = feed.id,
            latestPostAt = latestPostAt?.let { Instant.fromEpochMilliseconds(it) },
          )
        } else {
          ProbeResult(feedId = feed.id, error = result.classifyError() ?: UNKNOWN_ERROR)
        }
      }
    } catch (e: TimeoutCancellationException) {
      ProbeResult(feedId = feed.id, error = FeedFetchErrorType.TIMEOUT to null)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      ProbeResult(
        feedId = feed.id,
        error = FeedFetchResult.Error(e).classifyError() ?: UNKNOWN_ERROR,
      )
    }
  }

  private class ProbeResult(
    val feedId: String,
    val latestPostAt: Instant? = null,
    val error: Pair<FeedFetchErrorType, String?>? = null,
  ) {
    val reachedServer: Boolean
      get() =
        error == null ||
          (error.first != FeedFetchErrorType.NETWORK && error.first != FeedFetchErrorType.TIMEOUT)
  }

  private companion object {
    val CHECK_INTERVAL = 20.hours
    val QUIET_AFTER = 14.days
    val PROBE_TIMEOUT = 45.seconds
    const val PROBE_CONCURRENCY = 3
    const val MIN_FAILURES = 3L
    const val MIN_FEEDS_TO_JUDGE_NETWORK = 3
    val UNKNOWN_ERROR: Pair<FeedFetchErrorType, String?> = FeedFetchErrorType.UNKNOWN to null
  }
}
