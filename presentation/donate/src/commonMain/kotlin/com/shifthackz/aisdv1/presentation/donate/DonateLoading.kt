package com.shifthackz.aisdv1.presentation.donate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.core.extensions.shimmer
import com.shifthackz.aisdv1.presentation.components.widget.surface.PlatformSurface

/**
 * Reserves themed card space with the shared shimmer animation while a tab loads its first content.
 *
 * @param isSupporters Whether to show compact acknowledgement rows instead of payment destination cards.
 * @param loadingDescription Localized loading announcement for the placeholder collection.
 * @param modifier Bounds of the loading collection.
 * @author Dmitriy Moroz
 */
@Composable
internal fun DonateLoading(
    isSupporters: Boolean,
    loadingDescription: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().semantics {
            contentDescription = loadingDescription
            progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
        },
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        repeat(if (isSupporters) 6 else 3) {
            PlatformSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(if (isSupporters) 16.dp else 20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Column(
                    Modifier.padding(if (isSupporters) 12.dp else 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        Modifier.fillMaxWidth(0.45f).height(24.dp).clip(RoundedCornerShape(8.dp))
                            .shimmer()
                    )
                    Box(
                        Modifier.fillMaxWidth(0.6f).height(16.dp).clip(RoundedCornerShape(8.dp))
                            .shimmer()
                    )
                    if (!isSupporters) {
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            repeat(3) { Box(Modifier.size(28.dp).clip(CircleShape).shimmer()) }
                        }
                    }
                    Box(
                        Modifier.fillMaxWidth().height(18.dp).clip(RoundedCornerShape(8.dp))
                            .shimmer()
                    )
                    if (!isSupporters) {
                        Box(
                            Modifier.fillMaxWidth(0.8f).height(18.dp).clip(RoundedCornerShape(8.dp))
                                .shimmer()
                        )
                        Box(
                            Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(24.dp))
                                .shimmer()
                        )
                    }
                }
            }
        }
    }
}
