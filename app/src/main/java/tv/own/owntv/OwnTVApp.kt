package tv.own.owntv

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.allowRgb565
import coil3.request.crossfade
import coil3.request.transitionFactory
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okio.Path.Companion.toOkioPath
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.koin.core.logger.Level
import tv.own.owntv.core.util.Perf
import tv.own.owntv.core.di.coreModule
import tv.own.owntv.core.di.databaseModule
import tv.own.owntv.core.di.dataModule
import tv.own.owntv.di.appModule
import tv.own.owntv.di.playerModule
import tv.own.owntv.ui.theme.subtitleFontResource

class OwnTVApp : Application(), SingletonImageLoader.Factory, androidx.work.Configuration.Provider {

    companion object {
        /** Upper bound for the image disk cache — the value it was once fixed at. */
        private const val MAX_IMAGE_CACHE_BYTES = 250L * 1024 * 1024

        /** Lower bound: below this the cache thrashes and stops saving any downloads. */
        private const val MIN_IMAGE_CACHE_BYTES = 32L * 1024 * 1024

        /** Sports' Auto rebuild waits this long after launch, so it never competes with the first screen. */
        private const val SPORTS_START_DELAY_MS = 15_000L
    }

    /** Application-lifetime scope for small fire-and-forget IO that must not touch the launch path. */
    private val appScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO,
    )

    override val workManagerConfiguration: androidx.work.Configuration
        get() = androidx.work.Configuration.Builder()
            .setWorkerFactory(tv.own.owntv.core.sync.work.KoinWorkerFactory())
            .build()

    /**
     * Wrap the Application base with the selected locale and apply it to the process locale
     * defaults BEFORE the rest of the process starts. The selected tag is read synchronously from
     * the SharedPreferences-backed LocaleStore (DataStore is async and cannot be read here).
     *
     * Application wrapping is retained on a verified platform ground (see docs/internationalization.md
     * 0b): Android's ConfigurationController resets Locale.getDefault() to the device locale on every
     * system configuration change unless the Application context carries our locale. Koin singletons
     * and Workers no longer resolve strings here under v2, but java.text / java.time / String.format /
     * every Locale.getDefault() reader still depend on it.
     */
    override fun attachBaseContext(base: Context) {
        val tag = tv.own.owntv.core.i18n.LocaleStore.from(base).readBlocking()
        tv.own.owntv.core.i18n.AppLocale.applyGlobally(tag)
        super.attachBaseContext(tv.own.owntv.core.i18n.AppLocale.wrap(base, tag))
    }

    /**
     * Re-apply the selected locale after the framework's process-level reset. "System default" (`""`)
     * resolves the *new* device locale list, so a device-locale change while following system applies on
     * the next callback rather than freezing the startup locale.
     */
    /** Core opens external players and system screens from this context: each one is a hand-off. */
    override fun startActivity(intent: Intent) {
        tv.own.owntv.features.pip.startAsHandOff(intent) { super.startActivity(it) }
    }

    override fun startActivity(intent: Intent, options: Bundle?) {
        tv.own.owntv.features.pip.startAsHandOff(intent) { super.startActivity(it, options) }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val tag = tv.own.owntv.core.i18n.LocaleStore.from(this).readBlocking()
        tv.own.owntv.core.i18n.AppLocale.applyGlobally(tag)
    }

    override fun onCreate() {
        // glcn: the crash report runs in a process of its own and needs none of the app's start-up.
        if (tv.own.owntv.glcn.CrashScreen.isCrashProcess(this)) { super.onCreate(); return }
        // glcn: the app's Trakt keys (from the build; blank in a build without them, and then no Trakt row shows).
        tv.own.owntv.core.trakt.Trakt.configure(this, BuildConfig.TRAKT_CLIENT_ID, BuildConfig.TRAKT_CLIENT_SECRET)
        tv.own.owntv.glcn.WindowLook.load(this) // glcn: new or previous windows (the beta can switch)
        // glcn: the report also tells how the live groups are filled (GroupsReport).
        tv.own.owntv.player.PlaybackErrorLog.extraSection = {
            listOfNotNull(tv.own.owntv.core.util.Perf.report(), tv.own.owntv.glcn.GroupsReport.build()).joinToString("\n\n")
        }
        // glcn: the app went down last time — open the report first, in that separate process, so it shows
        // even when what broke is the start-up below.
        if (tv.own.owntv.glcn.CrashScreen.pending(this)) runCatching {
            startActivity(
                android.content.Intent(this, tv.own.owntv.glcn.CrashActivity::class.java)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
        tv.own.owntv.glcn.LowRam.detect(this)
        tv.own.owntv.glcn.DockPrefs.load(this)
        tv.own.owntv.glcn.RecentPins.load(this)
        tv.own.owntv.glcn.TvProfiles.load(this)
        Perf.begin() // zero-point for the OwnTVPerf startup timeline (adb logcat -s OwnTVPerf)
        super.onCreate()
        // The six icon colours are MainActivity + a suffix (see MainActivityColours.kt); core switches them.
        // Before the early returns: auto start opens the app from its bare process through this name.
        tv.own.owntv.core.brand.AppIconSwitcher.mainActivityClass = MainActivity::class.java.name
        // "Restart now" after an icon change runs a few milliseconds in a process of its own; nothing
        // below may start there (core's AppRestartActivity).
        if (tv.own.owntv.core.brand.AppIconSwitcher.isRestartProcess(this)) return
        // The auto-start wake listener's process stays this bare (see AutoStart.isAutoStartProcess).
        if (tv.own.owntv.features.autostart.AutoStart.isAutoStartProcess(this)) return
        // Core has its own BuildConfig, which carries none of this: a library gets no version at all,
        // and the edge key and the maintainer switch are the app's build inputs. Hand them over before
        // the first reader — CrashRecorder, two lines down (see CoreBuildInfo).
        tv.own.owntv.core.CoreBuildInfo.versionName = BuildConfig.VERSION_NAME
        tv.own.owntv.core.CoreBuildInfo.versionCode = BuildConfig.VERSION_CODE
        tv.own.owntv.core.CoreBuildInfo.edgeKey = BuildConfig.TMDB_EDGE_KEY
        tv.own.owntv.core.CoreBuildInfo.devTools = BuildConfig.DEV_TOOLS
        tv.own.owntv.core.CoreBuildInfo.debug = BuildConfig.DEBUG
        // glcn: the beta keeps the live player's diary, for the error-log page to show.
        tv.own.owntv.core.CoreBuildInfo.diagnosticBuild = BuildConfig.DIAGNOSTIC_BUILD || BuildConfig.GLCN_BETA
        if (BuildConfig.GLCN_BETA) tv.own.owntv.player.LiveDiagnosticsLog.enabled = true
        // glcn: the diary's file from the start of the process — it was only opened when a preview engine was first built,
        // and what was logged before that never reached it (a report then showed the day before).
        tv.own.owntv.player.LiveDiagnosticsLog.init(this)
        tv.own.owntv.glcn.StripPref.init(this)
        tv.own.owntv.glcn.TopBarPref.init(this)
        tv.own.owntv.glcn.RailPref.init(this)
        tv.own.owntv.glcn.PacePref.init(this)
        tv.own.owntv.glcn.ListFocusPref.init(this)
        // This app's own releases, which the in-app updater asks about. Core defaults to exactly
        // this value, so the line changes nothing today — it is here so the television names its own
        // repository instead of relying on core to guess it, the same as the phone app does. A
        // default that happens to be right for one app is a trap for every other one.
        tv.own.owntv.core.CoreBuildInfo.releaseRepo = "carlosglcn/OwnTV-Fanart" // glcn: our own releases
        // glcn: the beta is published only to a private repository, read with the token pasted once in About.
        if (BuildConfig.GLCN_BETA) {
            tv.own.owntv.core.CoreBuildInfo.releaseRepo = "carlosglcn/OwnTV-Fanart-Beta"
            tv.own.owntv.core.CoreBuildInfo.releaseTag = "beta-tv"
            tv.own.owntv.core.CoreBuildInfo.releaseNeedsToken = true
        }
        // Fixed for this process before any player exists: the setting applies only after a restart.
        tv.own.owntv.core.player.FfmpegAudioSetting.load(this)
        tv.own.owntv.glcn.CategoryIcons.ensure(this) // glcn: category icons and the ones chosen by hand
        // glcn: before a 4K / HDR / Dolby Vision film takes its memory, the trailer and most pictures in memory go.
        tv.own.owntv.player.HeavyPlayback.onStart = {
            android.os.Handler(mainLooper).post {
                tv.own.owntv.ui.components.TrailerPool.free()
                runCatching { SingletonImageLoader.get(this).memoryCache?.let { it.trimToSize(it.maxSize / 3) } }
                tv.own.owntv.glcn.MemoryWatch.holdBack()
            }
            tv.own.owntv.player.LiveDiagnosticsLog.event("4K / HDR film starting: trailer and most pictures in memory let go")
        }
        tv.own.owntv.glcn.MemoryWatch.start(this) // glcn: memory diary, stall watch and memory brake (one sleeping thread)
        tv.own.owntv.glcn.LiveBanner.ensure(this) // glcn: the live banner's style
        tv.own.owntv.glcn.PlayerGlass.ensure(this) // glcn: see-through level of the panels over the video
        tv.own.owntv.glcn.BadgePack.init(this) // glcn: quality badges as pictures, when a pack was chosen
        tv.own.owntv.glcn.DeckWidths.ensure(this) // glcn: widths of the player's channel list
        tv.own.owntv.glcn.Labs.ensure(this) // glcn: test features (switched on with a key sequence in Settings)
        tv.own.owntv.glcn.AppShortcuts.ensure(this)
        tv.own.owntv.ui.theme.LowResScreen.detect(this) // glcn: lighter small bold type on 720p screens
        tv.own.owntv.glcn.LiveListFilter.init(this) // glcn: the Live TV playlist picked in the category sheet
        tv.own.owntv.glcn.EmbyGroupsPref.load(this) // glcn: how Emby / Jellyfin libraries are split into categories
        // First thing after the context exists: a crash from here on leaves a trace on disk that the
        // user can export from Settings, instead of being lost with the process.
        tv.own.owntv.core.util.CrashRecorder.diagnostics = { tv.own.owntv.player.LiveDiagnosticsLog.snapshot() }
        tv.own.owntv.core.util.CrashRecorder.install(this)
        tv.own.owntv.core.util.CrashRecorder.screen = { tv.own.owntv.glcn.FrameWatch.screen } // glcn: for Android 10's exit record
        // Core learns a panel's session limit while syncing; the engine is what acts on it. Registered
        // before Koin so the very first source flow already reaches the player (see LiveSessionLimit).
        tv.own.owntv.core.player.LiveSessionLimit.report = tv.own.owntv.player.LiveStreamQuirks::rememberSessionLimit
        // Four of the five subtitle faces are this app's own res/font files, so the engine asks us for
        // the id rather than owning the assets (see SubtitleFontAssets).
        tv.own.owntv.player.SubtitleFontAssets.resourceOf = { it.subtitleFontResource }
        tv.own.owntv.glcn.DeviceClass.detect(this) // glcn: a modest box skips purely decorative motion
        Perf.stamp("prefs-loaded")
        startKoin {
            androidLogger(if (BuildConfig.DEBUG) Level.ERROR else Level.NONE)
            androidContext(this@OwnTVApp)
            modules(coreModule, appModule, databaseModule, dataModule, playerModule)
        }
        Perf.stamp("koin-started")
        tv.own.owntv.core.util.Calm.startedAt = android.os.SystemClock.uptimeMillis()
        // glcn: Home's rows start reading now, alongside the activity's start (HomePrefetch), and warm the settings
        // store and the database the profile check reads next.
        runCatching { tv.own.owntv.glcn.HomePrefetch.start(appScope, GlobalContext.get().get(), GlobalContext.get().get()) }
        // A chosen icon colour ("Later", the first-run pick, a restore) reaches the launcher when the app
        // is next in the background, never while it is on screen.
        tv.own.owntv.core.brand.AppIconSwitcher.start(this, GlobalContext.get().get())
        // Auto start on wake-up: a force stop ends the wake listener, so the next app start brings it back.
        tv.own.owntv.features.autostart.AutoStart.onAppStarted(this)
        tv.own.owntv.features.autostart.AutoStartProfileGate(this).register()
        // Diagnostics switch and the one-shot settings migrations — core's, shared with the phone, which
        // used to run none of them.
        tv.own.owntv.player.PlaybackStartup.start(
            context = this,
            scope = appScope,
            settings = GlobalContext.get().get(),
        )
        // The Stage UI's own defaults, once per install: Docked · Compact rail, glass
        // on at 50%, the Stage background; Movies & Series keep an update's layout.
        appScope.launch {
            runCatching {
                GlobalContext.get().get<tv.own.owntv.core.settings.SettingsRepository>().applyStageDefaults()
            }
            // glcn: after the Stage's, so a new install's top bar, Cinema Home and Runway are not written over.
            runCatching { tv.own.owntv.glcn.FreshDefaults.apply(this@OwnTVApp, GlobalContext.get().get()) }
        }
        // glcn: the logins of home-network shares, for playing their files (kept up to date as sources change).
        appScope.launch {
            runCatching {
                GlobalContext.get().get<tv.own.owntv.core.database.dao.SourceDao>().observeAll().collect { list ->
                    tv.own.owntv.core.netshare.NetShare.rememberSources(list.map { it.url })
                }
            }
        }
        // Sports: core decides from Auto rebuild whether the stored board is due ("on every app start",
        // or older than the chosen hours). It reads one small file and touches no database.
        appScope.launch {
            kotlinx.coroutines.delay(SPORTS_START_DELAY_MS)
            tv.own.owntv.core.util.Calm.quiet(quietMs = 3_000, maxWaitMs = 60_000) // glcn: a calm moment
            runCatching { GlobalContext.get().get<tv.own.owntv.core.sports.SportsRepository>().appStarted() }
        }
        // Local auto-sync: the paired-only listener and the moments a pass is tried (OwnTV to the
        // front or the back, the network back). Core owns what that means; no hourly check on a TV.
        runCatching { GlobalContext.get().get<tv.own.owntv.core.sync.work.LocalAutoSyncStarter>().start(periodic = false) }
        // NOTE: cold start does ZERO heavy DB work. Index + ANALYZE maintenance is piggy-backed onto the
        // operation that actually changes the data — ImportFinalizer.finalize() for normal re-syncs, the
        // deferred content-index worker after a fresh import, the EpgRepository refresh after every EPG
        // sync, and the v5 migration on upgrade — never onto app launch.
        // A previous build ran `ANALYZE movies`/`ANALYZE series` (a full scan of 170k+50k rows) here at EVERY
        // cold start. On a low-end TV box's eMMC + CPU that saturated storage and the single DB connection at
        // the precise moment the Movies/Series grids need their first read — which is exactly why the grids
        // took seconds to appear. It was also redundant: content only ever changes via a sync, and every sync
        // already re-runs ANALYZE in finalize(), so the launch-time re-analyze was pure recurring tax. With it
        // off the launch path, the grids' first indexed query returns in well under a second.
    }

    /**
     * App-wide Coil loader that fetches images through the app's OkHttpClient — so posters/logos get
     * the same player-style User-Agent and connection pooling our IPTV requests use (some panels reject
     * default UAs). Crossfade (120 ms, off on low-RAM) smooths the grid as images stream in. The memory
     * cache stays well below Coil's default ~25% — on a 4K TV every megabyte belongs to the video
     * pipeline, not to channel-logo bitmaps: 15% of the heap up to 64 MB, and 10% on low-RAM devices.
     */
    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val lowRam = context.getSystemService(android.app.ActivityManager::class.java)?.isLowRamDevice == true
        // The shared client deliberately disables connection retries so catalog/EPG sync owns its retry
        // policy. That setting is harmful for CDN images, though: hosts such as image.tmdb.org publish
        // both IPv6 and IPv4, and some Android TV boxes resolve IPv6 first even when their IPv6 route is
        // unusable. OkHttp then needs retryOnConnectionFailure to try the next resolved address (the TV's
        // browser already does this fallback). Derive one long-lived client so Coil keeps the app-wide
        // proxy, DNS, UA, TLS and connection-pool configuration while regaining alternate-route fallback.
        // The shared client is also pinned to HTTP/1.1, because IPTV panels answer an HTTP/2 handshake
        // with RST_STREAM(PROTOCOL_ERROR). Image CDNs are the opposite case: image.tmdb.org negotiates
        // h2, and a poster grid opens dozens of requests to that one host at once. Over HTTP/1.1 those
        // queue behind OkHttp's per-host connection limit; over h2 they multiplex on a single connection.
        // Restore protocol negotiation for images only — the panel-facing client keeps its 1.1 pin.
        val imageHttpClient = GlobalContext.get().get<OkHttpClient>()
            .newBuilder()
            .retryOnConnectionFailure(true)
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .build()
        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { imageHttpClient }))
                add(tv.own.owntv.glcn.LogoMatteInterceptor()) // glcn: channel logos lose a plain white backdrop
            }
            // glcn: the picture cache grows with the box — a 3 GB box (the SHIELD) keeps twice the fanart and backdrops in
            // memory, so going back to a row or a title shows its pictures at once instead of decoding them again.
            .memoryCache {
                // glcn: the share, but never more than the cap for this box (see ArtPrefetch.memoryCapBytes).
                val shareBytes = (Runtime.getRuntime().maxMemory() * tv.own.owntv.glcn.ArtPrefetch.memoryShare(context)).toLong()
                MemoryCache.Builder().maxSizeBytes(minOf(shareBytes, tv.own.owntv.glcn.ArtPrefetch.memoryCapBytes(context))).build()
            }
            // Explicit bounded disk cache: posters/logos survive across sessions instead of
            // re-downloading, capped so a 220k-item catalog can't eat the box's storage.
            .diskCache {
                coil3.disk.DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache").toOkioPath())
                    .maxSizeBytes(imageDiskCacheBytes())
                    .build()
            }
            // glcn: full colour. RGB_565 halved bitmap memory but showed as grain and banding in dark posters and
            // gradients; the cache is capped in bytes, so full colour only means fewer pictures kept. Boxes Android
            // calls low-RAM, and Light mode, keep the saving.
            .allowRgb565(lowRam || tv.own.owntv.glcn.LowRam.on)
            // glcn: at most two pictures decode at once. A row of fanart decoding on every core at the start is what
            // took the processor from the menus (the box has four modest cores, and the screen needs one of them).
            .decoderCoroutineContext(kotlinx.coroutines.Dispatchers.Default.limitedParallelism(2))
            // glcn: fade in only what comes from the network (NetworkFade); a picture read again from the disk just appears.
            .let { b -> (if (tv.own.owntv.glcn.LowRam.on || lowRam) 0 else if (tv.own.owntv.glcn.DeviceClass.modest) 120 else 220).let { ms -> if (ms > 0) b.transitionFactory(tv.own.owntv.glcn.NetworkFade(ms)) else b.crossfade(0) } }
            .build()
    }

    /**
     * Size the poster/logo disk cache against the storage the box actually has: 5% of free
     * space, capped at the previous fixed 250 MB and floored at 32 MB (below that the cache stops
     * being worth having). A 220k-item catalog *will* reach whatever cap it is given, so on a nearly
     * full 8 GB box the fixed number was competing with downloads and app updates for the last
     * gigabyte. One `statfs` call at Application construction, never re-evaluated at runtime — the
     * launch path stays free of directory walks.
     */
    private fun imageDiskCacheBytes(): Long {
        val free = runCatching { cacheDir.usableSpace }.getOrDefault(0L).coerceAtLeast(0L)
        return minOf(MAX_IMAGE_CACHE_BYTES, (free * 0.05).toLong()).coerceAtLeast(MIN_IMAGE_CACHE_BYTES)
    }

    /**
     * Memory-pressure airbag: when the OS warns we're a kill candidate, drop the image cache and
     * shrink the player's stream cache live instead of waiting for the low-memory killer.
     */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // glcn: the app left the screen, or Android wants memory — the trailer player goes first (it is the largest
        // thing kept only for comfort), and in the background the picture cache keeps half.
        @Suppress("DEPRECATION")
        if (level >= TRIM_MEMORY_RUNNING_MODERATE) android.os.Handler(mainLooper).post { tv.own.owntv.ui.components.TrailerPool.free() }
        if (level == TRIM_MEMORY_UI_HIDDEN) runCatching { SingletonImageLoader.get(this).memoryCache?.let { it.trimToSize(it.maxSize / 2) } }
        // TRIM_MEMORY_RUNNING_LOW is deprecated on API 34+ but still the only signal on TV devices
        // running older Android, so keep honouring it.
        @Suppress("DEPRECATION")
        if (level >= TRIM_MEMORY_RUNNING_CRITICAL) {
            runCatching { SingletonImageLoader.get(this).memoryCache?.clear() }
        } else if (level >= TRIM_MEMORY_RUNNING_LOW) {
            // glcn: low, not yet critical — keep a quarter (the screen on show), so coming back does not redraw it all.
            runCatching { SingletonImageLoader.get(this).memoryCache?.let { it.trimToSize(it.maxSize / 4) } }
        } else if (level >= TRIM_MEMORY_RUNNING_MODERATE) {
            // glcn: the first warning halves the picture cache instead of waiting for the one that empties it.
            runCatching { SingletonImageLoader.get(this).memoryCache?.let { it.trimToSize(it.maxSize / 2) } }
        }
        // glcn: what was large when Android warned — into the playback report.
        @Suppress("DEPRECATION")
        if (level >= TRIM_MEMORY_RUNNING_MODERATE && level < TRIM_MEMORY_UI_HIDDEN) {
            // glcn: and which playlists were syncing then — the memory floods so far came during syncs.
            val syncing = runCatching {
                GlobalContext.getOrNull()?.getOrNull<tv.own.owntv.core.sync.SyncActivityTracker>()?.active?.value?.values
                    ?.joinToString(", ") { a -> a.sourceName }
            }.getOrNull()?.takeIf { it.isNotBlank() }
            // glcn: what the app was busy with at that moment — big transient loads (Java swinging 35↔350 MB every few
            // seconds on a 40k-channel list) left no other trace. Obfuscated; read back with the build's R8 mapping.
            val busy = busyFrames()
            Thread {
                tv.own.owntv.player.MemoryBreakdown.read()?.let {
                    tv.own.owntv.player.LiveDiagnosticsLog.event("memory warning (level $level) · " + it.line() + (syncing?.let { s -> " · syncing $s" } ?: "") + (busy?.let { b -> " · busy $b" } ?: ""))
                }
            }.start()
        }
        if (level >= TRIM_MEMORY_RUNNING_CRITICAL) tv.own.owntv.glcn.LowRam.onMemoryCritical(this)
        // The engines judge the level themselves: UI_HIDDEN (every Home press) is not pressure for them,
        // and used to leave mpv on a trimmed cache for the rest of the session.
        runCatching { GlobalContext.getOrNull()?.getOrNull<tv.own.owntv.player.PlaybackEngines>()?.onTrimMemory(level) }
    }
}

/** glcn: up to three running threads and the first app frame each is in — framework, Kotlin and library frames skipped. */
internal fun busyFrames(): String? = runCatching {
    val self = Thread.currentThread()
    Thread.getAllStackTraces().asSequence()
        .filter { (t, _) -> t !== self && t.state == Thread.State.RUNNABLE }
        .mapNotNull { (t, frames) ->
            frames.firstOrNull { f -> FRAMEWORK_PREFIXES.none { f.className.startsWith(it) } }
                ?.let { f -> t.name.take(24) + ":" + f.className + "." + f.methodName + ":" + f.lineNumber }
        }
        .take(3)
        .joinToString(" | ")
        .takeIf { it.isNotEmpty() }
}.getOrNull()

private val FRAMEWORK_PREFIXES = listOf("java.", "javax.", "kotlin.", "kotlinx.", "android.", "androidx.", "dalvik.", "libcore.", "sun.", "com.android.", "org.apache.", "okio.", "okhttp3.", "io.ktor.")

/** 15% of the heap, capped at 64 MB; low-RAM devices keep 10%. */
internal fun imageMemoryCacheBytes(heapBytes: Long, lowRam: Boolean): Long {
    if (lowRam) return (heapBytes * 0.10).toLong()
    return minOf((heapBytes * 0.15).toLong(), 64L * 1024 * 1024)
}
