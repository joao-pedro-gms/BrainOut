// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.feature.auth.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import pucgo.joaopedrogmsilva.brainout.feature.auth.R
import pucgo.joaopedrogmsilva.brainout.feature.auth.viewmodel.AuthErrorType

/**
 * Texto localizado de um [AuthErrorType].
 *
 * O ViewModel emite o **tipo** do erro; a escolha do texto é feita
 * aqui, na camada de UI — assim o mesmo erro aparece em pt/en sem
 * traduzir mensagem técnica nem duplicar texto na ViewModel.
 */
@Composable
internal fun AuthErrorType.text(): String = stringResource(messageRes())

/**
 * Erro de envio do formulário; nada é desenhado quando não há erro.
 *
 * Texto inline em cor de erro (não o `NeoErrorBanner` do design system):
 * o erro de formulário fica colado aos campos, sem ações. O nome evita
 * colisão com o componente Neo.
 */
@Composable
internal fun AuthErrorText(
    errorType: AuthErrorType?,
    testTag: String,
) {
    errorType?.let { type ->
        Text(
            text = type.text(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .testTag(testTag),
        )
    }
}

/** Recurso de string que descreve este erro. */
internal fun AuthErrorType.messageRes(): Int =
    when (this) {
        AuthErrorType.EmptyUsername -> R.string.auth_error_empty_username
        AuthErrorType.InvalidUsername -> R.string.auth_error_invalid_username
        AuthErrorType.EmptyPassword -> R.string.auth_error_empty_pwd
        AuthErrorType.ShortPassword -> R.string.auth_error_short_pwd
        AuthErrorType.InvalidCredentials -> R.string.auth_error_invalid_credentials
        AuthErrorType.DuplicateUsername -> R.string.auth_error_duplicate_username
        AuthErrorType.EmptyPasswordConfirmation -> R.string.auth_error_empty_pwd_confirmation
        AuthErrorType.PasswordMismatch -> R.string.auth_error_pwd_mismatch
        AuthErrorType.DomainRejected -> R.string.auth_error_domain
        AuthErrorType.Unexpected -> R.string.auth_error_unexpected
    }
