// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
// Diálogo de renomear tarefa (DEF-22).
//
// `ProjectDetailViewModel.renameTask` e `Task.rename` já existiam e
// validavam o título, mas nada na UI os chamava: o parâmetro chegava
// em `ProjectDetailBody` marcado `@Suppress("unused")` e morria ali.
// Este diálogo é a metade que faltava.
//
// Espelha [NewTaskDialog] de propósito: os dois usam o wrapper
// `ProjectDialog` com um `NeoTextField` único, para que o padrão de
// título/salvar/fechar seja o mesmo nos dois diálogos do detalhe.

package pucgo.joaopedrogmsilva.brainout.feature.projects.ui.projectdetail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import pucgo.joaopedrogmsilva.brainout.core.domain.model.Task
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoActionButton
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoTextField
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.BrainOutTheme
import pucgo.joaopedrogmsilva.brainout.feature.projects.R
import pucgo.joaopedrogmsilva.brainout.feature.projects.ui.ProjectDialog

/**
 * @param initialTitle título atual, usado como valor inicial do campo.
 * @param onConfirm recebe o título digitado; a validação e a
 *  persistência ficam no domínio ([Task.rename]) e no ViewModel.
 * @param isSubmitting há um envio em andamento: o confirmar fica
 *  desabilitado para um toque duplo não renomear duas vezes.
 */
@Composable
internal fun RenameTaskDialog(
    initialTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (newTitle: String) -> Unit,
    errorMessage: String? = null,
    isSubmitting: Boolean = false,
) {
    var title by rememberSaveable(initialTitle) { mutableStateOf(initialTitle) }
    val titleFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { titleFocus.requestFocus() }
    }

    ProjectDialog(
        titleRes = R.string.project_detail_task_rename_dialog_title,
        onDismiss = onDismiss,
        modifier = Modifier.testTag(ProjectDetailTestTags.RENAME_TASK_DIALOG),
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }

                NeoTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = stringResource(id = R.string.project_detail_new_task_title_label),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions =
                        KeyboardActions(
                            onDone = {
                                if (!isSubmitting) onConfirm(title)
                            },
                        ),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .focusRequester(titleFocus)
                            .testTag(ProjectDetailTestTags.RENAME_TASK_TITLE_FIELD),
                )
            }
        },
        confirmButton = {
            NeoActionButton(
                text = stringResource(id = R.string.project_detail_new_task_save),
                onClick = { if (!isSubmitting) onConfirm(title) },
                enabled = !isSubmitting,
                isLoading = isSubmitting,
                modifier = Modifier.testTag(ProjectDetailTestTags.RENAME_TASK_SAVE),
            )
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun RenameTaskDialogPreview() {
    BrainOutTheme {
        androidx.compose.material3.Surface {
            RenameTaskDialog(
                initialTitle = "Revisar escopo",
                onDismiss = {},
                onConfirm = {},
            )
        }
    }
}
