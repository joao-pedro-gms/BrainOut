// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
// Tela "Tarefas" (TasksScreen) — aba exibida quando o usuário seleciona
// o item "Tarefas" na bottom bar da HomeScreen. Lista todas as tarefas
// do owner ativo, agrupadas por projeto e com chips de status/prioridade.
//
// Marco E2.6 do ROADMAP.md.

package pucgo.joaopedrogmsilva.brainout.feature.tasks.ui

import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pucgo.joaopedrogmsilva.brainout.core.domain.model.Task
import pucgo.joaopedrogmsilva.brainout.core.domain.model.TaskPriority
import pucgo.joaopedrogmsilva.brainout.core.domain.model.TaskStatus
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoCard
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoDeadlineChip
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoEmptyState
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoErrorBanner
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoLoadingState
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoPriorityIndicator
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoPriorityLegend
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoTaskPriorityChip
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoTaskPriorityLabel
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoTaskStatusChip
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.BrainOutTheme
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.LocalNeoWindowInfo
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoLayout
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoMotion
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSizes
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSpacing
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.neoPageGutter
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.neoPriorityContainer
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.neoPriorityContent
import pucgo.joaopedrogmsilva.brainout.feature.tasks.R

/**
 * Tela "Tarefas" do BrainOut — listagem global das tarefas do owner
 * ativo, com join do nome do projeto para exibição inline.
 *
 * Renderização (E2.8 — estados de erro):
 * - `isLoading = true` e sem erro → `NeoLoadingState` (spinner + texto)
 *   centralizado.
 * - `errorMessage != null` → banner com "Tentar novamente" (prioridade sobre
 *   empty state para evitar lista vazia enganosa).
 * - lista vazia → cartão com mensagem explicando o que fazer.
 * - lista populada → lista de cards em coluna ou grade adaptativa, cada card exibe título,
 *   projeto, prioridade e status via chips.
 *
 * DEF-22 — a tela passou a usar `Scaffold` + [TasksTopBar]: antes ela não
 * tinha como sair, o título ficava sob a barra de status e a lista sob a
 * barra de gestos, porque `MainActivity` liga `enableEdgeToEdge()`.
 *
 * @param onBackClicked chamado pelo botão de voltar da [TasksTopBar].
 * @param viewModel injetado pelo Hilt; pode ser substituído por um
 *  fake nos `@Preview`/testes Compose.
 */
@Composable
fun TasksScreen(
    onBackClicked: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TasksViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TasksTopBar(
                titleRes = R.string.tasks_screen_title,
                onBackClicked = onBackClicked,
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        TasksContent(
            state = state,
            onRetry = viewModel::retry,
            onDismissError = viewModel::clearError,
            onPriorityFilter = viewModel::setPriorityFilter,
            onToggleSortByPriority = viewModel::toggleSortByPriority,
            modifier = Modifier.padding(innerPadding),
        )
    }
}

/**
 * Identificadores para testes de UI Compose.
 *
 * `LOADING`, `EMPTY` e `LIST` são aplicados em [TasksContent]: sem
 * eles, o teste de UI não tinha âncora para o estado da lista — as
 * chaves existiam, mas nada as usava.
 */
object TasksTestTags {
    const val LOADING: String = "tasks_loading"
    const val EMPTY: String = "tasks_empty"
    const val LIST: String = "tasks_list"

    // DEF-22 — a barra de topo com voltar é o que tira a tela do beco
    // sem saída; a tag dá ao teste um alvo para o clique.
    const val BACK_BUTTON: String = "tasks_back_button"

    // Filtro de prioridade e ordenação da lista (E2.7).
    const val PRIORITY_FILTER_ALL: String = "tasks_filter_all"
    const val PRIORITY_FILTER_PREFIX: String = "tasks_filter_priority_"
    const val SORT_BY_PRIORITY: String = "tasks_sort_by_priority"
}

@Composable
internal fun TasksContent(
    state: TasksUiState,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit = {},
    onDismissError: () -> Unit = {},
    onPriorityFilter: (TaskPriority?) -> Unit = {},
    onToggleSortByPriority: () -> Unit = {},
) {
    val windowInfo = LocalNeoWindowInfo.current
    val listModifier =
        modifier
            .fillMaxSize()
            .neoPageGutter(margin = windowInfo.margin, vertical = NeoSpacing.none)
            .testTag(TasksTestTags.LIST)

    if (windowInfo.isWide && !windowInfo.forceSingleColumn) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = NeoLayout.gridMinColumnWidth),
            modifier = listModifier,
            horizontalArrangement = Arrangement.spacedBy(NeoSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(NeoSpacing.sm),
            contentPadding = PaddingValues(vertical = NeoSpacing.sm),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                TasksFilterRow(
                    priorityFilter = state.priorityFilter,
                    sortByPriority = state.sortByPriority,
                    onPriorityFilter = onPriorityFilter,
                    onToggleSortByPriority = onToggleSortByPriority,
                )
            }
            // A legenda da rampa só faz sentido com linhas na lista —
            // em loading/erro/vazio ela explicaria cores que não estão
            // na tela.
            if (state.rows.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { NeoPriorityLegend() }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                TasksStateContent(state, onRetry, onDismissError)
            }
            if (!state.isLoading && state.errorMessage == null) {
                items(items = state.rows, key = { it.task.id }) { row ->
                    AnimatedTaskItem(row)
                }
            }
        }
    } else {
        LazyColumn(
            modifier = listModifier,
            verticalArrangement = Arrangement.spacedBy(NeoSpacing.sm),
            contentPadding = PaddingValues(vertical = NeoSpacing.sm),
        ) {
            item {
                TasksFilterRow(
                    priorityFilter = state.priorityFilter,
                    sortByPriority = state.sortByPriority,
                    onPriorityFilter = onPriorityFilter,
                    onToggleSortByPriority = onToggleSortByPriority,
                )
            }
            // Mesma regra da grade: legenda só com linhas na lista.
            if (state.rows.isNotEmpty()) {
                item { NeoPriorityLegend() }
            }
            item { HorizontalDivider(color = MaterialTheme.colorScheme.outline) }
            item { TasksStateContent(state, onRetry, onDismissError) }
            if (!state.isLoading && state.errorMessage == null) {
                items(items = state.rows, key = { it.task.id }) { row ->
                    AnimatedTaskItem(row)
                }
            }
        }
    }
}

/** Cartão de tarefa com a animação de entrada/saída/movimento da grade. */
@Composable
private fun LazyGridItemScope.AnimatedTaskItem(row: TaskRow) {
    Box(
        Modifier.animateItem(
            fadeInSpec = tween(NeoMotion.selection),
            fadeOutSpec = tween(NeoMotion.selection),
            placementSpec = tween(NeoMotion.selection),
        ),
    ) {
        TaskCard(row)
    }
}

/** Cartão de tarefa com a animação de entrada/saída/movimento da lista. */
@Composable
private fun LazyItemScope.AnimatedTaskItem(row: TaskRow) {
    Box(
        Modifier.animateItem(
            fadeInSpec = tween(NeoMotion.selection),
            fadeOutSpec = tween(NeoMotion.selection),
            placementSpec = tween(NeoMotion.selection),
        ),
    ) {
        TaskCard(row)
    }
}

/**
 * Linha de filtro/ordenação da lista global (E2.7): "Todas" + um
 * `FilterChip` por nível de prioridade (com o indicador da rampa
 * amarrado ao rótulo) + o toggle de ordenação por prioridade.
 *
 * O estado selecionado vem de [TasksUiState] — este composable é
 * stateless e repassa os cliques para o ViewModel.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TasksFilterRow(
    priorityFilter: TaskPriority?,
    sortByPriority: Boolean,
    onPriorityFilter: (TaskPriority?) -> Unit,
    onToggleSortByPriority: () -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(NeoSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(NeoSpacing.xs),
    ) {
        FilterChip(
            selected = priorityFilter == null,
            onClick = { onPriorityFilter(null) },
            label = { Text(text = stringResource(id = R.string.tasks_filter_all)) },
            modifier =
                Modifier
                    .testTag(TasksTestTags.PRIORITY_FILTER_ALL)
                    .heightIn(min = NeoSizes.touchMin),
        )
        TaskPriority.entries.forEach { priority ->
            FilterChip(
                selected = priorityFilter == priority,
                // Clicar no selecionado deseleciona — volta para
                // "Todas" sem exigir um toque no chip separado.
                onClick = {
                    onPriorityFilter(if (priorityFilter == priority) null else priority)
                },
                label = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NeoPriorityIndicator(priorityCode = priority.priorityCode)
                        Spacer(modifier = Modifier.width(NeoSpacing.xs))
                        Text(text = NeoTaskPriorityLabel(priority))
                    }
                },
                // Selecionado, o chip vira bloco da cor da rampa — a cor
                // é reforço; o rótulo com ícone continua sendo a pista
                // primária (WCAG 1.4.1).
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = neoPriorityContainer(priority.priorityCode),
                        selectedLabelColor = neoPriorityContent(priority.priorityCode),
                    ),
                modifier =
                    Modifier
                        .testTag(TasksTestTags.PRIORITY_FILTER_PREFIX + priority.priorityCode)
                        .heightIn(min = NeoSizes.touchMin),
            )
        }
        FilterChip(
            selected = sortByPriority,
            onClick = onToggleSortByPriority,
            label = { Text(text = stringResource(id = R.string.tasks_filter_sort_priority)) },
            modifier =
                Modifier
                    .testTag(TasksTestTags.SORT_BY_PRIORITY)
                    .heightIn(min = NeoSizes.touchMin),
        )
    }
}

@Composable
private fun TasksStateContent(
    state: TasksUiState,
    onRetry: () -> Unit,
    onDismissError: () -> Unit,
) {
    when {
        state.errorMessage != null -> TasksErrorBanner(state.errorMessage, onRetry, onDismissError)
        state.isLoading -> {
            val loadingLabel = stringResource(id = R.string.tasks_loading_aria_label)
            NeoLoadingState(
                text = loadingLabel,
                modifier =
                    Modifier
                        .testTag(TasksTestTags.LOADING)
                        // O texto do NeoLoadingState já é lido; a
                        // descrição substitui (e não duplica) a leitura.
                        .clearAndSetSemantics { contentDescription = loadingLabel },
            )
        }
        state.rows.isEmpty() ->
            TasksEmptyState(Modifier.fillMaxWidth().testTag(TasksTestTags.EMPTY))
    }
}

/**
 * Banner de erro com retry (E2.8). Mesma estrutura visual do
 * `HomeErrorBanner` em `:feature:projects`.
 *
 * DEF-26: o erro do [TasksViewModel] chega **tipado**
 * ([TasksErrorType]) e o texto sai do recurso pt/en — a falha de
 * escrita não é escondida atrás de "falha ao carregar".
 */
@Composable
internal fun TasksErrorBanner(
    message: TasksErrorType,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val texto = resolveTasksErrorMessage(message)
    NeoErrorBanner(
        message = texto,
        onRetry = onRetry,
        onDismiss = onDismiss,
    )
}

/**
 * Resolve o erro do [TasksViewModel] para o texto localizado.
 *
 * O tipo é compartilhado com o Painel; o texto é de cada tela.
 */
@Composable
private fun resolveTasksErrorMessage(error: TasksErrorType): String =
    when (error) {
        TasksErrorType.LoadFailed ->
            stringResource(id = R.string.tasks_error_load_failed)
    }

@Composable
private fun TasksEmptyState(modifier: Modifier = Modifier) {
    NeoEmptyState(
        title = stringResource(id = R.string.tasks_empty_title),
        body = stringResource(id = R.string.tasks_empty_body),
        modifier = modifier.heightIn(min = NeoSizes.emptyStateMinHeight),
        bodyTextAlign = TextAlign.Center,
    )
}

@Composable
private fun TaskCard(row: TaskRow) {
    NeoCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = row.task.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = row.projectName ?: stringResource(id = R.string.tasks_no_project),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(NeoSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(NeoSpacing.xs),
        ) {
            NeoTaskPriorityChip(priority = row.task.priority)
            NeoTaskStatusChip(status = row.task.status)
            row.task.dueDate?.let { NeoDeadlineChip(dueDateMillis = it.toEpochMilli()) }
        }
    }
}

// --- Previews ---------------------------------------------------------

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun TasksScreenLoadingPreview() {
    BrainOutTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            TasksContent(state = TasksUiState(isLoading = true))
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun TasksScreenEmptyPreview() {
    BrainOutTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            TasksContent(state = TasksUiState(rows = emptyList(), isLoading = false))
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun TasksScreenPopulatedPreview() {
    val now = java.time.Instant.parse("2026-09-19T00:00:00Z")
    val rows =
        listOf(
            TaskRow(
                task =
                    Task.create(
                        projectId = "p1",
                        title = "Revisar relatório mensal",
                        priority = TaskPriority.HIGH,
                        status = TaskStatus.DOING,
                        now = now,
                    ),
                projectName = "Projeto Demo",
            ),
            TaskRow(
                task =
                    Task.create(
                        projectId = "p2",
                        title = "Atualizar wireframes low-fi",
                        priority = TaskPriority.URGENT,
                        status = TaskStatus.TODO,
                        now = now,
                    ),
                projectName = "BrainOut",
            ),
            TaskRow(
                task =
                    Task.create(
                        projectId = "p1",
                        title = "Subir release 0.1.0-alpha02",
                        priority = TaskPriority.CRITICAL,
                        status = TaskStatus.DONE,
                        now = now,
                    ),
                projectName = "Projeto Demo",
            ),
        )
    BrainOutTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            TasksContent(state = TasksUiState(rows = rows, isLoading = false))
        }
    }
}
