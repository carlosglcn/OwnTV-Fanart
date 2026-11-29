package tv.own.owntv.glcn

import android.content.Context
import android.util.Log
import androidx.room.useReaderConnection
import coil3.SingletonImageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.context.GlobalContext
import tv.own.owntv.core.database.OwnTVDatabase

/**
 * glcn: a manual "Resync now" also fetches the channel logos again. The picture cache keeps a logo by its address and
 * never asks the server whether it changed, so a box that serves new picons under the same file names (an Enigma2
 * receiver after a picon update) kept showing the old ones until the cache was cleared by hand. Only the manual
 * resync does this — automatic syncs keep the cache, so nothing is downloaded again without a reason.
 */
object LogoRefresh {
    private const val TAG = "glcn.LogoRefresh"

    /** The logos of playlist [sourceId]'s channels. */
    suspend fun forPlaylist(sourceId: Long) =
        forUrls(urls("SELECT DISTINCT logoUrl FROM channels WHERE sourceId = ? AND logoUrl IS NOT NULL AND logoUrl != ''", sourceId))

    /** The channel icons of guide [sourceId] (playlist or standalone guide, same id as epg_channels). */
    suspend fun forGuide(sourceId: Long) =
        forUrls(urls("SELECT DISTINCT iconUrl FROM epg_channels WHERE sourceId = ? AND iconUrl IS NOT NULL AND iconUrl != ''", sourceId))

    private suspend fun urls(sql: String, sourceId: Long): Set<String> = withContext(Dispatchers.IO) {
        runCatching {
            GlobalContext.get().get<OwnTVDatabase>().useReaderConnection { connection ->
                connection.usePrepared(sql) { st ->
                    st.bindLong(1, sourceId)
                    buildSet { while (st.step()) add(st.getText(0)) }
                }
            }
        }.getOrElse { Log.w(TAG, "logo list failed: ${it.message}"); emptySet() }
    }

    private suspend fun forUrls(urls: Set<String>) {
        if (urls.isEmpty()) return
        withContext(Dispatchers.IO) {
            runCatching {
                val loader = SingletonImageLoader.get(GlobalContext.get().get<Context>())
                // Disk entries are keyed by the address itself; memory entries by the address plus size and
                // transformations (the white matte), so every one whose address matches goes.
                loader.diskCache?.let { disk -> urls.forEach { disk.remove(it) } }
                loader.memoryCache?.let { memory -> memory.keys.filter { it.key in urls }.forEach { memory.remove(it) } }
                Log.d(TAG, "fetching ${urls.size} logos again")
            }.onFailure { Log.w(TAG, "logo refresh failed: ${it.message}") }
        }
    }
}
