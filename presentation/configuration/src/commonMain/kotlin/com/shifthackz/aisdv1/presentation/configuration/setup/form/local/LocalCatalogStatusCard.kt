package com.shifthackz.aisdv1.presentation.configuration.setup.form.local

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.presentation.components.widget.catalog.CatalogStatusCard
import com.shifthackz.aisdv1.presentation.configuration.setup.LocalCatalogStatus

/**
 * Supplies model-specific copy to the shared catalog feedback and retry component.
 *
 * @param status Refresh outcome; READY represents a successfully loaded empty catalog.
 * @param isRefreshing Whether this provider is refreshing without discarding usable models.
 * @param onRetry Requests this provider's catalog again.
 * @param modifier Placement beside the affected model list.
 * @author Dmitriy Moroz
 */
@Composable
internal fun LocalCatalogStatusCard(
    status: LocalCatalogStatus,
    isRefreshing: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasFailed = status == LocalCatalogStatus.ERROR
    CatalogStatusCard(
        title = Localization.string(if (hasFailed) "local_catalog_error_title" else "local_catalog_empty_title"),
        message = Localization.string(if (hasFailed) "local_catalog_error_body" else "local_catalog_empty_body"),
        hasFailed = hasFailed,
        isRefreshing = isRefreshing,
        onRetry = onRetry,
        modifier = modifier,
    )
}
