// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
// Cartões de taxa de conclusão (semanal + global) - extraído de DashboardScreen.kt
package pucgo.joaopedrogmsilva.brainout.feature.tasks.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.LocalNeoWindowInfo
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSpacing
import pucgo.joaopedrogmsilva.brainout.feature.tasks.R

private const val MAX_SIDE_BY_SIDE_FONT_SCALE = 1.3f

/** Altura mínima dos cartões de taxa — maiores que os de contagem pela tipografia do percentual. */
private val RATE_CARD_MIN_HEIGHT: Dp = 96.dp

@Composable
internal fun CompletionRateCards(
    weeklyPercent: Int,
    overallPercent: Int,
    totalTasks: Int,
) {
    val showSideBySide =
        LocalNeoWindowInfo.current.isWide &&
            !LocalNeoWindowInfo.current.forceSingleColumn &&
            LocalConfiguration.current.fontScale <= MAX_SIDE_BY_SIDE_FONT_SCALE
    val unavailableRate = stringResource(id = R.string.dashboard_rate_unavailable)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(NeoSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(NeoSpacing.sm),
        maxItemsInEachRow = if (showSideBySide) 2 else 1,
    ) {
        MetricCard(
            value =
                if (totalTasks > 0) {
                    stringResource(id = R.string.dashboard_rate_percent, weeklyPercent)
                } else {
                    unavailableRate
                },
            caption = stringResource(id = R.string.dashboard_weekly_rate_title),
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            testTag = DashboardTestTags.WEEKLY_RATE_CARD,
            modifier = Modifier.weight(1f),
            minHeight = RATE_CARD_MIN_HEIGHT,
            valueStyle = MaterialTheme.typography.headlineSmall,
        )
        MetricCard(
            value =
                if (totalTasks > 0) {
                    stringResource(id = R.string.dashboard_rate_percent, overallPercent)
                } else {
                    unavailableRate
                },
            caption = stringResource(id = R.string.dashboard_overall_rate_title),
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            testTag = DashboardTestTags.OVERALL_RATE_CARD,
            modifier = Modifier.weight(1f),
            minHeight = RATE_CARD_MIN_HEIGHT,
            valueStyle = MaterialTheme.typography.headlineSmall,
        )
    }
}
