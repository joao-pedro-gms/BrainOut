// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
// Card de projeto da Home (E2.1) e chip de tag associado. O card
// renderiza nome + descrição opcional + até `MAX_TAG_CHIPS_PREVIEW`
// chips de tag. O parse do `#RRGGBB` é o `parseNeoHexColor` do
// `:core:ui` (não lança em hex inválido) — validação já passou no
// domínio.

package pucgo.joaopedrogmsilva.brainout.feature.projects.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import pucgo.joaopedrogmsilva.brainout.core.domain.model.Project
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NEO_TAG_COLORS
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoCard
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoInfoChip
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.BrainOutTheme
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoBorders
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSizes
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSpacing
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.neoPressFeedback
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.parseNeoHexColor
import pucgo.joaopedrogmsilva.brainout.feature.projects.R

internal const val MAX_TAG_CHIPS_PREVIEW: Int = 4

/**
 * Cor usada quando o valor não é um `#RRGGBB` válido: a primeira cor
 * curada de tag (a mesma escolha do `NeoColorSwatches`). O cinza é só
 * a rede final caso nem ela parseie.
 */
private val TAG_COLOR_FALLBACK: Color = parseNeoHexColor(NEO_TAG_COLORS.first(), Color.Gray)

@Composable
internal fun ProjectCard(
    item: ProjectCardItem,
    onClick: () -> Unit,
    onEditClick: () -> Unit = {},
) {
    val interaction = remember { MutableInteractionSource() }
    // O esqueleto do cartão (superfície, raio, elevação e respiro) é o
    // `NeoCard` do `:core:ui` — a receita da identidade mora lá, não
    // aqui. O que este card acrescenta é só o clique, o feedback de
    // pressão e o conteúdo.
    val editDescription = stringResource(id = R.string.home_edit_project_a11y, item.project.name)
    NeoCard(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(HomeTestTags.PROJECT_CARD)
                .clickable(
                    interactionSource = interaction,
                    indication = androidx.compose.foundation.LocalIndication.current,
                    onClick = onClick,
                ).neoPressFeedback(interaction),
    ) {
        Text(
            text = item.project.name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        item.project.description?.takeIf { it.isNotBlank() }?.let { description ->
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (item.tags.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(NeoSpacing.xs),
            ) {
                item.tags.take(MAX_TAG_CHIPS_PREVIEW).forEach { chip ->
                    TagChipView(chip = chip, selected = true)
                }
            }
        }
        TextButton(
            onClick = onEditClick,
            modifier =
                Modifier
                    .align(Alignment.End)
                    .heightIn(min = NeoSizes.touchMin)
                    // Vários cards na lista: o nome do projeto entra na
                    // descrição, senão o TalkBack lê "Editar" repetido.
                    .semantics { contentDescription = editDescription }
                    .testTag("${HomeTestTags.EDIT_PROJECT_BUTTON}_${item.project.id}"),
        ) {
            Text(text = stringResource(id = R.string.home_edit_project_action))
        }
    }
}

@Composable
internal fun TagChipView(
    chip: TagChip,
    selected: Boolean,
) {
    val container = remember(chip.color) { parseNeoHexColor(chip.color, TAG_COLOR_FALLBACK) }
    // DEF-22 — era `AssistChip(onClick = { })` **dentro de um card
    // clicável**. O alvo de toque do chip interceptava o toque do
    // usuário e não abria o projeto: o clique morria num callback
    // vazio. `NeoInfoChip` não tem área interativa, então o toque
    // chega ao `.clickable` do `ProjectCard`.
    //
    // O estado selecionado é a borda na cor cheia da tag (a identidade
    // proíbe superfície derivada de alpha); o preenchimento e o texto
    // ficam nos papéis do tema.
    NeoInfoChip(
        label = chip.name,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        labelColor = MaterialTheme.colorScheme.onSurface,
        borderColor = container,
        borderWidth = if (selected) NeoBorders.focus else NeoBorders.subtle,
    )
}

@Preview(showBackground = true)
@Composable
private fun ProjectCardPreview() {
    val urgent = TagChip(id = "urgent", name = "Urgente", color = "#A51D2D")
    val study = TagChip(id = "study", name = "Estudos", color = "#174F7B")
    BrainOutTheme {
        androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.background) {
            ProjectCard(
                item =
                    ProjectCardItem(
                        project =
                            Project.create(
                                name = "Projeto integrador",
                                description = "Entrega da etapa final",
                                ownerId = "preview",
                            ),
                        tags = listOf(urgent, study),
                    ),
                onClick = {},
                onEditClick = {},
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun TagChipViewPreview() {
    BrainOutTheme {
        androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.background) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(NeoSpacing.xs)) {
                TagChipView(chip = TagChip(id = "urgent", name = "Urgente", color = "#A51D2D"), selected = true)
                TagChipView(chip = TagChip(id = "study", name = "Estudos", color = "#174F7B"), selected = false)
            }
        }
    }
}
