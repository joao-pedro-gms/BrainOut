// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.core.ui.components

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import pucgo.joaopedrogmsilva.brainout.core.domain.model.TaskPriority
import pucgo.joaopedrogmsilva.brainout.core.domain.model.TaskStatus
import pucgo.joaopedrogmsilva.brainout.core.ui.R
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.BrainOutTheme
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.LocalNeoColors
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoBorders
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoMotion
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSizes
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSpacing
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.neoConfirmedColor
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.neoPriorityContainer
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.neoPriorityContent

private val priorityIcons =
    listOf(
        R.drawable.neo_ic_priority_low,
        R.drawable.neo_ic_priority_medium,
        R.drawable.neo_ic_priority_high,
        R.drawable.neo_ic_priority_urgent,
        R.drawable.neo_ic_priority_critical,
    )
private val priorityLabels =
    listOf(
        R.string.neo_priority_low,
        R.string.neo_priority_medium,
        R.string.neo_priority_high,
        R.string.neo_priority_urgent,
        R.string.neo_priority_critical,
    )

/**
 * Indicador informativo, sem clique. Cor e ícone reforçam o nível
 * ([neoPriorityContainer]/[neoPriorityContent] resolvem a rampa
 * semântica 0..4); o rótulo localizado entra no `contentDescription`,
 * então nunca há distinção só por cor (WCAG 1.4.1).
 */
@Composable
fun NeoPriorityIndicator(
    priorityCode: Int,
    modifier: Modifier = Modifier,
) {
    require(priorityCode in priorityIcons.indices)
    val description = stringResource(R.string.neo_priority_description, stringResource(priorityLabels[priorityCode]))
    Surface(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        color = neoPriorityContainer(priorityCode),
        contentColor = neoPriorityContent(priorityCode),
        border = BorderStroke(NeoBorders.subtle, MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.extraSmall,
    ) {
        Icon(
            painterResource(priorityIcons[priorityCode]),
            contentDescription = null,
            modifier = Modifier.padding(NeoSpacing.xxs).size(NeoSizes.iconMeta),
        )
    }
}

/** A cor de confirmação acompanha apenas o estado observado, sem mudança otimista. */
@Composable
fun NeoStatusChip(
    label: String,
    completed: Boolean,
    inProgress: Boolean,
    modifier: Modifier = Modifier,
) {
    // A semântica da rampa: concluída = sucesso (verde), em andamento
    // = informação (azul), a fazer = superfície alternativa. Antes a
    // concluída usava o amarelo da ação e a em andamento o verde —
    // as duas cores trocadas.
    val colors = LocalNeoColors.current
    val container =
        when {
            completed -> colors.successContainer
            inProgress -> colors.infoContainer
            else -> colors.surfaceAlt
        }
    val foreground =
        when {
            completed -> colors.successText
            inProgress -> colors.infoText
            else -> colors.textPrimary
        }
    NeoInfoChip(
        label,
        modifier,
        containerColor = neoConfirmedColor(container),
        labelColor = neoConfirmedColor(foreground),
    )
}

/**
 * Rótulo localizado do status de uma tarefa.
 *
 * O mapeamento status → texto mora aqui, e não em cada feature: antes,
 * `:feature:projects` e `:feature:tasks` carregavam a mesma tabela e as
 * mesmas strings (`task_status_*`) em cópia.
 */
@Composable
fun NeoTaskStatusLabel(status: TaskStatus): String = stringResource(statusLabelRes(status))

/** Chip de status de uma tarefa, com o rótulo já localizado. */
@Composable
fun NeoTaskStatusChip(
    status: TaskStatus,
    modifier: Modifier = Modifier,
) {
    NeoStatusChip(
        label = NeoTaskStatusLabel(status),
        completed = status == TaskStatus.DONE,
        inProgress = status == TaskStatus.DOING,
        modifier = modifier,
    )
}

/** Rótulo localizado da prioridade de uma tarefa. */
@Composable
fun NeoTaskPriorityLabel(priority: TaskPriority): String = stringResource(priorityLabelRes(priority))

/** Chip de prioridade de uma tarefa. */
@Composable
fun NeoTaskPriorityChip(
    priority: TaskPriority,
    modifier: Modifier = Modifier,
) {
    NeoPriorityIndicator(priority.priorityCode, modifier)
}

private fun statusLabelRes(status: TaskStatus): Int =
    when (status) {
        TaskStatus.TODO -> R.string.neo_task_status_todo
        TaskStatus.DOING -> R.string.neo_task_status_doing
        TaskStatus.DONE -> R.string.neo_task_status_done
    }

private fun priorityLabelRes(priority: TaskPriority): Int =
    when (priority) {
        TaskPriority.LOW -> R.string.neo_priority_low
        TaskPriority.MEDIUM -> R.string.neo_priority_medium
        TaskPriority.HIGH -> R.string.neo_priority_high
        TaskPriority.URGENT -> R.string.neo_priority_urgent
        TaskPriority.CRITICAL -> R.string.neo_priority_critical
    }

@Composable
fun NeoPriorityLegend(modifier: Modifier = Modifier) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val expandedLabel = stringResource(if (expanded) R.string.neo_expanded else R.string.neo_collapsed)
    Column(modifier) {
        TextButton(
            onClick = { expanded = !expanded },
            modifier =
                Modifier
                    // E4.4: 48dp mínimo WCAG 2.5.5 (o M3 marca 40dp).
                    .heightIn(min = NeoSizes.touchMin)
                    .semantics { stateDescription = expandedLabel },
        ) {
            Text(stringResource(R.string.neo_priority_legend))
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(NeoMotion.selection)),
            exit = shrinkVertically(tween(NeoMotion.selection)),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(NeoSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(NeoSpacing.xs),
            ) {
                priorityIcons.indices.forEach { code ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(NeoSpacing.xs),
                    ) {
                        NeoPriorityIndicator(code)
                        Text(stringResource(priorityLabels[code]), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun NeoPriorityIndicatorPreview() {
    BrainOutTheme {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(NeoSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(NeoSpacing.xs),
        ) {
            priorityIcons.indices.forEach { code -> NeoPriorityIndicator(code) }
        }
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun NeoPriorityIndicatorDarkPreview() {
    BrainOutTheme(darkTheme = true) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(NeoSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(NeoSpacing.xs),
        ) {
            priorityIcons.indices.forEach { code -> NeoPriorityIndicator(code) }
        }
    }
}

@Preview
@Composable
private fun NeoTaskMetadataPreview() {
    BrainOutTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(NeoSpacing.xs)) {
            NeoPriorityIndicator(4)
            NeoStatusChip("Concluída", completed = true, inProgress = false)
        }
    }
}
