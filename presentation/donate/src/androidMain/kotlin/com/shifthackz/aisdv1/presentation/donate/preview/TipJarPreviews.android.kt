package com.shifthackz.aisdv1.presentation.donate.preview

import android.content.res.Configuration
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.shifthackz.aisdv1.presentation.components.theme.global.AiSdAppTheme
import com.shifthackz.aisdv1.presentation.components.theme.global.AiSdAppThemeState
import com.shifthackz.aisdv1.presentation.donate.tipjar.TipJarContent
import com.shifthackz.aisdv1.presentation.donate.tipjar.tipJarStrings

/**
 * Renders tip loading, store failure, payment progress and acknowledgement in the application theme.
 *
 * @param scenario Named store snapshot without native payment actions.
 * @author Dmitriy Moroz
 */
@Preview(name = "Tip jar light", group = "Donate tips", widthDp = 360, heightDp = 800)
@Preview(
    name = "Tip jar dark",
    group = "Donate tips",
    widthDp = 360,
    heightDp = 800,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Preview(name = "Tip jar compact", group = "Donate tips", widthDp = 320, heightDp = 640)
@Preview(name = "Tip jar tablet", group = "Donate tips", widthDp = 756, heightDp = 1024)
@Preview(name = "Tip jar landscape", group = "Donate tips", widthDp = 800, heightDp = 360)
@Preview(
    name = "Tip jar large text",
    group = "Donate tips",
    widthDp = 360,
    heightDp = 800,
    fontScale = 1.5f
)
@Composable
private fun TipJarPreview(@PreviewParameter(TipJarPreviewParameterProvider::class) scenario: TipJarPreviewCase) {
    AiSdAppTheme(
        state = AiSdAppThemeState(
            shouldUseSystemDarkTheme = false,
            isDarkTheme = isSystemInDarkTheme(),
            shouldUseSystemColorPalette = false,
        ),
        applySystemBars = false,
    ) {
        Surface(color = MaterialTheme.colorScheme.background) {
            TipJarContent(scenario.state, tipJarStrings(), rememberLazyListState(), false, {})
        }
    }
}
