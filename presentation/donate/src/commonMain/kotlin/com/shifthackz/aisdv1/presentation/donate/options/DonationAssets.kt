package com.shifthackz.aisdv1.presentation.donate.options

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shifthackz.aisdv1.domain.entity.DonationAsset
import com.shifthackz.aisdv1.presentation.donate.generated.resources.Res
import com.shifthackz.aisdv1.presentation.donate.generated.resources.crypto_btc
import com.shifthackz.aisdv1.presentation.donate.generated.resources.crypto_eth
import com.shifthackz.aisdv1.presentation.donate.generated.resources.crypto_usdt
import com.shifthackz.aisdv1.presentation.donate.generated.resources.crypto_usdc
import com.shifthackz.aisdv1.presentation.donate.generated.resources.crypto_bnb
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/**
 * Wraps accepted currency tickers with untinted vector artwork that works offline on both platforms.
 *
 * @param assets Currencies in catalog order; an unknown icon never hides its ticker.
 * @param modifier Bounds and placement of the wrapping asset row.
 * @author Dmitriy Moroz
 */
@Composable
internal fun DonationAssets(assets: List<DonationAsset>, modifier: Modifier = Modifier) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        assets.forEach { asset ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                currencyDrawable(asset.icon)?.let { resource ->
                    Image(
                        painterResource(resource),
                        contentDescription = null,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text(asset.symbol, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/**
 * Resolves only known bundled artwork, leaving future catalog icons optional.
 *
 * @param icon Stable identifier from the public payment catalog.
 * @author Dmitriy Moroz
 */
private fun currencyDrawable(icon: String): DrawableResource? = when (icon) {
    "btc" -> Res.drawable.crypto_btc
    "eth" -> Res.drawable.crypto_eth
    "usdt" -> Res.drawable.crypto_usdt
    "usdc" -> Res.drawable.crypto_usdc
    "bnb" -> Res.drawable.crypto_bnb
    else -> null
}
