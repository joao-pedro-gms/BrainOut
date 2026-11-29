// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.feature.settings.viewmodel

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import pucgo.joaopedrogmsilva.brainout.core.domain.model.ThemeMode
import pucgo.joaopedrogmsilva.brainout.core.domain.repository.ThemePreferencesRepository

/**
 * Testes do [ThemeViewModel] (NB-27): a tela de Configurações é a
 * única escritora da preferência de tema, e o modo observado é o que
 * a linha "Tema" exibe.
 *
 * O `stateIn(WhileSubscribed)` só atualiza o valor com um coletor
 * ativo — por isso cada teste assina antes de ler o estado.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ThemeViewModelTest {
    private val repository = FakeThemePreferencesRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `observa o modo persistido`() =
        runTest {
            repository.seed(ThemeMode.LIGHT)
            val viewModel = ThemeViewModel(repository)

            val collector = launch { viewModel.themeMode.collect {} }
            runCurrent()

            assertThat(viewModel.themeMode.value).isEqualTo(ThemeMode.LIGHT)
            collector.cancel()
        }

    @Test
    fun `grava a escolha e a emite de volta`() =
        runTest {
            val viewModel = ThemeViewModel(repository)

            val collector = launch { viewModel.themeMode.collect {} }
            runCurrent()

            viewModel.setThemeMode(ThemeMode.DARK)
            runCurrent()

            assertThat(repository.persisted).isEqualTo(ThemeMode.DARK)
            assertThat(viewModel.themeMode.value).isEqualTo(ThemeMode.DARK)
            collector.cancel()
        }

    /** Repositório em memória — nenhum DataStore no teste unitário. */
    private class FakeThemePreferencesRepository : ThemePreferencesRepository {
        private val mode = MutableStateFlow(ThemeMode.SYSTEM)

        var persisted: ThemeMode? = null
            private set

        fun seed(value: ThemeMode) {
            mode.value = value
        }

        override fun observe(): Flow<ThemeMode> = mode

        override suspend fun set(mode: ThemeMode) {
            persisted = mode
            this.mode.value = mode
        }
    }
}
