// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
// Estado vazio do Dashboard — extraído para reduzir o orquestrador.
// Mesmo padrão visual usado em TasksScreen e HomeScreen.

package pucgo.joaopedrogmsilva.brainout.feature.tasks.ui

import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoEmptyState
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSizes
import pucgo.joaopedrogmsilva.brainout.feature.tasks.R

@Composable
internal fun DashboardEmptyState(modifier: Modifier = Modifier) {
    NeoEmptyState(
        title = stringResource(id = R.string.dashboard_empty_title),
        body = stringResource(id = R.string.dashboard_empty_body),
        // Altura mínima (não fixa): com fontScale alto o cartão cresce
        // em vez de cortar o conteúdo — mesmo token do NeoLoadingState.
        modifier =
            modifier
                .heightIn(min = NeoSizes.emptyStateMinHeight)
                .testTag(DashboardTestTags.EMPTY),
        // O cartão do Painel centraliza o corpo; as listas mantêm o
        // alinhamento inicial herdado.
        bodyTextAlign = TextAlign.Center,
    )
}
