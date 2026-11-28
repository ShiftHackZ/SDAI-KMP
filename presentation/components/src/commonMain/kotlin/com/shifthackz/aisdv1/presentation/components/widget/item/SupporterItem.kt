package com.shifthackz.aisdv1.presentation.components.widget.item

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.shifthackz.aisdv1.core.localization.Localization
import com.shifthackz.aisdv1.presentation.components.platform.date.formatLocalizedDate
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shifthackz.aisdv1.domain.entity.Supporter

/**
 * Shows a supporter's name, initial, localized donation date and optional message.
 * The name wraps in the available width while the date remains on one line.
 *
 * @param modifier Layout modifiers for the supporter card content.
 * @param supporter Supporter record; null renders an empty placeholder layout.
 *
 * @author Dmitriy Moroz
 */
@Composable
fun SupporterItem(
    modifier: Modifier = Modifier,
    supporter: Supporter? = null,
) {
    val languageCode = Localization.currentLanguageCode()
    val formattedDate = remember(supporter?.date, languageCode) {
        supporter?.date?.let { formatLocalizedDate(it, languageCode) }.orEmpty()
    }
    Column(
        modifier = modifier.padding(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val iconShape = CircleShape
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(MaterialTheme.colorScheme.onPrimary, iconShape)
                    .clip(iconShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = supporter?.name?.firstOrNull()?.uppercaseChar()?.toString().orEmpty(),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.W500,
                    fontSize = 16.sp,
                )
            }
            Text(
                modifier = Modifier.weight(1f),
                text = supporter?.name ?: "",
                fontWeight = FontWeight.W500,
                fontSize = 20.sp,
            )
            Text(
                text = formattedDate,
                maxLines = 1,
                softWrap = false,
                fontWeight = FontWeight.W400,
                fontSize = 14.sp,
            )
        }
        supporter?.message?.takeIf(String::isNotBlank)?.let { message ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                fontWeight = FontWeight.W300,
                lineHeight = 16.sp,
            )
        }
    }
}
