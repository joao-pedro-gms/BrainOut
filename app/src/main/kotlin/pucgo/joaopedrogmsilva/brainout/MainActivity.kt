// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.withContext
import pucgo.joaopedrogmsilva.brainout.core.data.local.dao.UserDao
import pucgo.joaopedrogmsilva.brainout.core.data.session.ActiveUserProvider
import pucgo.joaopedrogmsilva.brainout.core.data.session.SessionStore
import pucgo.joaopedrogmsilva.brainout.core.domain.model.ThemeMode
import pucgo.joaopedrogmsilva.brainout.core.domain.model.User
import pucgo.joaopedrogmsilva.brainout.core.domain.repository.ThemePreferencesRepository
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.BrainOutTheme
import pucgo.joaopedrogmsilva.brainout.navigation.BrainOutNavHost
import pucgo.joaopedrogmsilva.brainout.navigation.BrainOutRoutes
import pucgo.joaopedrogmsilva.brainout.notifications.NotificationPermissionStore
import javax.inject.Inject

private const val TAG = "BrainOut:MainActivity"

/**
 * Activity única do BrainOut.
 *
 * Hospeda o `NavHost` entregue no marco E1.3: Splash → Login/Register →
 * grafo principal com as 4 abas (Projetos, Tarefas, Painel e
 * Configurações) e o detalhe de projeto; "Sair" volta ao Login.
 *
 * Decide a rota inicial com base no [ActiveUserProvider] (E1.8):
 * - Se houver um [pucgo.joaopedrogmsilva.brainout.core.domain.model.User]
 *   ativo persistido em `DataStore` (via [pucgo.joaopedrogmsilva.brainout.core.data.session.SessionStore]),
 *   inicia em `MainGraph` — pulando Splash/Login.
 * - Caso contrário, mantém o comportamento original (Splash → Login).
 * - Um id persistido sem usuário no Room é sessão órfã: o id é limpo
 *   antes de decidir, e o app segue para o Splash.
 *
 * Permissão de notificações (E3.6): a **primeira composição da Home**
 * pede `POST_NOTIFICATIONS` (Android 13+) uma única vez — a flag
 * "já pedido" é persistida em [NotificationPermissionStore]
 * (SessionStore/DataStore). Negativa mostra um toast explicativo e
 * não insiste nas próximas entradas. O pedido mora no destino Home do
 * NavHost, e não na raiz: em instalação limpa, a primeira composição
 * da árvore é a tela de splash, e o diálogo do sistema aparecia
 * antes do login (DEF-45).
 *
 * O NavController é criado via `rememberNavController()` para sobreviver
 * a recomposições enquanto a Activity existir; cada destino individual
 * recebe callbacks `lambda` em vez de acessar o controller diretamente,
 * o que facilita testes isolados de cada tela.
 *
 * Tema (NB-06, E4.5): esta Activity é o **ponto único de resolução**
 * do tema. Lê a preferência persistida
 * ([ThemePreferencesRepository] — System/Light/Dark), consulta
 * `isSystemInDarkTheme()` uma única vez e aplica a precedência
 * ([ThemeMode.resolvesToDark]); o booleano resultante é repassado ao
 * [BrainOutTheme], que o propaga para toda a árvore. Nenhum subtree
 * recalcula por conta própria (plano §3.2.2).
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var activeUserProvider: ActiveUserProvider

    @Inject
    lateinit var notificationPermissionStore: NotificationPermissionStore

    @Inject
    lateinit var themePreferencesRepository: ThemePreferencesRepository

    @Inject
    lateinit var userDao: UserDao

    @Inject
    lateinit var sessionStore: SessionStore

    /** Tema persistido, com fallback para o sistema se o DataStore falhar. */
    private fun themeModeFlow(): Flow<ThemeMode> =
        themePreferencesRepository
            .observe()
            .catch { error ->
                Log.w(TAG, "Falha ao ler o tema persistido; usando o sistema", error)
                emit(ThemeMode.SYSTEM)
            }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(TAG, "onCreate: Inicializando MainActivity")
        enableEdgeToEdge()
        setContent {
            // Preferência de tema reativa: `null` = ainda não lida. O
            // operador roda fora da composição (lint proíbe operadores de
            // Flow no corpo de um composable) e um DataStore corrompido
            // não derruba a abertura do app.
            val themeMode by themeModeFlow().collectAsState(initial = null)
            val systemInDarkTheme = isSystemInDarkTheme()
            val resolvedDarkTheme = (themeMode ?: ThemeMode.SYSTEM).resolvesToDark(systemInDarkTheme)

            BrainOutTheme(darkTheme = resolvedDarkTheme) {
                LegacyAccountNotice(userDao)
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    val navController = rememberNavController()
                    if (themeMode == null) {
                        // Enquanto a preferência não chega não componhamos o
                        // app: evita o flash do tema errado na primeira abertura.
                        LoadingIndicator()
                    } else {
                        MainRoot(
                            navController = navController,
                            activeUserProvider = activeUserProvider,
                            notificationPermissionStore = notificationPermissionStore,
                            sessionStore = sessionStore,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Spinner de tela cheia usado pelos estados de carregamento da raiz
 * (preferência de tema e rota inicial). Um componente para os dois —
 * mesma cor, mesmo alinhamento.
 */
@Composable
private fun LoadingIndicator() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

/**
 * Resolve a rota inicial antes de montar o `NavHost` e delega para
 * [BrainOutNavHost] quando pronta. Mostra um spinner enquanto a
 * leitura do `DataStore` está em voo.
 */
@Composable
private fun MainRoot(
    navController: androidx.navigation.NavHostController,
    activeUserProvider: ActiveUserProvider,
    notificationPermissionStore: NotificationPermissionStore,
    sessionStore: SessionStore,
) {
    var startDestination by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        startDestination =
            resolveStartDestination {
                resolveActiveSession(
                    currentUserId = sessionStore::currentUserId,
                    currentUser = activeUserProvider::currentActiveUser,
                    clearSession = sessionStore::clearSession,
                )
            }
    }

    when (val current = startDestination) {
        null -> LoadingIndicator()
        else ->
            BrainOutNavHost(
                navController = navController,
                activeUserProvider = activeUserProvider,
                notificationPermissionStore = notificationPermissionStore,
                startDestination = current,
            )
    }
}

/**
 * Resolve a sessão ativa e limpa o id órfão (id persistido sem usuário
 * no Room) antes de responder. Devolve `true` se há usuário ativo.
 */
internal suspend fun resolveActiveSession(
    currentUserId: suspend () -> String?,
    currentUser: suspend () -> User?,
    clearSession: suspend () -> Unit,
): Boolean {
    val userId = currentUserId()
    val user = if (userId == null) null else currentUser()
    if (userId != null && user == null) {
        // Limpar aqui evita que o próximo start repita a leitura
        // inútil e mantém o DataStore coerente.
        Log.w(TAG, "Sessão órfã para id=$userId; limpando a sessão")
        clearSession()
    }
    return user != null
}

internal suspend fun resolveStartDestination(hasActiveUser: suspend () -> Boolean): String {
    val activeUser =
        try {
            withContext(Dispatchers.IO) { hasActiveUser() }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Falha ao resolver a sessão ativa; indo para o Splash", error)
            false
        }
    val destination = if (activeUser) BrainOutRoutes.MainGraph else BrainOutRoutes.Splash
    Log.d(TAG, "Sessão ativa encontrada=$activeUser -> Rota inicial: $destination")
    return destination
}
