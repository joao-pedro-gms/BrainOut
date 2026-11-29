// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
// Tela Splash do BrainOut — marco E1.3.
// Apresentação inicial com identidade do app e CTA "Começar" que leva à tela
// de login. Não há animação automatizada; a navegação é manual via botão.

package pucgo.joaopedrogmsilva.brainout.feature.auth.ui.splash

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoActionButton
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.BrainOutTheme
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.LocalNeoWindowInfo
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSpacing
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.neoPageGutter
import pucgo.joaopedrogmsilva.brainout.feature.auth.R
import pucgo.joaopedrogmsilva.brainout.core.ui.R as UiR

/** Tamanho da marca na Splash — não há token Neo para arte de abertura. */
private val LogoSize = 160.dp

/**
 * Tela inicial do app.
 *
 * @param onStartClicked disparado quando o usuário toca em "Começar".
 *  Deve navegar para a rota `login` no `NavHost` (configurado em `:app`).
 */
@Composable
fun SplashScreen(
    onStartClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier
                    .verticalScroll(rememberScrollState())
                    .neoPageGutter(margin = LocalNeoWindowInfo.current.margin)
                    .testTag(SplashScreenTestTags.CONTENT),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(NeoSpacing.mdPlus),
        ) {
            // A marca do app: a mesma arte que é o ícone do launcher
            // (`brand/brainout-icon.svg`), aqui sobre o fundo do tema.
            Image(
                painter = painterResource(UiR.drawable.neo_art_app_logo),
                contentDescription = null,
                modifier =
                    Modifier
                        .size(LogoSize)
                        .testTag(SplashScreenTestTags.LOGO),
            )
            Text(
                text = stringResource(id = R.string.splash_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(id = R.string.splash_tagline),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            // Bloco de ação amarelo da identidade — o mesmo componente do
            // submit de Login/Cadastro e das confirmações de diálogo.
            NeoActionButton(
                text = stringResource(id = R.string.splash_cta),
                onClick = onStartClicked,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(top = NeoSpacing.xs)
                        .testTag(SplashScreenTestTags.CTA),
            )
        }
    }
}

/**
 * Tags de teste da tela de abertura.
 *
 * `LOGO` marca a marca do app — o mesmo glifo que é o ícone do launcher.
 */
object SplashScreenTestTags {
    const val CONTENT: String = "splash_content"
    const val LOGO: String = "splash_logo"
    const val CTA: String = "splash_cta"
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun SplashScreenPreview() {
    BrainOutTheme {
        SplashScreen(onStartClicked = {})
    }
}
