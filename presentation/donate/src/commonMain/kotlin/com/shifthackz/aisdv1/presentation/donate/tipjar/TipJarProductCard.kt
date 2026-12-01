package com.shifthackz.aisdv1.presentation.donate.tipjar

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.domain.entity.IapProduct
import com.shifthackz.aisdv1.domain.entity.TipProducts
import com.shifthackz.aisdv1.presentation.components.widget.action.PrimaryButton
import com.shifthackz.aisdv1.presentation.components.widget.surface.PlatformSurface
import com.shifthackz.aisdv1.presentation.donate.generated.resources.Res
import com.shifthackz.aisdv1.presentation.donate.generated.resources.tip_small
import com.shifthackz.aisdv1.presentation.donate.generated.resources.tip_medium
import com.shifthackz.aisdv1.presentation.donate.generated.resources.tip_large
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/**
 * Pairs a tip's bundled illustration with store-localized metadata and its platform purchase action.
 * Artwork follows product identity so incomplete store catalogs keep the correct level illustration.
 *
 * @param product Store-provided title, description and formatted price for one support level.
 * @param isEnabled Whether product discovery and native payment permit a new purchase.
 * @param onPurchase Requests this product through the owning screen's intent handler.
 * @param modifier Bounds of the complete support card.
 * @author Dmitriy Moroz
 */
@Composable
internal fun TipJarProductCard(
    product: IapProduct,
    isEnabled: Boolean,
    onPurchase: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PlatformSurface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(
            Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                tipArtwork(product.productId)?.let { artwork ->
                    Image(
                        painter = painterResource(artwork),
                        contentDescription = null,
                        modifier = Modifier.size(80.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(product.title, style = MaterialTheme.typography.headlineSmall)
                    if (product.description.isNotBlank()) Text(product.description)
                }
            }
            PrimaryButton(
                onClick = onPurchase,
                isEnabled = isEnabled,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(product.formattedPrice) }
        }
    }
}

/**
 * Resolves support artwork against canonical product order rather than the visible catalog position.
 *
 * @param productId Store identifier whose support level is being illustrated.
 * @author Dmitriy Moroz
 */
private fun tipArtwork(productId: String): DrawableResource? =
    when (TipProducts.ids.indexOf(productId)) {
        0 -> Res.drawable.tip_small
        1 -> Res.drawable.tip_medium
        2 -> Res.drawable.tip_large
        else -> null
    }
