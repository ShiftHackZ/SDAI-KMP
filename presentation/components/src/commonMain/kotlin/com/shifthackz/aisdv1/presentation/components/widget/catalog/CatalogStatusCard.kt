package com.shifthackz.aisdv1.presentation.components.widget.catalog

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.presentation.components.widget.feedback.FeedbackCard

/**
 * Presents catalog error or empty feedback with one consistent platform retry action.
 *
 * @param title Contextual heading describing the unavailable or empty content.
 * @param message Explanation displayed below the heading.
 * @param hasFailed Whether the card represents a failed refresh rather than an empty publication.
 * @param isRefreshing Whether retry is active; the action stays visible and disabled with a loading label.
 * @param onRetry Requests the same catalog again without discarding existing usable content.
 * @param modifier Bounds of the complete feedback card.
 * @author Dmitriy Moroz
 */
@Composable
fun CatalogStatusCard(
    title: String,
    message: String,
    hasFailed: Boolean,
    isRefreshing: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FeedbackCard(
        title = title,
        message = message,
        icon = if (hasFailed) Icons.Outlined.CloudOff else Icons.Outlined.Inventory2,
        actionLabel = Localization.string(if (isRefreshing) "loading" else "retry"),
        onAction = onRetry,
        modifier = modifier,
        isActionEnabled = !isRefreshing,
        iconTint = if (hasFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
    )
}
