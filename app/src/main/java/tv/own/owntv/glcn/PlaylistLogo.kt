package tv.own.owntv.glcn

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import coil3.compose.AsyncImage
import tv.own.owntv.R
import tv.own.owntv.core.database.dao.ChannelDao
import tv.own.owntv.core.database.entity.ChannelLogoProjection
import tv.own.owntv.core.database.entity.SourceEntity
import tv.own.owntv.core.repository.SourceGlcnPrefs
import tv.own.owntv.ui.components.OwnTVIcon
import tv.own.owntv.ui.components.TextInputDialog
import tv.own.owntv.ui.stage.StagePopup
import tv.own.owntv.ui.stage.StagePopupDivider
import tv.own.owntv.ui.stage.StagePopupIcon
import tv.own.owntv.ui.stage.StagePopupOption
import tv.own.owntv.ui.stage.StagePopupRadio
import tv.own.owntv.ui.theme.mpx

/** glcn: the most channel logos offered at once; a search narrows a long playlist. */
private const val LOGO_CHOICES = 160

/**
 * glcn: Playlists › a playlist › Logo — the picture that marks it in the playlist switcher and on its rows. Automatic
 * (its initial, or the service's own logo when the name says it), one of its own channels' logos (a Movistar list can
 * wear its Movistar Plus+ channel's), or any image address. Kept on this device ([SourceGlcnPrefs.logo]).
 */
@Composable
internal fun PlaylistLogoPicker(src: SourceEntity, onDismiss: () -> Unit) {
    val dao = org.koin.compose.koinInject<ChannelDao>()
    val version by SourceGlcnPrefs.version.collectAsState()
    val chosen = remember(version, src.id) { SourceGlcnPrefs.logo(src.id) }
    var query by remember { mutableStateOf("") }
    var logos by remember { mutableStateOf<List<ChannelLogoProjection>?>(null) }
    var askAddress by remember { mutableStateOf(false) }
    var askSearch by remember { mutableStateOf(false) }
    LaunchedEffect(src.id) { logos = runCatching { dao.logosForSource(src.id, 2_000) }.getOrDefault(emptyList()) }
    val shown = remember(logos, query) {
        val all = logos.orEmpty()
        val q = query.trim()
        (if (q.isEmpty()) all else all.filter { it.name.contains(q, ignoreCase = true) }).take(LOGO_CHOICES)
    }

    StagePopup(onDismiss = onDismiss, title = stringResource(R.string.glcn_src_logo), eyebrow = src.name, width = 760.mpx) {
        StagePopupOption(
            stringResource(R.string.glcn_src_logo_auto), subtitle = stringResource(R.string.glcn_src_logo_auto_line),
            chosen = chosen == null,
            onClick = { SourceGlcnPrefs.setLogo(src.id, null); onDismiss() },
            leading = { StagePopupRadio(chosen == null, it) },
        )
        StagePopupOption(
            stringResource(R.string.glcn_src_logo_address),
            value = chosen?.takeIf { url -> logos.orEmpty().none { it.logoUrl == url } },
            onClick = { askAddress = true },
            leading = { StagePopupIcon(OwnTVIcon.IMAGE) },
        )
        StagePopupDivider()
        StagePopupOption(
            stringResource(R.string.glcn_src_logo_search), value = query.ifBlank { null },
            onClick = { askSearch = true },
            leading = { StagePopupIcon(OwnTVIcon.SEARCH) },
        )
        if (logos != null && shown.isEmpty()) {
            StagePopupOption(stringResource(R.string.glcn_src_logo_none), onClick = {}, enabled = false)
        }
        shown.forEach { logo ->
            StagePopupOption(
                logo.name, chosen = chosen == logo.logoUrl,
                onClick = { SourceGlcnPrefs.setLogo(src.id, logo.logoUrl); onDismiss() },
                leading = { focused ->
                    StagePopupRadio(chosen == logo.logoUrl, focused)
                    Box(Modifier.padding(start = 10.mpx).size(64.mpx, 40.mpx), contentAlignment = Alignment.Center) {
                        AsyncImage(model = logo.logoUrl, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.size(64.mpx, 40.mpx))
                    }
                },
            )
        }
    }

    if (askAddress) {
        TextInputDialog(
            title = stringResource(R.string.glcn_src_logo_address),
            initial = chosen.orEmpty(),
            label = stringResource(R.string.glcn_src_logo_address),
            onConfirm = { url -> SourceGlcnPrefs.setLogo(src.id, url.ifBlank { null }); askAddress = false; onDismiss() },
            onDismiss = { askAddress = false },
        )
    }
    if (askSearch) {
        TextInputDialog(
            title = stringResource(R.string.glcn_src_logo_search),
            initial = query,
            label = stringResource(R.string.glcn_src_logo_search),
            onConfirm = { q -> query = q; askSearch = false },
            onDismiss = { askSearch = false },
        )
    }
}

/** glcn: a playlist's chosen logo, fitted into its tile. */
@Composable
internal fun PlaylistLogoImage(url: String, modifier: Modifier = Modifier) {
    AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Fit, modifier = modifier)
}
