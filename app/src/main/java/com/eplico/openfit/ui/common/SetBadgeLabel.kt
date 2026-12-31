package com.eplico.openfit.ui.common

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.eplico.openfit.core.SetBadge
import com.eplico.openfit.core.SetValues
import com.eplico.openfit.core.WeightMath

/** Indent of a drop set under the set it carries on from. */
val DropSetIndent = 20.dp

/** The small label in front of a set: its number, or W (warm-up), D (drop), F (to failure), C (cool-down). */
@Composable
fun SetBadgeLabel(badge: SetBadge, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (badge.text) {
        "D" -> colors.tertiaryContainer to colors.onTertiaryContainer
        "F" -> colors.errorContainer to colors.onErrorContainer
        "W", "C" -> colors.surfaceVariant to colors.onSurfaceVariant
        else -> colors.secondaryContainer to colors.onSecondaryContainer
    }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = container,
        contentColor = content,
        modifier = modifier
            .width(28.dp)
            .semantics { contentDescription = badge.description },
    ) {
        Text(
            badge.text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 2.dp),
        )
    }
}

/** "50 kg machine + 100 kg plates" for a machine + plates set, else null. */
fun machineBreakdown(set: SetValues): String? {
    if (set.machineWeight <= 0.0) return null
    return "${WeightMath.formatWeight(set.machineWeight, set.unit)} machine + ${WeightMath.formatWeight(set.plateWeight, set.unit)} plates"
}
