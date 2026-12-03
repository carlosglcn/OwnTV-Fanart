package tv.own.owntv.glcn

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import kotlinx.coroutines.launch

/**
 * glcn: features still being tried (today: the Apps row on TV Home), hidden from everyone until switched on on this
 * device. A key sequence in Settings — ▲ ▼ four times — or OK seven times on About in More (for remotes whose
 * arrows never reach Settings whole, as on the XGIMI projector) only asks for the access code; the right code
 * switches them on, and the same gesture switches them off again with no code. The code itself is not in this
 * file, only a salted, many-times-repeated SHA-256 digest of it, so reading the source does not give it away.
 */
object Labs {
    var on by mutableStateOf(false)
        private set
    private var loaded = false
    private var step = 0

    /** Open the app when the TV starts (see BootStart) — only counts while [on]. */
    var autostart by mutableStateOf(false)
        private set

    fun ensure(context: Context) {
        if (loaded) return
        loaded = true
        on = prefs(context).getBoolean(KEY, false)
        autostart = prefs(context).getBoolean(KEY_AUTOSTART, false)
    }

    fun setAutostart(context: Context, value: Boolean) {
        ensure(context)
        autostart = value
        prefs(context).edit().putBoolean(KEY_AUTOSTART, value).apply()
    }

    /** Fed every key in Settings; never consumes one. */
    fun observe(context: Context, e: KeyEvent) {
        if (e.type != KeyEventType.KeyDown || e.nativeKeyEvent.repeatCount > 0) return
        // By the Android key code too: some remotes' arrows arrive under another Compose key.
        val code = e.nativeKeyEvent.keyCode
        val key = when {
            e.key == Key.DirectionUp || code == android.view.KeyEvent.KEYCODE_DPAD_UP -> Key.DirectionUp
            e.key == Key.DirectionDown || code == android.view.KeyEvent.KEYCODE_DPAD_DOWN -> Key.DirectionDown
            else -> e.key
        }
        step = when (key) {
            SEQUENCE[step] -> step + 1
            SEQUENCE[0] -> 1
            else -> 0
        }
        if (step == SEQUENCE.size) {
            step = 0
            toggle(context)
        }
    }

    /** OK on About in More: seven in a row (each within [TAP_GAP_MS] of the last) switch the test features. */
    fun tap(context: Context) {
        val now = android.os.SystemClock.uptimeMillis()
        taps = if (now - lastTap <= TAP_GAP_MS) taps + 1 else 1
        lastTap = now
        if (taps >= TAPS) {
            taps = 0
            toggle(context)
        }
    }

    private var taps = 0
    private var lastTap = 0L

    /** True while the access code is being asked for (drawn by [LabsCodeDialog] at the root). */
    var asking by mutableStateOf(false)
        private set

    private fun toggle(context: Context) {
        ensure(context)
        if (on) set(context, false) else if (android.os.SystemClock.uptimeMillis() >= lockedUntil) {
            asking = true
            tv.own.owntv.player.LiveDiagnosticsLog.event("labs: access code asked")
        }
    }

    fun dismiss() { asking = false }

    /**
     * Checks [code] off the main thread; a wrong one just closes the box, and five in a row pause asking a while.
     * Runs in this object's own scope: the box leaves the screen as soon as OK is pressed, and a check started
     * in the box's scope was cancelled with it before it could switch anything on.
     */
    fun submit(context: Context, code: String) {
        asking = false
        val app = context.applicationContext
        checks.launch {
            val right = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { matches(code) }
            val verdict = if (right) "right" else "wrong"
            val digits = code.length
            tv.own.owntv.player.LiveDiagnosticsLog.event("labs: access code $verdict ($digits digits)")
            if (right) {
                misses = 0
                set(app, true)
            } else {
                tv.own.owntv.ui.components.AppToast.show(app.getString(tv.own.owntv.R.string.glcn_labs_code_wrong))
                if (++misses >= MAX_MISSES) {
                    misses = 0
                    lockedUntil = android.os.SystemClock.uptimeMillis() + LOCK_MS
                }
            }
        }
    }

    private val checks = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main)

    private fun set(context: Context, value: Boolean) {
        on = value
        prefs(context).edit().putBoolean(KEY, on).apply()
        tv.own.owntv.ui.components.AppToast.show(context.getString(if (on) tv.own.owntv.R.string.glcn_labs_on else tv.own.owntv.R.string.glcn_labs_off))
    }

    /**
     * SHA-256 of salt + code, then 100 000 more rounds of SHA-256 over salt + the previous digest. Plain
     * MessageDigest on purpose: it gives the same bytes on every Android build, where the PBKDF2 factories
     * differ by provider.
     */
    private fun matches(code: String): Boolean = runCatching<Boolean> {
        val salt = hex(SALT)
        val md = java.security.MessageDigest.getInstance("SHA-256")
        md.update(salt)
        var h = md.digest(code.trim().toByteArray(Charsets.US_ASCII))
        repeat(ROUNDS) { md.update(salt); h = md.digest(h) }
        java.security.MessageDigest.isEqual(h, hex(DIGEST))
    }.onFailure { val kind = it.javaClass.simpleName; tv.own.owntv.player.LiveDiagnosticsLog.event("labs: code check failed: $kind") }.getOrDefault(false)

    private fun hex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    private var misses = 0
    private var lockedUntil = 0L

    // Up and down only: ◀ in a list goes to the menu (and the menu opens other sections), so a sequence with sideways
    // steps left Settings half way through and was never seen whole.
    private val SEQUENCE = listOf(
        Key.DirectionUp, Key.DirectionDown, Key.DirectionUp, Key.DirectionDown,
        Key.DirectionUp, Key.DirectionDown, Key.DirectionUp, Key.DirectionDown,
    )

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private const val PREFS = "glcn_labs"
    private const val KEY = "on"
    private const val KEY_AUTOSTART = "autostart"
    private const val TAPS = 7
    private const val TAP_GAP_MS = 1_500L
    private const val ROUNDS = 100_000
    private const val SALT = "6a5bc1e4a1de2d11fb7bfa5085588bb5"
    private const val DIGEST = "cc7d28a85f96ff4ec478555579b32fadc3d4a80551edbcc9f8f4040f2befdfaf"
    private const val MAX_MISSES = 5
    private const val LOCK_MS = 5 * 60_000L
}

/** The access-code box, shown over everything while [Labs.asking]. */
@androidx.compose.runtime.Composable
fun LabsCodeDialog() {
    if (!Labs.asking) return
    val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
    tv.own.owntv.features.profiles.PinDialog(
        title = androidx.compose.ui.res.stringResource(tv.own.owntv.R.string.glcn_labs_code),
        onSubmit = { code -> Labs.submit(context, code) },
        onDismiss = { Labs.dismiss() },
    )
}
