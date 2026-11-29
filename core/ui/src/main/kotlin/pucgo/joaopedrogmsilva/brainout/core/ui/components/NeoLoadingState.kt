// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSizes
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSpacing

/**
 * Estado de carregamento da identidade Neo: spinner centrado com texto
 * visível.
 *
 * A mesma receita estava escrita quatro vezes com quatro variações
 * (Home, Detalhe do projeto, Lista de tarefas e Painel) — spinner solto
 * encostado à esquerda em uma, altura fixa que cortava com fontScale
 * alto em outra. Aqui fica a única: `Box` centrado com
 * `heightIn(min = NeoSizes.loadingMinHeight)` (cresce, nunca corta) e
 * spinner de [NeoSizes.loadingSpinner].
 *
 * O texto chega **já resolvido** (`String`), como no [NeoEmptyState] —
 * o `:core:ui` não tem string de interface. O `testTag` fica com o
 * chamador, via [modifier].
 */
@Composable
fun NeoLoadingState(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.heightIn(min = NeoSizes.loadingMinHeight),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(NeoSpacing.sm),
        ) {
            CircularProgressIndicator(modifier = Modifier.size(NeoSizes.loadingSpinner))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
