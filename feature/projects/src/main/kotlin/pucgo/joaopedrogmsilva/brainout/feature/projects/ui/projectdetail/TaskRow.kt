// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
// Item de tarefa do detalhe do projeto (E2.4/RN02): superfície com
// título, chips de status/prioridade e menu de contexto (mover status,
// alterar prioridade, excluir). Helpers de rótulo/transição vivem aqui
// por serem correlatos ao item.

package pucgo.joaopedrogmsilva.brainout.feature.projects.ui.projectdetail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import pucgo.joaopedrogmsilva.brainout.core.domain.model.Task
import pucgo.joaopedrogmsilva.brainout.core.domain.model.TaskPriority
import pucgo.joaopedrogmsilva.brainout.core.domain.model.TaskStatus
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoDeadlineChip
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoTaskPriorityChip
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoTaskStatusChip
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.BrainOutTheme
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoBorders
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoRadii
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSpacing
import pucgo.joaopedrogmsilva.brainout.feature.projects.R
import pucgo.joaopedrogmsilva.brainout.core.ui.R as UiR

@Composable
internal fun TaskRow(
    task: Task,
    actions: ProjectDetailActions,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(NeoRadii.card)),
        // DEF-22 — o preenchimento `surfaceVariant.copy(alpha = 0.4f)`
        // dava 1.06:1 / 1.11:1 contra o fundo: a linha da tarefa era
        // praticamente invisível. `surfaceVariant` puro sobe para
        // 1.15:1 / 1.33:1 — ainda reprova o 3:1 do WCAG §1.4.11, e
        // precisa porque o papel é uma superfície alternativa, quase da
        // mesma luminância do fundo por desenho. A **borda** é o que
        // marca a fronteira da linha: `outline` puro, 16.10:1 / 15.95:1.
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(NeoBorders.subtle, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NeoSpacing.md, vertical = NeoSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(NeoSpacing.xs),
        ) {
            TaskRowHeader(
                title = task.title,
                onMenuClicked = { menuExpanded = true },
            )
            TaskRowChips(
                status = task.status,
                priority = task.priority,
                dueDateMillis = task.dueDate?.toEpochMilli(),
            )
        }

        TaskRowMenu(
            expanded = menuExpanded,
            onDismiss = { menuExpanded = false },
            task = task,
            actions = actions,
        )
    }
}

@Composable
private fun TaskRowHeader(
    title: String,
    onMenuClicked: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onMenuClicked) {
            Icon(
                painter = painterResource(UiR.drawable.neo_ic_more_vert),
                // E4.4: descreve a ação do botão para TalkBack; o rótulo
                // textual do menu é anunciado quando o dropdown abre,
                // mas o botão em si precisa de descrição própria.
                contentDescription = stringResource(id = R.string.project_detail_task_menu_more),
            )
        }
    }
}

@Composable
private fun TaskRowChips(
    status: TaskStatus,
    priority: TaskPriority,
    dueDateMillis: Long?,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(NeoSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(NeoSpacing.xs),
    ) {
        NeoTaskStatusChip(status = status)
        NeoTaskPriorityChip(priority = priority)
        // E2.7 — o prazo capturado em `NewTaskDialog` nunca era exibido
        // na linha; o chip traz a data + semáforo de proximidade.
        dueDateMillis?.let { NeoDeadlineChip(dueDateMillis = it) }
    }
}

@Composable
private fun TaskRowMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    task: Task,
    actions: ProjectDetailActions,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(ProjectDetailTestTags.TASK_ITEM_MENU),
    ) {
        // Opções de mudança de status — só as transições válidas
        // pela matriz do domínio aparecem para evitar cliques
        // que resultariam em InvalidStateTransitionException.
        task.status.allowedTransitions().forEach { (target, labelRes) ->
            DropdownMenuItem(
                text = { Text(text = stringResource(id = labelRes)) },
                onClick = {
                    onDismiss()
                    actions.onChangeStatus(task.id, target)
                },
                modifier = Modifier.testTag(target.menuTag()),
            )
        }
        HorizontalDivider()
        // RN02 (E2.4) — alterar prioridade:
        // - tarefa ativa (TODO/DOING): item "Alterar prioridade"
        //   ativo que abre o diálogo de prioridade.
        // - tarefa concluída (DONE): item desabilitado com
        //   rótulo "(somente leitura)" e não abre diálogo.
        // A defesa em profundidade fica no domínio
        // (`Task.changePriority` lança
        // `TaskPriorityChangeForbiddenException`), mas a UI já não
        // oferece a ação — bom para RN02 também.
        DropdownMenuItem(
            text = {
                val isLocked = task.status == TaskStatus.DONE
                Text(
                    text =
                        stringResource(
                            id =
                                if (isLocked) {
                                    R.string.project_detail_task_menu_priority_locked_label
                                } else {
                                    R.string.project_detail_task_menu_change_priority
                                },
                        ),
                    color =
                        if (isLocked) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                )
            },
            enabled = task.status != TaskStatus.DONE,
            onClick = {
                onDismiss()
                actions.onChangePriority(task)
            },
            modifier = Modifier.testTag(ProjectDetailTestTags.TASK_ITEM_MENU_CHANGE_PRIORITY),
        )
        HorizontalDivider()
        // DEF-22 — `onRenameTask` era passado pelo orquestrador e
        // declarado `@Suppress("unused")` aqui: o use case
        // `renameTask` estava implementado e verificado no domínio,
        // mas nenhuma linha de menu o chamava. Este item é o que torna
        // a função alcançável.
        DropdownMenuItem(
            text = { Text(text = stringResource(id = R.string.project_detail_task_menu_rename)) },
            onClick = {
                onDismiss()
                actions.onRenameTask(task)
            },
            modifier = Modifier.testTag(ProjectDetailTestTags.TASK_ITEM_MENU_RENAME),
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(id = R.string.project_detail_task_menu_delete),
                    color = MaterialTheme.colorScheme.error,
                )
            },
            onClick = {
                onDismiss()
                actions.onDeleteTask(task)
            },
            modifier = Modifier.testTag(ProjectDetailTestTags.TASK_ITEM_MENU_DELETE),
        )
    }
}

/**
 * Transições válidas a partir do estado atual, com o rótulo do menu
 * correspondente.
 *
 * A lista vem da **regra do domínio** ([TaskStatus.canTransitionTo]) —
 * aqui mora apenas o texto do menu. Antes esta função reescrevia a
 * matriz de transições por conta própria, e as duas listas podiam
 * divergir: o menu ofereceria uma opção que o domínio recusaria com
 * `InvalidStateTransitionException` ao chamar `changeStatus`.
 */
private fun TaskStatus.allowedTransitions(): List<Pair<TaskStatus, Int>> =
    TaskStatus.entries
        .filter { canTransitionTo(it) }
        .map { target -> target to target.menuLabelRes() }

/** Rótulo do menu de mover a tarefa para este status. */
private fun TaskStatus.menuLabelRes(): Int =
    when (this) {
        TaskStatus.TODO -> R.string.project_detail_task_menu_move_todo
        TaskStatus.DOING -> R.string.project_detail_task_menu_move_doing
        TaskStatus.DONE -> R.string.project_detail_task_menu_move_done
    }

/** Resolve o test tag do item de menu correspondente ao status alvo. */
private fun TaskStatus.menuTag(): String =
    when (this) {
        TaskStatus.TODO -> ProjectDetailTestTags.TASK_ITEM_MENU_MOVE_TODO
        TaskStatus.DOING -> ProjectDetailTestTags.TASK_ITEM_MENU_MOVE_DOING
        TaskStatus.DONE -> ProjectDetailTestTags.TASK_ITEM_MENU_MOVE_DONE
    }

@Preview(showBackground = true)
@Composable
private fun TaskRowPreview() {
    BrainOutTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            TaskRow(
                task =
                    Task.create(
                        projectId = "preview",
                        title = "Revisar escopo do projeto",
                        priority = TaskPriority.HIGH,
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
