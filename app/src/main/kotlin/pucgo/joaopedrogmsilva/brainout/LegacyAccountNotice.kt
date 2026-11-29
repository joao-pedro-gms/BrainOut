// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout

import android.util.Log
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import pucgo.joaopedrogmsilva.brainout.core.data.local.dao.UserDao
import pucgo.joaopedrogmsilva.brainout.core.data.local.entity.UserEntity
import pucgo.joaopedrogmsilva.brainout.core.data.util.maskEmail
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoActionButton
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoRadii

private const val TAG = "BrainOut:LegacyNotice"

/** Aviso persistente até confirmação; os antigos dados de login são apagados ao confirmar. */
@Composable
internal fun LegacyAccountNotice(dao: UserDao) {
    var migrated by remember { mutableStateOf(emptyList<UserEntity>()) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(dao) {
        migrated =
            try {
                dao.legacyLogins()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                // Falha de I/O na leitura não pode derrubar a composição:
                // sem a lista, o aviso simplesmente não aparece.
                Log.e(TAG, "Falha ao ler as contas legadas", error)
                emptyList()
            }
    }
    if (migrated.isEmpty()) return
    AlertDialog(
        onDismissRequest = {},
        shape = RoundedCornerShape(NeoRadii.modal),
        title = { Text(stringResource(R.string.account_migration_title)) },
        text = {
            Text(
                stringResource(
                    R.string.account_migration_body,
                    stringResource(R.string.account_migration_message),
                    // Mascara o login legado: o aviso aparece antes do
                    // login, então não expõe o e-mail em texto claro.
                    migrated.joinToString("\n") { "${it.legacyLogin.orEmpty().maskEmail()} → ${it.username}" },
                ),
                Modifier.verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = {
            NeoActionButton(
                text = stringResource(R.string.account_migration_ack),
                onClick = {
                    scope.launch {
                        try {
                            dao.dismissLegacyLogins()
                            migrated = emptyList()
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            // Falha de I/O não pode derrubar a composição:
                            // o aviso permanece e o usuário tenta de novo.
                            Log.e(TAG, "Falha ao confirmar o aviso de contas migradas", error)
                        }
                    }
                },
            )
        },
    )
}
