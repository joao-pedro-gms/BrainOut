// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
// Estados de feedback da ProjectDetail (E2.8): loader centralizado,
// banner de erro com retry/dispensar, card de "sem tarefas" e
// resolução da chave canônica do ViewModel para string localizada.
// Espelha `HomeStates` em :feature:projects/ui/home.

package pucgo.joaopedrogmsilva.brainout.feature.projects.ui.projectdetail

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoEmptyState
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoErrorBanner
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoLoadingState
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSizes
import pucgo.joaopedrogmsilva.brainout.feature.projects.R

/**
 * Loader centralizado da ProjectDetail (E2.8). A receita (spinner +
 * texto + altura mínima) é o `NeoLoadingState` do `:core:ui` — o mesmo
 * da Home.
 */
@Composable
internal fun ProjectDetailLoadingState() {
    NeoLoadingState(
        text = stringResource(id = R.string.project_detail_loading_aria_label),
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(ProjectDetailTestTags.LOADING),
    )
}

/**
 * Banner de erro com retry/dispensar (E2.8). Espelha `HomeErrorBanner`
 * em estrutura visual.
 *
 * DEF-26: o erro chega **tipado** ([ProjectDetailError]) e o texto sai
 * de [resolveProjectDetailMessage] — a falha de escrita (título vazio,
 * RN02) não é mais escondida atrás de "falha ao carregar".
 */
@Composable
internal fun ProjectDetailErrorBanner(
    error: ProjectDetailError,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    NeoErrorBanner(
        message = resolveProjectDetailMessage(error),
        onRetry = onRetry,
        onDismiss = onDismiss,
    )
}

/** Card exibido quando a lista de tarefas está vazia. */
@Composable
internal fun EmptyTasksCard() {
    // O esqueleto do cartão de estado vazio é o `NeoEmptyState` do
    // `:core:ui` — o mesmo das três empty states da Home. A régua de
    // contraste da fronteira (`outline` puro, 16.10:1 / 15.95:1) mora
    // lá (DEF-22), não aqui.
    NeoEmptyState(
        title = stringResource(id = R.string.project_detail_empty_title),
        body = stringResource(id = R.string.project_detail_empty_body),
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = NeoSizes.emptyStateMinHeight),
    )
}

/**
 * Resolve o erro do [ProjectDetailViewModel] para o texto localizado.
 *
 * O ViewModel entrega o **tipo** do erro ([ProjectDetailError]); aqui a
 * escolha do texto em pt/en. Antes o tipo era deduzido comparando a
 * mensagem em português — inclusive extraindo o limite de tarefas por
 * prefixo/sufixo —, o que quebrava se o texto mudasse.
 */
@Composable
internal fun resolveProjectDetailMessage(error: ProjectDetailError): String =
    when (error) {
        ProjectDetailError.LoadFailed ->
            stringResource(id = R.string.project_detail_error_load_failed)
        ProjectDetailError.EmptyTitle ->
            stringResource(id = R.string.project_detail_error_empty_title)
        ProjectDetailError.InvalidTitle ->
            stringResource(id = R.string.project_detail_error_invalid_title)
        ProjectDetailError.StaleState ->
            stringResource(id = R.string.project_detail_error_stale_state)
        ProjectDetailError.InvalidTransition ->
            stringResource(id = R.string.project_detail_error_invalid_transition)
        ProjectDetailError.PriorityLocked ->
            stringResource(id = R.string.project_detail_error_priority_locked_on_done)
        ProjectDetailError.ProjectNotFound ->
            stringResource(id = R.string.project_detail_error_project_not_found)
        is ProjectDetailError.TaskLimitReached ->
            stringResource(id = R.string.project_detail_error_task_limit, error.limit)
        ProjectDetailError.PermissionDenied ->
            stringResource(id = R.string.project_detail_error_permission_denied)
        ProjectDetailError.ActionFailed ->
            stringResource(id = R.string.project_detail_error_action_failed)
    }
