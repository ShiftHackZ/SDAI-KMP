package com.shifthackz.aisdv1.presentation.donate.preview

import android.content.res.Configuration
import com.shifthackz.aisdv1.core.localization.Localization
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.shifthackz.aisdv1.presentation.donate.DonateState

/**
 * Displays every payment, retry and supporter scenario in light and dark application palettes.
 *
 * @param scenario Named content snapshot supplied by the preview picker.
 * @author Dmitriy Moroz
 */
@Preview(name = "Donate · Light", group = "Donate states", widthDp = 360, heightDp = 800)
@Preview(
    name = "Donate · Dark", group = "Donate states", widthDp = 360, heightDp = 800,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun DonateStatesPreview(
    @PreviewParameter(DonatePreviewParameterProvider::class) scenario: DonatePreviewCase,
) {
    DonatePreview(scenario)
}

/**
 * Displays donation content at compact, wide and enlarged-text sizes.
 *
 * @author Dmitriy Moroz
 */
@Preview(name = "Compact · Light", group = "Donate sizes", widthDp = 320, heightDp = 640)
@Preview(
    name = "Compact · Dark", group = "Donate sizes", widthDp = 320, heightDp = 640,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Preview(name = "Landscape", group = "Donate sizes", widthDp = 800, heightDp = 360)
@Preview(name = "Tablet", group = "Donate sizes", widthDp = 756, heightDp = 1024)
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
            "Mixed supporters",
            DonateState(
                isLoadingSupporters = false,
                isLoadingOptions = false,
                supporters = DonatePreviewFixtures.mixed,
                donationGroups = DonatePreviewFixtures.paymentGroups
            ),
        )
    )
}

/**
 * Displays acknowledgements at the same compact, tablet and large-text sizes as payment choices.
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
@Preview(name = "Supporters landscape", group = "Donate sizes", widthDp = 800, heightDp = 360)
@Preview(name = "Supporters tablet", group = "Donate sizes", widthDp = 756, heightDp = 1024)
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
            DonateState(
                isSupportersTab = true,
                isLoadingSupporters = false,
                isLoadingOptions = false,
                supporters = DonatePreviewFixtures.mixed,
                donationGroups = DonatePreviewFixtures.paymentGroups
            ),
        )
    )
}

/**
 * Shows clipboard feedback over the payment list so confirmation does not consume its height.
 *
 * @author Dmitriy Moroz
 */
@Preview(name = "Copy confirmation", group = "Donate feedback", widthDp = 360, heightDp = 800)
@Preview(
    name = "Copy confirmation dark",
    group = "Donate feedback",
    widthDp = 360,
    heightDp = 800,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun DonateCopyConfirmationPreview() {
    DonatePreview(
        DonatePreviewCase(
            "Copied", DonateState(
                isLoadingOptions = false,
                isLoadingSupporters = false,
                donationGroups = DonatePreviewFixtures.paymentGroups
            )
        ),
        snackbarMessage = Localization.string("donate_address_copied"),
    )
}
