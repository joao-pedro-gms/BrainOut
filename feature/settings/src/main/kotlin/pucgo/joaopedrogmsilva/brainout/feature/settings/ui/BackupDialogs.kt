// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.feature.settings.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import pucgo.joaopedrogmsilva.brainout.core.domain.usecase.MIN_PASSWORD_LENGTH
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoActionButton
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoTextField
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoVisibilityToggle
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoRadii
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSizes
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSpacing
import pucgo.joaopedrogmsilva.brainout.feature.settings.R

/**
 * Diálogos da seção de backup.
 *
 * A ordem da restauração é deliberada: primeiro a confirmação de
 * substituição, depois a escolha do arquivo e só então a senha.
 */
@Composable
internal fun BackupDialogs(
    passphraseState: BackupPassphraseUiState,
    showReplaceConfirm: Boolean,
    onExportConfirmed: (String) -> Unit,
    onRestoreConfirmed: (String) -> Unit,
    onReplaceConfirmed: () -> Unit,
    onDismissReplace: () -> Unit,
) {
    if (showReplaceConfirm) {
        RestoreConfirmDialog(
            onConfirm = onReplaceConfirmed,
            onDismiss = onDismissReplace,
        )
    }
    val mode = passphraseState.mode
    when (mode) {
        BackupPassphraseMode.Export ->
            BackupPassphraseDialog(
                titleRes = R.string.settings_backup_export_dialog_title,
                messageRes = R.string.settings_backup_export_dialog_message,
                passphraseState = passphraseState,
                requiresConfirmation = true,
                onConfirm = onExportConfirmed,
                onDismiss = passphraseState::clear,
            )
        BackupPassphraseMode.Restore ->
            BackupPassphraseDialog(
                titleRes = R.string.settings_backup_restore_dialog_title,
                messageRes = R.string.settings_backup_restore_dialog_message,
                passphraseState = passphraseState,
                requiresConfirmation = false,
                onConfirm = onRestoreConfirmed,
                onDismiss = passphraseState::clear,
            )
        null -> Unit
    }
}

/**
 * Diálogo de confirmação de substituição.
 *
 * Separate do diálogo de senha porque a ordem importa: primeiro o
 * usuário confirma que entende que os dados locais serão trocados,
 * depois escolhe o arquivo e só então informa a senha.
 */
@Composable
private fun RestoreConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(NeoRadii.modal),
        title = { Text(text = stringResource(id = R.string.settings_backup_replace_title)) },
        text = { Text(text = stringResource(id = R.string.settings_backup_replace_message)) },
        confirmButton = {
            NeoActionButton(
                text = stringResource(id = R.string.settings_backup_cta_confirm),
                onClick = onConfirm,
                modifier = Modifier.testTag(BackupTestTags.REPLACE_CONFIRM),
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier =
                    Modifier
                        .heightIn(min = NeoSizes.touchMin)
                        .testTag(BackupTestTags.CANCEL),
            ) {
                Text(text = stringResource(id = R.string.settings_backup_cta_cancel))
            }
        },
    )
}

/**
 * Diálogo que pede a senha de cifragem do backup.
 *
 * @param titleRes título do diálogo.
 * @param messageRes texto explicativo.
 * @param passphraseState estado transitório do diálogo.
 * @param requiresConfirmation se pede a confirmação da senha. Na
 *  exportação a senha é **criada** agora, então se confirma; na
 *  restauração ela já existe no arquivo — não há o que confirmar,
 *  e só o tamanho mínimo é validado.
 * @param onConfirm callback com a senha de confirmação.
 * @param onDismiss callback de cancelamento.
 */
@Composable
private fun BackupPassphraseDialog(
    titleRes: Int,
    messageRes: Int,
    passphraseState: BackupPassphraseUiState,
    requiresConfirmation: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    // Segredo nunca vai para o saved-state; visible pode.
    var confirmation by remember { mutableStateOf("") }
    var visible by rememberSaveable { mutableStateOf(false) }
    val confirmFocus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.imePadding(),
        shape = RoundedCornerShape(NeoRadii.modal),
        title = { Text(text = stringResource(id = titleRes)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(NeoSpacing.xs),
            ) {
                Text(text = stringResource(id = messageRes))
                BackupPasswordField(
                    value = passphraseState.passphrase,
                    labelRes = R.string.settings_backup_pwd_label,
                    testTag = BackupTestTags.PASSPHRASE_FIELD,
                    visible = visible,
                    isError = passphraseState.error != null,
                    onVisibilityChange = { visible = !visible },
                    onValueChange = passphraseState::onChange,
                    imeAction = if (requiresConfirmation) ImeAction.Next else ImeAction.Done,
                    onImeAction = {
                        if (requiresConfirmation) {
                            runCatching { confirmFocus.requestFocus() }
                        } else {
                            onConfirm(passphraseState.passphrase)
                        }
                    },
                )
                if (requiresConfirmation) {
                    BackupPasswordField(
                        value = confirmation,
                        labelRes = R.string.settings_backup_pwd_confirm_label,
                        testTag = BackupTestTags.PASSPHRASE_CONFIRM_FIELD,
                        visible = visible,
                        isError = passphraseState.error != null,
                        onVisibilityChange = null,
                        onValueChange = { confirmation = it },
                        imeAction = ImeAction.Done,
                        onImeAction = { onConfirm(confirmation) },
                        modifier = Modifier.focusRequester(confirmFocus),
                    )
                }
                passphraseState.error?.let { error -> PassphraseErrorText(error) }
            }
        },
        confirmButton = {
            NeoActionButton(
                text = stringResource(id = R.string.settings_backup_cta_confirm),
                onClick = {
                    // Sem campo de confirmação, a própria senha é a
                    // "confirmação": a validação compara só o tamanho.
                    onConfirm(if (requiresConfirmation) confirmation else passphraseState.passphrase)
                },
                modifier = Modifier.testTag(BackupTestTags.CONFIRM),
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier =
                    Modifier
                        .heightIn(min = NeoSizes.touchMin)
                        .testTag(BackupTestTags.CANCEL),
            ) {
                Text(text = stringResource(id = R.string.settings_backup_cta_cancel))
            }
        },
    )
}

/** Erro de validação da senha do backup, anunciado pelo leitor de tela. */
@Composable
private fun PassphraseErrorText(error: BackupPassphraseError) {
    Text(
        // O mínimo vem da política de senha do domínio, não de um
        // número solto no texto.
        text = stringResource(id = error.messageRes, MIN_PASSWORD_LENGTH),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
        modifier =
            Modifier
                .testTag(BackupTestTags.PASSPHRASE_ERROR)
                .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/**
 * Campo de senha do diálogo de backup.
 *
 * @param value texto digitado.
 * @param labelRes rótulo do campo.
 * @param testTag tag de teste.
 * @param visible se a senha está revelada.
 * @param isError se o campo está em estado de erro (validação falhou).
 * @param onVisibilityChange alterna a revelação; `null` omite o botão.
 * @param onValueChange callback de digitação.
 */
@Composable
private fun BackupPasswordField(
    value: String,
    labelRes: Int,
    testTag: String,
    visible: Boolean,
    isError: Boolean,
    onVisibilityChange: (() -> Unit)?,
    onValueChange: (String) -> Unit,
    imeAction: ImeAction = ImeAction.Done,
    onImeAction: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val showLabel = stringResource(id = R.string.settings_backup_visibility_show)
    val hideLabel = stringResource(id = R.string.settings_backup_visibility_hide)
    NeoTextField(
        value = value,
        onValueChange = onValueChange,
        label = stringResource(id = labelRes),
        modifier =
            modifier
                .fillMaxWidth()
                .testTag(testTag),
        singleLine = true,
        isError = isError,
        visualTransformation =
            if (visible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
        keyboardOptions =
            KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = imeAction,
            ),
        keyboardActions = KeyboardActions(onDone = { onImeAction() }, onNext = { onImeAction() }),
        trailingIcon =
            if (onVisibilityChange == null) {
                null
            } else {
                {
                    NeoVisibilityToggle(
                        visible = visible,
                        showLabel = showLabel,
                        hideLabel = hideLabel,
                        onToggle = { onVisibilityChange() },
                        modifier = Modifier.testTag(BackupTestTags.PASSPHRASE_TOGGLE),
                    )
                }
            },
    )
}
