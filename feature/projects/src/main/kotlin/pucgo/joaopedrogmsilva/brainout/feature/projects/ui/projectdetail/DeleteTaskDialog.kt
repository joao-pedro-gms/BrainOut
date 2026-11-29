// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
// Diálogo de confirmação para excluir uma tarefa.
//
// O projeto já pedia confirmação; a tarefa era apagada no primeiro
// toque do menu, sem desfazer. Aqui a exclusão é a mesma ação
// destrutiva dos outros fluxos.

package pucgo.joaopedrogmsilva.brainout.feature.projects.ui.projectdetail

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoActionButton
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoActionVariant
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.BrainOutTheme
import pucgo.joaopedrogmsilva.brainout.feature.projects.R
import pucgo.joaopedrogmsilva.brainout.feature.projects.ui.ProjectDialog

/**
 * @param isSubmitting a exclusão está em andamento: o confirmar
 *  desabilita e o diálogo só fecha no sucesso.
 */
@Composable
internal fun DeleteTaskDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    isSubmitting: Boolean = false,
) {
    ProjectDialog(
        titleRes = R.string.project_detail_delete_task_confirm_title,
        onDismiss = onDismiss,
        modifier = Modifier.testTag(ProjectDetailTestTags.DELETE_TASK_DIALOG),
        text = {
            Text(text = stringResource(id = R.string.project_detail_delete_task_confirm_body))
        },
        confirmButton = {
            NeoActionButton(
                text = stringResource(id = R.string.project_detail_task_menu_delete),
                onClick = { if (!isSubmitting) onConfirm() },
                variant = NeoActionVariant.Danger,
                enabled = !isSubmitting,
                isLoading = isSubmitting,
                modifier = Modifier.testTag(ProjectDetailTestTags.DELETE_TASK_CONFIRM),
            )
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun DeleteTaskDialogPreview() {
    BrainOutTheme {
        androidx.compose.material3.Surface {
            DeleteTaskDialog(
                onDismiss = {},
                onConfirm = {},
            )
        }
    }
}
