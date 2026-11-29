// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
// Filtros estruturais da Home (RN03 — E2.5) e menu de ordenação
// (E2.6). O valor ativo do menu recebe leading check para que o
// usuário saiba qual opção está selecionada.
//
// DEF-22 — o marcador de "selecionado" era `painterResource(UiR.drawable.neo_ic_add)` (mais),
// que o usuário lê como "adicionar" — o oposto do que o KDoc desta
// função prometia e o oposto do que o check comunica. Passou a ser
// `painterResource(UiR.drawable.neo_ic_check)`, com `stateDescription` para o TalkBack.
//
// DEF-23b — `home_filter_aria_label` era um `Text` que o comentário
// chamava de "rótulo oculto" mas que **nada escondia**: sem
// `clearAndSetSemantics`, sem `alpha = 0f`, sem `graphicsLayer`. Ele
// renderizava "Filtrar projetos" solto no meio da linha de filtros
// (lixo visual) e, pior, fazia o TalkBack anunciar esse texto avulso em
// vez de um agrupamento semântico. Virou um nó de grupo com
// `contentDescription` + `stateDescription` (§6 do DESIGN.md: "grupos e
// `stateDescription`"), que é o que o leitor de tela consome — sem
// renderizar nada.

package pucgo.joaopedrogmsilva.brainout.feature.projects.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import pucgo.joaopedrogmsilva.brainout.core.domain.repository.SortOrder
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.BrainOutTheme
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSizes
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSpacing
import pucgo.joaopedrogmsilva.brainout.feature.projects.R
import pucgo.joaopedrogmsilva.brainout.core.ui.R as UiR

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeProjectFilterRow(
    current: HomeProjectFilter,
    onSelect: (HomeProjectFilter) -> Unit,
    sortOrder: SortOrder,
    onSortOrderChange: (SortOrder) -> Unit,
) {
    // DEF-23b — `home_filter_aria_label` (o "rótulo de acessibilidade
    // oculto") era um `Text` que nada escondia: sem `alpha = 0f`, sem
    // `clearAndSetSemantics`, sem `graphicsLayer`. Ele pintava "Filtrar
    // projetos" no meio da linha de filtros e o TalkBack lia esse texto
    // avulso em vez de um agrupamento.
    //
    // Agora o nome do grupo vive em `contentDescription` e a seleção
    // atual em `stateDescription` — a receita do DESIGN.md §6 ("grupos e
    // `stateDescription`"). O usuário de leitor de tela ouve "Filtrar
    // projetos, Ativos" ao chegar no grupo, sem precisar percorrer os
    // chips; quem enxerga não vê texto novo.
    //
    // `mergeDescendants = false` de propósito: os `FilterChip` são
    // focáveis individualmente (o usuário navega entre eles e aciona cada
    // um). Mesclar os tornaria um alvo só e engoliria os chips, que é o
    // oposto do que §6 quer.
    val groupLabel = stringResource(id = R.string.home_filter_aria_label)
    val selectedFilterLabel = stringResource(id = current.labelRes)
    FlowRow(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag(HomeTestTags.FILTER_GROUP)
                .semantics {
                    contentDescription = groupLabel
                    stateDescription = selectedFilterLabel
                },
        horizontalArrangement = Arrangement.spacedBy(NeoSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(NeoSpacing.xs),
    ) {
        HomeProjectFilter.entries.forEach { option ->
            FilterChip(
                selected = option == current,
                onClick = { onSelect(option) },
                label = {
                    Text(
                        text = stringResource(id = option.labelRes),
                        style = MaterialTheme.typography.labelMedium,
                    )
                },
                modifier =
                    Modifier
                        .testTag(
                            when (option) {
                                HomeProjectFilter.Active -> HomeTestTags.FILTER_ACTIVE
                                HomeProjectFilter.Completed -> HomeTestTags.FILTER_COMPLETED
                            },
                        )
                        // E4.4: 48dp mínimo para área de toque (WCAG 2.5.5).
                        .heightIn(min = NeoSizes.touchMin),
            )
        }
        // DEF-23b — o rótulo saiu daqui. Ele virou `contentDescription`
        // do `Row` acima; mantê-lo aqui o renderizaria de novo.
        // E2.6 — menu de ordenação (Nome A→Z / Z→A / Mais recentes /
        // Mais antigas). Dispara um `DropdownMenu` ancorado no
        // `IconButton` de sort. O valor ativo fica marcado com
        // leading checkmark via `leadingIcon`.
        HomeSortMenu(
            current = sortOrder,
            onSelect = onSortOrderChange,
        )
    }
}

/**
 * Menu dropdown de ordenação (E2.6). Acionado pelo ícone de sort
 * (`painterResource(UiR.drawable.neo_ic_sort)`) à direita da linha de filtros estruturais.
 * O item ativo recebe um leading check via `leadingIcon`; sem isso,
 * o usuário teria que adivinhar qual opção está selecionada.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeSortMenu(
    current: SortOrder,
    onSelect: (SortOrder) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    // DEF-22 — descrição de estado para o TalkBack: quem não enxerga o
    // check precisa ouvir que a opção é a selecionada.
    val selectedOrderLabel = stringResource(id = R.string.home_sort_option_selected)
    val sortStateDescription = stringResource(id = sortOrderLabelRes(current))
    Box {
        IconButton(
            onClick = { expanded = true },
            modifier =
                Modifier
                    .testTag(HomeTestTags.SORT_MENU_BUTTON)
                    // A ordem ativa também é anunciada: sem isto, o
                    // botão só diz "Ordenar" e o estado fica escondido
                    // no menu.
                    .semantics { stateDescription = sortStateDescription }
                    // E4.4: 48dp mínimo WCAG 2.5.5.
                    .heightIn(min = NeoSizes.touchMin),
        ) {
            Icon(
                painter = painterResource(UiR.drawable.neo_ic_sort),
                contentDescription = stringResource(id = R.string.home_sort_aria_label),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.testTag(HomeTestTags.SORT_MENU),
        ) {
            SortOrder.entries.forEach { order ->
                val isSelected = order == current
                DropdownMenuItem(
                    text = { Text(text = stringResource(id = sortOrderLabelRes(order))) },
                    onClick = {
                        onSelect(order)
                        expanded = false
                    },
                    // DEF-22 — era `painterResource(UiR.drawable.neo_ic_add)`, que o usuário lê
                    // como "adicionar", não como "opção selecionada" — o
                    // oposto do que o marcador deveria dizer, e o oposto
                    // do que o KDoc desta função prometia ("leading
                    // checkmark"). `painterResource(UiR.drawable.neo_ic_check)` marca a seleção.
                    leadingIcon =
                        if (isSelected) {
                            {
                                Icon(
                                    painter = painterResource(UiR.drawable.neo_ic_check),
                                    contentDescription = null,
                                )
                            }
                        } else {
                            null
                        },
                    modifier =
                        Modifier
                            .testTag(HomeTestTags.sortMenuItem(order))
                            // `stateDescription` faz o TalkBack anunciar
                            // "selecionado" em vez de o usuário ter que
                            // inferir a posição do check na lista
                            // (DESIGN.md §6: chips e seletores usam
                            // `stateDescription`).
                            .semantics {
                                if (isSelected) {
                                    stateDescription = selectedOrderLabel
                                }
                            }.heightIn(min = NeoSizes.touchMin),
                )
            }
        }
    }
}

/**
 * Resolve o rótulo localizado de uma [SortOrder] para a UI
 * (E2.6 do ROADMAP).
 *
 * Mantida fora do enum em `:core:domain` porque o enum não tem
 * acesso ao `R.string` da feature. A correspondência é exaustiva
 * (`when` sem `else`) — adições/remoções em [SortOrder] serão
 * sinalizadas em tempo de compilação aqui.
 */
@androidx.annotation.StringRes
internal fun sortOrderLabelRes(order: SortOrder): Int =
    when (order) {
        SortOrder.NameAsc -> R.string.home_sort_name_asc
        SortOrder.NameDesc -> R.string.home_sort_name_desc
        SortOrder.CreatedDesc -> R.string.home_sort_created_desc
        SortOrder.CreatedAsc -> R.string.home_sort_created_asc
    }

@Preview(showBackground = true)
@Composable
private fun HomeProjectFilterRowPreview() {
    BrainOutTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            HomeProjectFilterRow(
                current = HomeProjectFilter.Active,
                onSelect = {},
                sortOrder = SortOrder.CreatedDesc,
                onSortOrderChange = {},
            )
        }
    }
}
