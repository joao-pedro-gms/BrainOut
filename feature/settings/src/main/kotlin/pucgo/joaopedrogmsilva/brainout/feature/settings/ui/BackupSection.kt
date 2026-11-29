// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.feature.settings.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.BrainOutTheme
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSizes
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSpacing
import pucgo.joaopedrogmsilva.brainout.feature.settings.R
import pucgo.joaopedrogmsilva.brainout.feature.settings.viewmodel.BackupSuccessType
import pucgo.joaopedrogmsilva.brainout.feature.settings.viewmodel.BackupUiState
import pucgo.joaopedrogmsilva.brainout.feature.settings.viewmodel.BackupViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Tipo MIME do arquivo de backup — o conteúdo é binário cifrado. */
private const val BACKUP_MIME_TYPE: String = "application/octet-stream"

/** Extensão do arquivo de backup. */
private const val BACKUP_FILE_EXTENSION: String = "bnbak"

/**
 * Seção de backup local dentro da tela de Configurações
 * (issue #214 — LOCAL-03).
 *
 * A seção expõe duas ações:
 *
 * - **Exportar** — pede a senha de cifragem, abre o seletor de
 *   documentos do sistema (Storage Access Framework) e grava o
 *   arquivo escolhido.
 * - **Restaurar** — pede a confirmação de substituição, abre o
 *   seletor para escolher o arquivo e, com a senha, substitui o
 *   conteúdo local.
 *
 * O seletor de arquivos é do sistema: o app **nunca** recebe acesso
 * amplo ao armazenamento — o usuário escolhe um arquivo por vez.
 *
 * @param onRestoreCompleted invocado depois de uma restauração bem
 *  sucedida — o `NavHost` usa o gancho para voltar à Home. A sessão
 *  **é preservada** pela restauração (as credenciais e as outras
 *  contas não são tocadas), então o usuário continua conectado.
 */
@Composable
fun BackupSection(
    onRestoreCompleted: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BackupViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val passphraseState = remember { BackupPassphraseUiState() }
    var showReplaceConfirm by rememberSaveable { mutableStateOf(false) }

    val exportLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE),
        ) { uri ->
            if (uri != null) {
                viewModel.export(uri)
            } else {
                viewModel.cancelPendingExport()
            }
            passphraseState.clear()
        }
    val importLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument(),
        ) { uri ->
            if (uri != null) {
                passphraseState.pendingRestoreUri = uri
                passphraseState.mode = BackupPassphraseMode.Restore
            }
        }

    LaunchedEffect(state.successType) {
        if (state.successType == BackupSuccessType.Restored) {
            // Consome o evento: sem o dismiss, o sucesso persistido no
            // estado re-disparava o gancho a cada recomposição da aba
            // e arrancava o usuário de Configurações.
            viewModel.dismissMessage()
            onRestoreCompleted()
        }
    }

    BackupContent(
        modifier = modifier,
        state = state,
        onExport = { passphraseState.start(BackupPassphraseMode.Export) },
        onRestore = {
            // A senha só é pedida depois da escolha do arquivo — a
            // senha pertence ao arquivo, não à confirmação.
            showReplaceConfirm = true
        },
        onDismissMessage = viewModel::dismissMessage,
    )

    if (state.restoreAccounts.isNotEmpty()) {
        BackupAccountDialog(state.restoreAccounts, viewModel::restoreSelected, viewModel::cancelRestore)
    }

    BackupDialogs(
        passphraseState = passphraseState,
        showReplaceConfirm = showReplaceConfirm,
        onExportConfirmed = { confirmation ->
            if (passphraseState.validate(confirmation)) {
                viewModel.prepareExport(passphraseState.passphrase)
                passphraseState.clear()
                exportLauncher.launch(defaultBackupFileName())
            }
        },
        onRestoreConfirmed = { confirmation ->
            val uri = passphraseState.pendingRestoreUri
            if (passphraseState.validate(confirmation) && uri != null) {
                passphraseState.mode = null
                passphraseState.pendingRestoreUri = null
                viewModel.inspect(uri, passphraseState.passphrase)
                passphraseState.clear()
            }
        },
        onReplaceConfirmed = {
            showReplaceConfirm = false
            importLauncher.launch(arrayOf("*/*"))
        },
        onDismissReplace = { showReplaceConfirm = false },
    )
}

/** Cartão com as duas ações de backup e a mensagem do último resultado. */
@Composable
internal fun BackupContent(
    state: BackupUiState,
    onExport: () -> Unit,
    onRestore: () -> Unit,
    onDismissMessage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(NeoSpacing.xs),
    ) {
        SettingsSectionHeader(R.string.settings_section_backup)
        SettingsCard {
            SettingsRow(
                option =
                    SettingsOption(
                        SettingsRowKind.Local,
                        "export_backup",
                        R.string.settings_option_export_backup,
                    ),
                onClick = onExport,
                testTag = BackupTestTags.EXPORT_ROW,
                // Enquanto uma operação está em andamento as linhas
                // ficam inativas: sem isso, um segundo toque abriria
                // outro seletor de arquivos por cima do primeiro.
                enabled = !state.isBusy,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsRow(
                option =
                    SettingsOption(
                        SettingsRowKind.Local,
                        "restore_backup",
                        R.string.settings_option_restore_backup,
                    ),
                onClick = onRestore,
                testTag = BackupTestTags.RESTORE_ROW,
                enabled = !state.isBusy,
            )
        }
        Text(
            text = stringResource(id = R.string.settings_backup_description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = NeoSpacing.xxs),
        )
        if (state.isBusy) {
            // Antes a operação só desabilitava as linhas: o usuário não
            // sabia se algo estava acontecendo, e o TalkBack não
            // anunciava nada.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(NeoSpacing.xs),
                modifier =
                    Modifier
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .testTag(BackupTestTags.PROGRESS),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(NeoSizes.iconMeta))
                Text(
                    text = stringResource(id = R.string.settings_backup_in_progress),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        BackupMessage(state = state, onDismiss = onDismissMessage)
    }
}

/**
 * Nome de arquivo sugerido na exportação.
 *
 * A data é a de hoje, no fuso do aparelho, no formato ISO (`yyyy-MM-dd`)
 * — o mesmo do arquivo registrado em `docs/qa/LOCAL-03.md`. O formato é
 * independente do idioma do aparelho: o padrão ISO não depende de
 * locale, ao contrário de um `SimpleDateFormat` com padrão livre.
 */
internal fun defaultBackupFileName(today: LocalDate = LocalDate.now()): String =
    "brainout-backup-${today.format(DateTimeFormatter.ISO_LOCAL_DATE)}.$BACKUP_FILE_EXTENSION"

/** Identificadores usados por testes Compose. */
object BackupTestTags {
    const val EXPORT_ROW: String = "settings_option_export_backup"
    const val RESTORE_ROW: String = "settings_option_restore_backup"
    const val PASSPHRASE_FIELD: String = "settings_backup_pwd"
    const val PASSPHRASE_CONFIRM_FIELD: String = "settings_backup_pwd_confirm"
    const val PASSPHRASE_TOGGLE: String = "settings_backup_pwd_toggle"
    const val PASSPHRASE_ERROR: String = "settings_backup_pwd_error"
    const val CONFIRM: String = "settings_backup_confirm"
    const val CANCEL: String = "settings_backup_cancel"
    const val REPLACE_CONFIRM: String = "settings_backup_replace_confirm"
    const val PROGRESS: String = "settings_backup_progress"
    const val MESSAGE: String = "settings_backup_message"
    const val MESSAGE_DISMISS: String = "settings_backup_message_dismiss"
    const val SUMMARY: String = "settings_backup_summary"
}

/**
 * Preview da seção com o estado inicial — o slot `backupContent` da
 * `SettingsScreen` fica vazio na preview da tela, então sem isto a
 * seção nunca aparecia em nenhuma preview.
 */
@Preview(showBackground = true)
@Composable
private fun BackupContentPreview() {
    BrainOutTheme {
        BackupContent(
            state = BackupUiState(),
            onExport = {},
            onRestore = {},
            onDismissMessage = {},
        )
    }
}
