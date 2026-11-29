// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
// Tela de Configurações — marco E1.3 (esqueleto navegável).

package pucgo.joaopedrogmsilva.brainout.feature.settings.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import pucgo.joaopedrogmsilva.brainout.core.domain.model.ThemeMode
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.LocalNeoWindowInfo
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoRadii
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSizes
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSpacing
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.neoPageGutter
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.neoTopAppBarColors
import pucgo.joaopedrogmsilva.brainout.feature.settings.R
import pucgo.joaopedrogmsilva.brainout.core.ui.R as UiR

/** Opacidade do conteudo de uma linha desabilitada. */
private const val DISABLED_ALPHA: Float = 0.38f

/** Tamanho do logotipo do cabeçalho — nenhum token Neo cobre 96 dp. */
private val LOGO_SIZE: Dp = 96.dp

/** Opções do diálogo de tema, na ordem exibida. */
private val THEME_OPTIONS: List<Pair<ThemeMode, Int>> =
    listOf(
        ThemeMode.SYSTEM to R.string.settings_theme_option_system,
        ThemeMode.LIGHT to R.string.settings_theme_option_light,
        ThemeMode.DARK to R.string.settings_theme_option_dark,
    )

/** Rótulo localizado do modo de tema atual (usado como valor da linha). */
@StringRes
private fun themeLabelRes(mode: ThemeMode): Int =
    THEME_OPTIONS.firstOrNull { it.first == mode }?.second ?: R.string.settings_theme_option_system

/**
 * Tela de configurações.
 *
 * @param onSignOut disparado quando o usuário toca em "Sair" — é a
 *  única ação que troca a rota (o `NavHost` limpa a sessão e volta
 *  para `login`).
 * @param themeMode modo de tema efetivamente persistido, exibido como
 *  valor da linha "Tema" e como seleção do diálogo.
 * @param onThemeModeSelected grava a escolha (via `ThemeViewModel`,
 *  resolvido pelo `NavHost` — a tela continua stateless).
 * @param backupContent área reservada à seção de backup local
 *  (issue #214 — LOCAL-03). Fica como *slot* para que a tela continue
 *  sem depender do ViewModel de backup — a própria [BackupSection]
 *  resolve o seu.
 *
 * As linhas que ainda não têm destino (Perfil, Notificações)
 * respondem "Em breve" em um [SnackbarHost]: o toque não é absorvido
 * em silêncio (DEF-44).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onThemeModeSelected: (ThemeMode) -> Unit = {},
    backupContent: @Composable () -> Unit = {},
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val comingSoonMessage = stringResource(id = R.string.settings_option_coming_soon)
    var showThemeDialog by remember { mutableStateOf(false) }

    if (showThemeDialog) {
        ThemeDialog(
            current = themeMode,
            onSelect = { mode ->
                onThemeModeSelected(mode)
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false },
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(id = R.string.settings_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                },
                colors = neoTopAppBarColors(),
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .neoPageGutter(margin = LocalNeoWindowInfo.current.margin),
            verticalArrangement = Arrangement.spacedBy(NeoSpacing.md),
        ) {
            SettingsIdentityHeader()

            SettingsSections.forEach { section ->
                SettingsSectionHeader(section.titleRes)
                SettingsCard {
                    section.options.forEachIndexed { index, option ->
                        SettingsRow(
                            option = option,
                            onClick = {
                                when (option.kind) {
                                    SettingsRowKind.SignOut -> onSignOut()
                                    SettingsRowKind.Theme -> showThemeDialog = true
                                    SettingsRowKind.Placeholder ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(comingSoonMessage)
                                        }
                                    // Ações locais (backup) não
                                    // passam por aqui: a
                                    // `BackupSection` as executa.
                                    SettingsRowKind.Local -> Unit
                                }
                            },
                            trailingLabel =
                                if (option.kind == SettingsRowKind.Theme) {
                                    stringResource(id = themeLabelRes(themeMode))
                                } else {
                                    null
                                },
                        )
                        if (index < section.options.lastIndex) {
                            // DEF-22 — divisor com o token cheio:
                            // `outline` puro marca 16.10:1 / 15.95:1;
                            // com `alpha = 0.3f` a separação entre
                            // linhas caía para 1.93:1 / 2.59:1, abaixo
                            // do mínimo de 3:1 (WCAG §1.4.11).
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outline,
                            )
                        }
                    }
                }
            }

            backupContent()

            Spacer(modifier = Modifier.height(NeoSpacing.lg))
        }
    }
}

/**
 * Cabeçalho de seção das Configurações: rótulo em caixa alta acima do
 * cartão. A receita era duplicada aqui e na `BackupSection` — mora aqui
 * uma vez.
 */
@Composable
internal fun SettingsSectionHeader(
    @StringRes titleRes: Int,
) {
    Text(
        text = stringResource(id = titleRes).uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        // Cabeçalho de seção para o TalkBack: navegação por títulos
        // (acessibilidade) exige a semântica, não só o estilo.
        modifier =
            Modifier
                .semantics { heading() }
                .padding(start = NeoSpacing.xxs, bottom = NeoSpacing.xxs),
    )
}

/**
 * Diálogo de escolha de tema (NB-27).
 *
 * A gravação acontece no toque da opção — o diálogo só reflete o
 * valor que veio do `ThemeViewModel` e fecha. O botão "Fechar" existe
 * para quem abriu o diálogo sem querer mudar nada.
 */
@Composable
private fun ThemeDialog(
    current: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("settings_theme_dialog"),
        title = { Text(stringResource(id = R.string.settings_option_theme)) },
        text = {
            Column {
                THEME_OPTIONS.forEach { (mode, labelRes) ->
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(NeoRadii.card))
                                .selectable(
                                    selected = mode == current,
                                    onClick = { onSelect(mode) },
                                ).testTag("settings_theme_option_${mode.toStorageKey()}")
                                .padding(horizontal = NeoSpacing.md, vertical = NeoSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = mode == current, onClick = { onSelect(mode) })
                        Text(
                            text = stringResource(id = labelRes),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(start = NeoSpacing.md),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("settings_theme_dialog_close"),
            ) {
                Text(stringResource(id = R.string.settings_theme_dialog_close))
            }
        },
    )
}

/**
 * Cabeçalho de identidade da tela: a mesma marca que é o ícone do launcher
 * (`brand/brainout-icon.svg`), com o nome do app e o subtítulo.
 *
 * A figura é decorativa — o nome do app já está em texto ao lado, então a
 * imagem não repete informação para o TalkBack.
 */
@Composable
private fun SettingsIdentityHeader() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NeoSpacing.md),
    ) {
        Image(
            painter = painterResource(UiR.drawable.neo_art_app_logo),
            contentDescription = null,
            modifier = Modifier.size(LOGO_SIZE),
        )
        Column(verticalArrangement = Arrangement.spacedBy(NeoSpacing.xxs)) {
            Text(
                text = stringResource(id = R.string.settings_app_name),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(id = R.string.settings_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun SettingsRow(
    option: SettingsOption,
    onClick: () -> Unit,
    testTag: String = "settings_option_${option.id}",
    enabled: Boolean = true,
    trailingLabel: String? = null,
) {
    val label = stringResource(id = option.labelRes)
    val isSignOut = option.kind == SettingsRowKind.SignOut
    val labelColor =
        when {
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = DISABLED_ALPHA)
            isSignOut -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.onSurface
        }
    val iconColor =
        when {
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = DISABLED_ALPHA)
            isSignOut -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(NeoRadii.card))
                .clickable(enabled = enabled, onClick = onClick)
                .testTag(testTag)
                .heightIn(min = NeoSizes.rowMinHeight)
                .padding(horizontal = NeoSpacing.md, vertical = NeoSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = labelColor,
            modifier = Modifier.weight(1f),
        )
        if (trailingLabel != null) {
            Text(
                text = trailingLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = NeoSpacing.sm),
            )
        }
        Box(
            modifier = Modifier.size(NeoSizes.icon),
            contentAlignment = Alignment.Center,
        ) {
            if (isSignOut) {
                Icon(
                    painter = painterResource(UiR.drawable.neo_ic_logout),
                    contentDescription = null,
                    tint = iconColor,
                )
            } else {
                Icon(
                    painter = painterResource(UiR.drawable.neo_ic_chevron_right),
                    contentDescription = null,
                    tint = iconColor,
                )
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun SettingsScreenPreview() {
    pucgo.joaopedrogmsilva.brainout.core.ui.theme.BrainOutTheme {
        SettingsScreen(onSignOut = {})
    }
}
