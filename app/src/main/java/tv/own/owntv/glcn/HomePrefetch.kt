package tv.own.owntv.glcn

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import tv.own.owntv.core.home.HomeFeed
import tv.own.owntv.core.home.HomeFeedReader
import tv.own.owntv.core.settings.SettingsRepository

/**
 * glcn: Home's rows read while the app is still starting.
 *
 * Measured on the SHIELD, Home's data arrived about two seconds after the screen was up (the rows are only asked for
 * once the shell has composed). The same reading starts here, the moment the app process is up and the database open,
 * so it runs alongside the activity's start and the first composition: by the time Home asks, the rows are ready or
 * nearly. It also warms the settings store and the database the profile check reads next.
 *
 * Used once — the first Home load takes it if it is for the same profile and fresh; every later load reads anew.
 */
object HomePrefetch {
    private class Result(val profileId: Long, val feed: HomeFeed, val at: Long)

    @Volatile private var pending: Deferred<Result?>? = null

    fun start(scope: CoroutineScope, settings: SettingsRepository, reader: HomeFeedReader) {
        if (pending != null) return
        pending = scope.async(Dispatchers.IO) {
            runCatching {
                val pid = settings.activeProfileId.first()
                if (pid < 0) null else Result(pid, reader.load(pid), SystemClock.uptimeMillis())
            }.getOrNull()
        }
    }

    /** The prefetched rows for [profileId], once; null when there are none, they are for another profile or stale. */
    suspend fun take(profileId: Long): HomeFeed? {
        val job = pending ?: return null
        pending = null
        val r = runCatching { job.await() }.getOrNull() ?: return null
        if (r.profileId != profileId) return null
        if (SystemClock.uptimeMillis() - r.at > FRESH_MS) return null
        return r.feed
    }

    private const val FRESH_MS = 90_000L
}
