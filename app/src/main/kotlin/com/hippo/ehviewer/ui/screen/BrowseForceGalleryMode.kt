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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.ehviewer.core.i18n.R

/**
 * Force-gallery mode for browse screens: the next tap on a folder or archive opens it
 * directly in the reader as a gallery, regardless of how the scanner classified it.
 *
 * Deliberately not persisted — an armed mode that survives process death and opens the
 * reader on first tap is a footgun. The browser resets it on path change.
 */
@Stable
class BrowseForceGalleryModeState {
    var active by mutableStateOf(false)
        private set

    fun toggle() {
        active = !active
    }

    fun exit() {
        active = false
    }

    /** @return true when the event was consumed (exit mode, no navigation). */
    fun handleBack(): Boolean {
        if (!active) return false
        exit()
        return true
    }
}

@Composable
fun rememberBrowseForceGalleryModeState(): BrowseForceGalleryModeState =
    remember { BrowseForceGalleryModeState() }

/**
 * Top-bar force-gallery toggle, left of the delete action.
 *
 * One tap arms/disarms — no confirmation, matching the "special mode" request. While
 * active the icon is tinted with the primary colour so the state is unmistakable.
 */
@Composable
fun BrowseForceGalleryModeAction(state: BrowseForceGalleryModeState) {
    IconButton(
        onClick = { state.toggle() },
        shapes = IconButtonDefaults.shapes(),
    ) {
        Icon(
            imageVector = Icons.Default.PhotoLibrary,
            contentDescription = stringResource(R.string.browse_force_gallery_mode),
            tint = if (state.active) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}
