package com.shifthackz.aisdv1.presentation.donate.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.shifthackz.aisdv1.presentation.donate.DonateScreenTab
import com.shifthackz.aisdv1.presentation.donate.options.DonationOptionsState
import com.shifthackz.aisdv1.presentation.donate.supporters.SupportersState

/**
 * Shows independently owned tab snapshots across the application palettes.
 *
 * @param scenario Named data-only preview snapshot.
 * @author Dmitriy Moroz
 */
@Preview(name = "Donate light", group = "Donate states", widthDp = 360, heightDp = 800)
@Preview(
    name = "Donate dark",
    group = "Donate states",
    widthDp = 360,
    heightDp = 800,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun DonateStatesPreview(@PreviewParameter(DonatePreviewParameterProvider::class) scenario: DonatePreviewCase) {
    DonatePreview(scenario)
}

/**
 * Shows external options at compact, tablet and enlarged-text sizes.
 *
 * @author Dmitriy Moroz
 */
@Preview(name = "Compact", group = "Donate sizes", widthDp = 320, heightDp = 640)
@Preview(name = "Tablet", group = "Donate sizes", widthDp = 756, heightDp = 1024)
@Preview(name = "Landscape", group = "Donate sizes", widthDp = 800, heightDp = 360)
@Preview(
    name = "Large text",
    group = "Donate sizes",
    widthDp = 360,
    heightDp = 800,
    fontScale = 1.5f
)
@Composable
private fun DonateSizesPreview() {
    DonatePreview(
        DonatePreviewCase(
            "Payment choices",
            options = DonationOptionsState(
                isLoadingOptions = false,
                donationGroups = DonatePreviewFixtures.paymentGroups
            )
        )
    )
}

/**
 * Shows acknowledgements using only the supporter tab snapshot.
 *
 * @author Dmitriy Moroz
 */
@Preview(name = "Supporters compact", group = "Donate sizes", widthDp = 320, heightDp = 640)
@Preview(
    name = "Supporters dark",
    group = "Donate sizes",
    widthDp = 360,
    heightDp = 800,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Preview(name = "Supporters tablet", group = "Donate sizes", widthDp = 756, heightDp = 1024)
@Preview(name = "Supporters landscape", group = "Donate sizes", widthDp = 800, heightDp = 360)
@Preview(
    name = "Supporters large text",
    group = "Donate sizes",
    widthDp = 360,
    heightDp = 800,
    fontScale = 1.5f
)
@Composable
private fun DonateSupportersSizesPreview() {
    DonatePreview(
        DonatePreviewCase(
            "Mixed supporters",
            DonateScreenTab.SUPPORTERS,
            supporters = SupportersState(false, DonatePreviewFixtures.mixed)
        )
    )
}
