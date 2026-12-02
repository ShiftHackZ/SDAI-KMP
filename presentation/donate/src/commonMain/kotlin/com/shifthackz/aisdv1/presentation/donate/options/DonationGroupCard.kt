package com.shifthackz.aisdv1.presentation.donate.options

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.domain.entity.DonationGroup
import com.shifthackz.aisdv1.domain.entity.DonationOptionKind
import com.shifthackz.aisdv1.presentation.components.widget.action.PrimaryButton
import com.shifthackz.aisdv1.presentation.components.widget.surface.PlatformSurface

/**
 * Keeps the receiving network, accepted assets and exact destination together in one readable card.
 *
 * @param group Published network group with available payment choices.
 * @param processIntent Selects a catalog choice by its stable identifier.
 * @param modifier Layout modifiers for the outer card.
 * @author Dmitriy Moroz
 */
@Composable
internal fun DonationGroupCard(
    group: DonationGroup,
    processIntent: (DonationOptionsIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlatformSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(group.title, style = MaterialTheme.typography.titleLarge)
            if (group.network.isNotBlank()) {
                Text(
                    Localization.string("donate_network_label", group.network),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            group.options.forEach { option ->
                if (option.assets.isNotEmpty()) {
                    DonationAssets(option.assets)
                } else {
                    Text(option.label, style = MaterialTheme.typography.titleMedium)
                }
                option.address?.let { address ->
                    SelectionContainer {
                        Text(
                            address,
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
                PrimaryButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { processIntent(DonationOptionsIntent.SelectOption(option.id)) },
                ) {
                    if (option.kind == DonationOptionKind.CRYPTO) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        if (option.kind == DonationOptionKind.CRYPTO) Localization.string("donate_copy_address")
                        else option.label
                    )
                }
            }
        }
    }
}
