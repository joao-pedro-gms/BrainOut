// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
// TopAppBar do detalhe do projeto (E2.2): título + voltar + excluir.
// Extraído de ProjectDetailScreen.kt para manter o orquestrador ≤200 LoC.

package pucgo.joaopedrogmsilva.brainout.feature.projects.ui.projectdetail

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoBackButton
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.BrainOutTheme
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.neoTopAppBarColors
import pucgo.joaopedrogmsilva.brainout.feature.projects.R
import pucgo.joaopedrogmsilva.brainout.core.ui.R as UiR

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProjectDetailTopBar(
    projectName: String?,
    onBackClicked: () -> Unit,
    onDeleteClicked: () -> Unit,
) {
    TopAppBar(
        title = {
            Text(
                // O nome do projeto é o título; enquanto ele não carrega
                // (ou falha), cai no rótulo genérico da tela.
                text = projectName ?: stringResource(id = R.string.project_detail_title),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        navigationIcon = {
            NeoBackButton(onClick = onBackClicked)
        },
        actions = {
            IconButton(
                onClick = onDeleteClicked,
                modifier = Modifier.testTag(ProjectDetailTestTags.DELETE_PROJECT_BUTTON),
            ) {
                Icon(
                    painter = painterResource(UiR.drawable.neo_ic_delete),
                    contentDescription = stringResource(id = R.string.project_detail_delete_project),
                    // A ação destrutiva é a única vermelha da barra —
                    // antes herdava `onBackground` e se misturava com o voltar.
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        },
        colors =
            neoTopAppBarColors(
                navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                actionIconContentColor = MaterialTheme.colorScheme.onBackground,
            ),
    )
}

@Preview(showBackground = true)
@Composable
private fun ProjectDetailTopBarPreview() {
    BrainOutTheme {
        ProjectDetailTopBar(
            projectName = "Projeto integrador",
            onBackClicked = {},
            onDeleteClicked = {},
        )
    }
}
