// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
// Diálogo de criação de tarefa (E2.2/RN01): título, prioridade (menu
// sobreposto ao botão) e prazo opcional via `DeadlineField`.
// O `evaluateDeadline` vem do `ProjectDetailViewModel` para que a UI
// não precise importar o caso de uso de domínio diretamente.

package pucgo.joaopedrogmsilva.brainout.feature.projects.ui.projectdetail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import pucgo.joaopedrogmsilva.brainout.core.domain.model.TaskPriority
import pucgo.joaopedrogmsilva.brainout.core.domain.usecase.DeadlineInfo
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoActionButton
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoTaskPriorityLabel
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoTextField
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.BrainOutTheme
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSizes
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSpacing
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.neoPriorityContainer
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.neoPriorityContent
import pucgo.joaopedrogmsilva.brainout.feature.projects.R
import pucgo.joaopedrogmsilva.brainout.feature.projects.ui.ProjectDialog
import java.time.Instant

/**
 * @param isSubmitting há um envio em andamento: o confirmar fica
 *  desabilitado para um toque duplo não criar duas tarefas.
 */
@Composable
internal fun NewTaskDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, priority: TaskPriority, dueDate: Instant?) -> Unit,
    evaluateDeadline: suspend (Instant?) -> DeadlineInfo,
    errorMessage: String? = null,
    isSubmitting: Boolean = false,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var titleRequired by rememberSaveable { mutableStateOf(false) }
    var priority by rememberSaveable { mutableStateOf(TaskPriority.MEDIUM) }
    var dueDateMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    val dueDate: Instant? = dueDateMillis?.let(Instant::ofEpochMilli)
    val titleFocus = remember { FocusRequester() }

    val submit = {
        if (title.isBlank()) {
            titleRequired = true
        } else if (!isSubmitting) {
            onConfirm(title, priority, dueDate)
        }
    }

    LaunchedEffect(Unit) {
        runCatching { titleFocus.requestFocus() }
    }

    ProjectDialog(
        titleRes = R.string.project_detail_new_task_dialog_title,
        onDismiss = onDismiss,
        modifier = Modifier.testTag(ProjectDetailTestTags.NEW_TASK_DIALOG),
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(NeoSpacing.sm)) {
                    NeoTextField(
                        value = title,
                        onValueChange = {
                            title = it
                            if (titleRequired) titleRequired = false
                        },
                        label = stringResource(id = R.string.project_detail_new_task_title_label),
                        placeholder = stringResource(id = R.string.project_detail_new_task_title_placeholder),
                        isError = titleRequired,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .focusRequester(titleFocus)
                                .testTag(ProjectDetailTestTags.NEW_TASK_TITLE_FIELD),
                    )
                    // Validação inline do título (mesmo padrão do diálogo
                    // de criar projeto): o erro aparece sob o campo, com
                    // testTag próprio, em vez de ir para o snackbar.
                    if (titleRequired) TitleRequiredError()
                    TaskPriorityField(
                        priority = priority,
                        onPriorityChange = { priority = it },
                    )
                    DeadlineField(
                        dueDate = dueDate,
                        onDateChange = { dueDateMillis = it?.toEpochMilli() },
                        evaluateDeadline = evaluateDeadline,
                    )
                }
            }
        },
        confirmButton = {
            NeoActionButton(
                text = stringResource(id = R.string.project_detail_new_task_save),
                onClick = submit,
                enabled = !isSubmitting,
                isLoading = isSubmitting,
                modifier = Modifier.testTag(ProjectDetailTestTags.NEW_TASK_SAVE),
            )
        },
    )
}

/** Erro inline do título vazio, anunciado pelo leitor de tela. */
@Composable
private fun TitleRequiredError() {
    Text(
        text = stringResource(id = R.string.project_detail_error_empty_title),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
        modifier =
            Modifier
                .testTag(ProjectDetailTestTags.NEW_TASK_TITLE_ERROR)
                .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/**
 * O campo de prioridade: um botão que abre o menu com as opções.
 *
 * O botão mostra a prioridade atual; o menu é um `Box` sobre ele — o
 * mesmo padrão do `FilterChip` com check, em forma de menu.
 */
@Composable
private fun TaskPriorityField(
    priority: TaskPriority,
    onPriorityChange: (TaskPriority) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            // E4.4: 48dp mínimo para área de toque (WCAG 2.5.5) —
            // o `OutlinedButton` padrão do M3 marca 40dp.
            colors =
                ButtonDefaults.outlinedButtonColors(
                    containerColor = neoPriorityContainer(priority.priorityCode),
                    contentColor = neoPriorityContent(priority.priorityCode),
                ),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = NeoSizes.touchMin)
                    .testTag(ProjectDetailTestTags.NEW_TASK_PRIORITY_FIELD),
        ) {
            Text(
                text =
                    stringResource(R.string.project_detail_new_task_priority_label) + ": " +
                        NeoTaskPriorityLabel(priority),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            TaskPriority.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(text = NeoTaskPriorityLabel(option)) },
                    onClick = {
                        onPriorityChange(option)
                        expanded = false
                    },
                    // E4.4: 48dp mínimo para área de toque (WCAG 2.5.5).
                    modifier = Modifier.heightIn(min = NeoSizes.touchMin),
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun NewTaskDialogPreview() {
    BrainOutTheme {
        androidx.compose.material3.Surface {
            NewTaskDialog(
                onDismiss = {},
                onConfirm = { _, _, _ -> },
                evaluateDeadline = { DeadlineInfo(isBusinessDay = true, nextHoliday = null) },
            )
        }
    }
}
