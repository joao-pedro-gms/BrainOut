// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
// Orquestrador da tela de detalhe do projeto (E2.2/E2.4/E2.8/E3.4):
// Scaffold + coleta de estado + snackbar de erro efêmero (RN01) +
// roteamento dos diálogos e callbacks do ViewModel. As seções vivem
// nos irmãos ProjectDetail*.kt.

package pucgo.joaopedrogmsilva.brainout.feature.projects.ui.projectdetail

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pucgo.joaopedrogmsilva.brainout.core.domain.model.Task
import pucgo.joaopedrogmsilva.brainout.core.domain.model.TaskPriority
import pucgo.joaopedrogmsilva.brainout.core.domain.model.TaskStatus
import pucgo.joaopedrogmsilva.brainout.core.domain.usecase.DeadlineInfo
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoCreateActionButton
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.BrainOutTheme
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSpacing
import pucgo.joaopedrogmsilva.brainout.feature.projects.R
import java.time.Instant

private const val ERROR_AUTO_DISMISS_MS: Long = 5_000L

/**
 * Tela de detalhe do projeto (E2.2).
 *
 * @param projectId identificador do projeto vindo da rota
 *  `project/{projectId}`. Alimenta o [ProjectDetailViewModel] via
 *  `SavedStateHandle`.
 * @param onBackClicked disparado pelo botão de voltar (top app bar).
 *  Deve chamar `popBackStack()` no NavHost.
 * @param onProjectDeleted disparado após a exclusão do projeto.
 *  Por padrão, delega para `onBackClicked`.
 */
@Composable
fun ProjectDetailScreen(
    projectId: String,
    onBackClicked: () -> Unit,
    onProjectDeleted: () -> Unit = onBackClicked,
    modifier: Modifier = Modifier,
    viewModel: ProjectDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val projectName by viewModel.projectName.collectAsStateWithLifecycle()
    val isActionRunning by viewModel.isActionRunning.collectAsStateWithLifecycle()
    val dialogs = rememberProjectDetailDialogsState()

    // E2.8 — falhas de carga (Room) são expostas via banner de erro (não
    // snackbar) para evitar duplicação visual; as demais mensagens
    // transitórias (RN01, validação) passam pelo snackbar.
    val resolvedMessage = resolveTransientMessage(errorMessage)
    // Com um diálogo aberto o erro já aparece inline dentro dele;
    // mostrar o snackbar ao mesmo tempo duplicaria a mensagem na tela.
    val snackbarMessage = if (dialogs.anyOpen) null else resolvedMessage
    val snackbarHostState = ProjectDetailSnackbarEffect(snackbarMessage, viewModel::clearError)

    Scaffold(
        modifier = modifier.fillMaxSize().testTag("project_detail_$projectId"),
        topBar = {
            ProjectDetailTopBar(
                projectName = projectName,
                onBackClicked = onBackClicked,
                onDeleteClicked = {
                    viewModel.clearError()
                    dialogs.showDeleteProject.value = true
                },
            )
        },
        floatingActionButton = {
            ProjectDetailFab(
                onClick = {
                    viewModel.clearError()
                    dialogs.showCreate.value = true
                },
            )
        },
        snackbarHost = { ProjectDetailSnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        ProjectDetailContent(
            contentPadding = innerPadding,
            state = state,
            viewModel = viewModel,
            onRequestRename = { task ->
                viewModel.clearError()
                dialogs.renameTaskId.value = task.id
            },
            onRequestPriorityChange = { task ->
                // RN02 — defesa em profundidade: a UI também bloqueia
                // tarefas DONE via DropdownMenuItem(enabled = false).
                if (task.status != TaskStatus.DONE) {
                    viewModel.clearError()
                    dialogs.priorityTaskId.value = task.id
                }
            },
            onRequestDeleteTask = { task ->
                viewModel.clearError()
                dialogs.deleteTaskId.value = task.id
            },
        )
    }

    ProjectDetailDialogs(
        dialogs = dialogs,
        state = state,
        errorMessage = resolvedMessage,
        isActionRunning = isActionRunning,
        viewModel = viewModel,
        onProjectDeleted = onProjectDeleted,
    )
}

/**
 * Estado de visibilidade dos diálogos do detalhe, guardado no estado
 * salvo da Activity.
 *
 * DEF-52 — o que fica salvo é o **id** da tarefa, não o `Task`: a
 * classe `Task` não tem `Saver`, então girar o aparelho com o diálogo
 * aberto o fecharia e perderia a seleção.
 */
private class ProjectDetailDialogsState(
    val showCreate: MutableState<Boolean>,
    val showDeleteProject: MutableState<Boolean>,
    val priorityTaskId: MutableState<String?>,
    val renameTaskId: MutableState<String?>,
    val deleteTaskId: MutableState<String?>,
) {
    val anyOpen: Boolean
        get() =
            showCreate.value ||
                showDeleteProject.value ||
                priorityTaskId.value != null ||
                renameTaskId.value != null ||
                deleteTaskId.value != null
}

@Composable
private fun rememberProjectDetailDialogsState(): ProjectDetailDialogsState =
    ProjectDetailDialogsState(
        showCreate = rememberSaveable { mutableStateOf(false) },
        showDeleteProject = rememberSaveable { mutableStateOf(false) },
        priorityTaskId = rememberPriorityDialogTaskId(),
        renameTaskId = rememberRenameTaskId(),
        deleteTaskId = rememberDeleteTaskId(),
    )

/**
 * Os cinco diálogos do detalhe, com a mesma regra de erro: uma falha
 * aparece dentro do diálogo aberto e o erro anterior é limpo ao abrir
 * ou fechar.
 */
@Composable
private fun ProjectDetailDialogs(
    dialogs: ProjectDetailDialogsState,
    state: ProjectDetailUiState,
    errorMessage: String?,
    isActionRunning: Boolean,
    viewModel: ProjectDetailViewModel,
    onProjectDeleted: () -> Unit,
) {
    NewTaskDialogHost(
        visible = dialogs.showCreate.value,
        errorMessage = errorMessage,
        isSubmitting = isActionRunning,
        onDismiss = {
            dialogs.showCreate.value = false
            viewModel.clearError()
        },
        onConfirm = { title, priority, dueDate ->
            viewModel.addTask(title, priority, dueDate) { dialogs.showCreate.value = false }
        },
        evaluateDeadline = { deadline -> viewModel.evaluateDeadline(deadline) },
    )

    DeleteProjectDialogHost(
        visible = dialogs.showDeleteProject.value,
        isSubmitting = isActionRunning,
        onDismiss = {
            dialogs.showDeleteProject.value = false
            viewModel.clearError()
        },
        onConfirm = {
            // Só fecha no sucesso: uma falha precisa ser vista no
            // diálogo, com a opção de tentar de novo.
            viewModel.deleteProject(
                onDone = {
                    dialogs.showDeleteProject.value = false
                    onProjectDeleted()
                },
            )
        },
    )

    DeleteTaskDialogHost(
        taskId = dialogs.deleteTaskId.value,
        tasks = state.tasks,
        isSubmitting = isActionRunning,
        onDismiss = {
            dialogs.deleteTaskId.value = null
            viewModel.clearError()
        },
        onConfirm = { task ->
            viewModel.deleteTask(task) { dialogs.deleteTaskId.value = null }
        },
    )

    ChangeTaskPriorityDialogHost(
        taskId = dialogs.priorityTaskId.value,
        tasks = state.tasks,
        errorMessage = errorMessage,
        isSubmitting = isActionRunning,
        onDismiss = {
            dialogs.priorityTaskId.value = null
            viewModel.clearError()
        },
        onConfirm = { task, newPriority ->
            viewModel.changeTaskPriority(task, newPriority) { dialogs.priorityTaskId.value = null }
        },
    )

    RenameTaskDialogHost(
        taskId = dialogs.renameTaskId.value,
        tasks = state.tasks,
        errorMessage = errorMessage,
        isSubmitting = isActionRunning,
        onDismiss = {
            dialogs.renameTaskId.value = null
            viewModel.clearError()
        },
        onConfirm = { task, newTitle ->
            viewModel.renameTask(task, newTitle) { dialogs.renameTaskId.value = null }
        },
    )
}

/**
 * O host do snackbar de erro transitório.
 */
@Composable
private fun ProjectDetailSnackbarHost(snackbarHostState: SnackbarHostState) {
    SnackbarHost(snackbarHostState) { data ->
        Snackbar(snackbarData = data)
    }
}

/** O botão de criar tarefa do detalhe do projeto. */
@Composable
private fun ProjectDetailFab(onClick: () -> Unit) {
    NeoCreateActionButton(
        onClick = onClick,
        label = stringResource(R.string.project_detail_new_task),
        modifier = Modifier.testTag(ProjectDetailTestTags.NEW_TASK_FAB),
    )
}

/**
 * O diálogo de criar tarefa, aberto enquanto o botão de criação estiver
 * ativo.
 */
@Composable
private fun NewTaskDialogHost(
    visible: Boolean,
    errorMessage: String?,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (title: String, priority: TaskPriority, dueDate: Instant?) -> Unit,
    evaluateDeadline: suspend (Instant?) -> DeadlineInfo,
) {
    if (!visible) return
    NewTaskDialog(
        errorMessage = errorMessage,
        isSubmitting = isSubmitting,
        onDismiss = onDismiss,
        onConfirm = onConfirm,
        evaluateDeadline = evaluateDeadline,
    )
}

/**
 * O diálogo de excluir o projeto, aberto enquanto o botão de exclusão
 * estiver ativo.
 */
@Composable
private fun DeleteProjectDialogHost(
    visible: Boolean,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    if (!visible) return
    DeleteProjectDialog(
        onDismiss = onDismiss,
        onConfirm = onConfirm,
        isSubmitting = isSubmitting,
    )
}

/**
 * O diálogo de excluir tarefa, aberto enquanto houver uma tarefa
 * selecionada. Fecha no sucesso; uma falha fica visível no snackbar.
 */
@Composable
private fun DeleteTaskDialogHost(
    taskId: String?,
    tasks: List<Task>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Task) -> Unit,
) {
    val target = remember(taskId, tasks) { taskById(tasks, taskId) }
    if (target != null) {
        DeleteTaskDialog(
            onDismiss = onDismiss,
            onConfirm = { onConfirm(target) },
            isSubmitting = isSubmitting,
        )
    }
}

/**
 * O corpo da tela: o estado e as ações que o [ProjectDetailBody] recebe.
 */
@Composable
private fun ProjectDetailContent(
    contentPadding: PaddingValues,
    state: ProjectDetailUiState,
    viewModel: ProjectDetailViewModel,
    onRequestRename: (Task) -> Unit,
    onRequestPriorityChange: (Task) -> Unit,
    onRequestDeleteTask: (Task) -> Unit,
) {
    ProjectDetailBody(
        contentPadding = contentPadding,
        state =
            ProjectDetailState(
                tasks = state.tasks,
                isLoading = state.isLoading,
                errorMessage = state.errorMessage,
            ),
        actions =
            ProjectDetailActions(
                onRetry = viewModel::retry,
                onDismissError = viewModel::clearError,
                onChangeStatus = viewModel::changeStatus,
                onDeleteTask = onRequestDeleteTask,
                onRenameTask = onRequestRename,
                onChangePriority = onRequestPriorityChange,
            ),
    )
}

/**
 * A mensagem transitória do snackbar.
 *
 * E2.8 — as falhas de carga do Room aparecem no **banner** de erro, e
 * não aqui: repetir a mesma falha nos dois lugares seria duplicação
 * visual. As demais (RN01, validação, gravação) passam pelo snackbar.
 */
@Composable
private fun resolveTransientMessage(errorMessage: ProjectDetailError?): String? =
    errorMessage
        ?.takeUnless { it is ProjectDetailError.LoadFailed }
        ?.let { resolveProjectDetailMessage(it) }

/**
 * O snackbar de erro transitório, com auto-dismiss em 5 s (RN01).
 *
 * Devolve o estado do host, para que a tela não precise criá-lo: o
 * efeito e o host nascem juntos.
 */
@Composable
private fun ProjectDetailSnackbarEffect(
    message: String?,
    onDismiss: () -> Unit,
): SnackbarHostState {
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    LaunchedEffect(message) {
        if (!message.isNullOrBlank()) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(message)
            }
            delay(ERROR_AUTO_DISMISS_MS)
            onDismiss()
        }
    }
    return snackbarHostState
}

/**
 * O diálogo de prioridade, aberto enquanto houver uma tarefa em edição.
 *
 * O alvo é resolvido pelo **id** guardado (DEF-52): a `Task` não tem
 * `Saver`, então o estado salvo guarda o id e a lista viva re-resolve.
 */
@Composable
private fun ChangeTaskPriorityDialogHost(
    taskId: String?,
    tasks: List<Task>,
    errorMessage: String?,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Task, TaskPriority) -> Unit,
) {
    val target = remember(taskId, tasks) { taskById(tasks, taskId) }
    if (target != null) {
        ChangeTaskPriorityDialog(
            errorMessage = errorMessage,
            isSubmitting = isSubmitting,
            currentPriority = target.priority,
            onDismiss = onDismiss,
            onConfirm = { newPriority -> onConfirm(target, newPriority) },
        )
    }
}

/**
 * O diálogo de renomear, aberto enquanto houver uma tarefa em edição.
 *
 * O alvo é resolvido pelo **id** guardado (DEF-52), como no diálogo de
 * prioridade.
 */
@Composable
private fun RenameTaskDialogHost(
    taskId: String?,
    tasks: List<Task>,
    errorMessage: String?,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Task, String) -> Unit,
) {
    val target = remember(taskId, tasks) { taskById(tasks, taskId) }
    if (target != null) {
        RenameTaskDialog(
            errorMessage = errorMessage,
            isSubmitting = isSubmitting,
            initialTitle = target.title,
            onDismiss = onDismiss,
            onConfirm = { newTitle -> onConfirm(target, newTitle) },
        )
    }
}

/**
 * O id da tarefa em edição no diálogo de prioridade (RN02), guardado no
 * estado salvo da Activity.
 *
 * DEF-52 — o que fica salvo é o **id**, não o `Task`: a classe `Task`
 * não tem `Saver`, então girar o aparelho com o diálogo de edição
 * aberto o fechava e perdia a tarefa selecionada.
 *
 * O id fica no estado salvo pelo escopo posicional do `rememberSaveable`
 * — o runtime do Compose gera uma chave única para cada local de código
 * exato da composição. A versão anterior passava uma chave manual
 * (`rememberSaveable(key = ...)`), que o Compose depreciou por burlar
 * esse escopo.
 */
@Composable
internal fun rememberPriorityDialogTaskId(): MutableState<String?> = rememberSaveable { mutableStateOf<String?>(null) }

/**
 * O id da tarefa em edição no diálogo de renomear (DEF-22), guardado no
 * estado salvo da Activity.
 *
 * Fica em uma função própria — e não em um `rememberSaveable` a mais ao
 * lado do de prioridade — porque a separação dos dois slots depende do
 * local de código: duas chamadas no mesmo corpo compartilhariam o
 * mesmo local e, portanto, o mesmo slot.
 */
@Composable
internal fun rememberRenameTaskId(): MutableState<String?> = rememberSaveable { mutableStateOf<String?>(null) }

/** O id da tarefa em edição no diálogo de exclusão, guardado no estado salvo. */
@Composable
internal fun rememberDeleteTaskId(): MutableState<String?> = rememberSaveable { mutableStateOf<String?>(null) }

/**
 * Resolve a tarefa em edição pelo id guardado no estado salvo.
 *
 * Devolve `null` quando a tarefa saiu da lista (foi excluída no
 * meantime): o diálogo fecha sozinho, em vez de operar sobre uma
 * cópia obsoleta da tarefa.
 */
internal fun taskById(
    tasks: List<Task>,
    taskId: String?,
): Task? = taskId?.let { id -> tasks.firstOrNull { it.id == id } }

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun ProjectDetailScreenPreview() {
    BrainOutTheme {
        // O corpo, e não a tela: `ProjectDetailScreen` resolve o
        // ViewModel por `hiltViewModel()`, que exige uma Activity — no
        // IDE a preview não renderizava.
        Surface(color = MaterialTheme.colorScheme.background) {
            ProjectDetailBody(
                contentPadding = PaddingValues(NeoSpacing.none),
                state =
                    ProjectDetailState(
                        tasks = emptyList(),
                        isLoading = false,
                        errorMessage = null,
                    ),
                actions =
                    ProjectDetailActions(
                        onRetry = {},
                        onDismissError = {},
                        onChangeStatus = { _, _ -> },
                        onDeleteTask = {},
                        onRenameTask = {},
                        onChangePriority = {},
                    ),
            )
        }
    }
}
