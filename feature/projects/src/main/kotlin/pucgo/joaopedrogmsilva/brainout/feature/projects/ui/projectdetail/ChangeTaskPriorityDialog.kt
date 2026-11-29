// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
// Diálogo de alteração de prioridade (RN02 — E2.4). Só abre para
// tarefas ativas (TODO/DOING); a UI não oferece a ação para tarefas
// concluídas — mas o domínio também bloquearia o update por defesa em
// profundidade. Mostra a prioridade atual pré-selecionada como radio do
// `FilterChip` (visual com check); `onConfirm(newPriority)` dispara em
// "Salvar".

package pucgo.joaopedrogmsilva.brainout.feature.projects.ui.projectdetail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import pucgo.joaopedrogmsilva.brainout.core.domain.model.TaskPriority
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoActionButton
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoPriorityIndicator
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoTaskPriorityLabel
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.BrainOutTheme
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSizes
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSpacing
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.neoPriorityContainer
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.neoPriorityContent
import pucgo.joaopedrogmsilva.brainout.feature.projects.R
import pucgo.joaopedrogmsilva.brainout.feature.projects.ui.ProjectDialog

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ChangeTaskPriorityDialog(
    currentPriority: TaskPriority,
    onDismiss: () -> Unit,
    onConfirm: (TaskPriority) -> Unit,
    errorMessage: String? = null,
    isSubmitting: Boolean = false,
) {
    var selected by rememberSaveable(currentPriority) { mutableStateOf(currentPriority) }
    ProjectDialog(
        titleRes = R.string.project_detail_task_priority_dialog_title,
        onDismiss = onDismiss,
        modifier = Modifier.testTag(ProjectDetailTestTags.TASK_PRIORITY_DIALOG),
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(NeoSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(NeoSpacing.xs),
                ) {
                    TaskPriority.entries.forEach { option ->
                        FilterChip(
                            selected = option == selected,
                            onClick = { selected = option },
                            label = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    // Ícone + cor da rampa amarrados ao
                                    // rótulo: cor nunca é a única pista
                                    // da opção (WCAG 1.4.1).
                                    NeoPriorityIndicator(priorityCode = option.priorityCode)
                                    Spacer(modifier = Modifier.width(NeoSpacing.xs))
                                    Text(text = NeoTaskPriorityLabel(option))
                                }
                            },
                            colors =
                                FilterChipDefaults.filterChipColors(
                                    containerColor = neoPriorityContainer(option.priorityCode),
                                    labelColor = neoPriorityContent(option.priorityCode),
                                ),
                            modifier =
                                Modifier
                                    .testTag(
                                        ProjectDetailTestTags.TASK_PRIORITY_CHIP_OPTION_PREFIX +
                                            option.priorityCode.toString(),
                                    )
                                    // E4.4: 48dp mínimo WCAG 2.5.5.
                                    .heightIn(min = NeoSizes.touchMin),
                        )
                    }
                }
            }
        },
        confirmButton = {
            NeoActionButton(
                text = stringResource(id = R.string.project_detail_new_task_save),
                onClick = { if (!isSubmitting) onConfirm(selected) },
                enabled = !isSubmitting,
                isLoading = isSubmitting,
                modifier = Modifier.testTag(ProjectDetailTestTags.CHANGE_TASK_PRIORITY_SAVE),
            )
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun ChangeTaskPriorityDialogPreview() {
    BrainOutTheme {
        androidx.compose.material3.Surface {
            ChangeTaskPriorityDialog(
                currentPriority = TaskPriority.HIGH,
                onDismiss = {},
                onConfirm = {},
            )
        }
    }
}
