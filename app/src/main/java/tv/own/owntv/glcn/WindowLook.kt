package tv.own.owntv.glcn

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.tv.material3.Text
import tv.own.owntv.BuildConfig
import tv.own.owntv.R
import tv.own.owntv.ui.theme.StageColors
import tv.own.owntv.ui.theme.mpx
import tv.own.owntv.ui.theme.stageText

/**
 * glcn: the window redesign ("Cristal cálido", Dec 2026), switchable in the BETA only (More › About) so the new and the
 * previous look can be compared on the same box without reinstalling. A stable build always draws the new look; to go back
 * for good, the previous code is kept on the `antes-rediseno-ventanas` branch. Read once at start, then held as state so
 * flipping it redraws every open screen.
 */
object WindowLook {
    private const val PREFS = "glcn_window_look"
    private const val KEY = "previous"

    /** True = the redesigned windows. */
    var isNew by mutableStateOf(true)
        private set

    fun load(ctx: Context) {
        isNew = !(BuildConfig.GLCN_BETA && ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false))
    }

    fun toggle(ctx: Context) {
        isNew = !isNew
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, !isNew).apply()
    }
}

/**
 * The foot of a redesigned window: the remote's keys that work here, as small key caps with a word each.
 * [move] = ◀ ▶ for a row of buttons, ▲ ▼ for a list; null leaves it out.
 */
@Composable
fun WindowKeyHints(move: String?, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Column(modifier.fillMaxWidth().padding(top = 22.mpx)) {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(1.mpx).background(StageColors.Ink.copy(alpha = 0.08f)))
        Row(
            Modifier.fillMaxWidth().padding(top = 14.mpx),
            horizontalArrangement = Arrangement.spacedBy(22.mpx),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KeyHint(stringResource(R.string.glcn_key_ok), stringResource(R.string.glcn_keys_choose))
            if (move != null) KeyHint(move, stringResource(R.string.glcn_keys_move))
            KeyHint(stringResource(R.string.glcn_key_back), stringResource(R.string.glcn_keys_close))
        }
    }
}

@Composable
private fun KeyHint(key: String, what: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.mpx), verticalAlignment = Alignment.CenterVertically) {
        Text(
            key, style = stageText(13, 800), color = StageColors.Body, maxLines = 1,
            modifier = Modifier.background(StageColors.Ink.copy(alpha = 0.10f), RoundedCornerShape(6.mpx)).padding(horizontal = 8.mpx, vertical = 2.mpx),
        )
        Text(what, style = stageText(13, 700), color = StageColors.Dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
