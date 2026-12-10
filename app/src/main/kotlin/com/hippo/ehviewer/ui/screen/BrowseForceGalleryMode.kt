package com.hippo.ehviewer.ui.screen

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.ehviewer.core.i18n.R

/**
 * Force-gallery mode for browse screens: tapping a folder or archive opens it directly
 * in the reader as a gallery, regardless of how the scanner classified it.
 *
 * Global singleton so the mode survives navigation (enter folder → reader → back) and
 * stays on until the user explicitly taps the button again. Never auto-cleared.
 */
@Stable
object BrowseForceGalleryModeState {
    var active by mutableStateOf(false)
        private set

    fun toggle() {
        active = !active
    }
}

@Composable
fun rememberBrowseForceGalleryModeState(): BrowseForceGalleryModeState =
    BrowseForceGalleryModeState // singleton; remember() not needed

/**
 * Top-bar force-gallery toggle, left of the delete action.
 *
 * One tap arms/disarms — no confirmation, matching the "special mode" request. While
 * active the icon is tinted with the primary colour so the state is unmistakable.
 */
@Composable
fun BrowseForceGalleryModeAction() {
    IconButton(
        onClick = { BrowseForceGalleryModeState.toggle() },
        shapes = IconButtonDefaults.shapes(),
    ) {
        Icon(
            imageVector = Icons.Default.PhotoLibrary,
            contentDescription = stringResource(R.string.browse_force_gallery_mode),
            tint = if (BrowseForceGalleryModeState.active) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}
