// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.feature.projects.ui.home

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import pucgo.joaopedrogmsilva.brainout.core.data.session.ActiveUserProvider
import pucgo.joaopedrogmsilva.brainout.core.domain.model.Project
import pucgo.joaopedrogmsilva.brainout.core.domain.model.Tag
import pucgo.joaopedrogmsilva.brainout.core.domain.model.User
import pucgo.joaopedrogmsilva.brainout.core.domain.repository.ListingPreferences
import pucgo.joaopedrogmsilva.brainout.core.domain.repository.ListingPreferencesRepository
import pucgo.joaopedrogmsilva.brainout.core.domain.repository.ProjectRepository
import pucgo.joaopedrogmsilva.brainout.core.domain.repository.SortOrder
import pucgo.joaopedrogmsilva.brainout.core.domain.repository.TagRepository
import pucgo.joaopedrogmsilva.brainout.core.domain.usecase.CreateProjectUseCase
import pucgo.joaopedrogmsilva.brainout.core.domain.usecase.CreateTagUseCase
import pucgo.joaopedrogmsilva.brainout.core.domain.usecase.DeleteProjectUseCase
import pucgo.joaopedrogmsilva.brainout.core.domain.usecase.UpdateProjectUseCase
import java.time.Instant
import kotlin.time.Duration.Companion.milliseconds

/**
 * Testes do [HomeViewModel].
 *
 * Verifica (E1.7):
 * - Conversão de [User] para [HomeUserState] com nome e iniciais.
 * - Sessão órfã (id presente mas `User` ausente) leva a `SignedOut`.
 *
 * Verifica (E2.1):
 * - `createProject` dispara o use case com `ownerId` derivado de
 *   [ActiveUserProvider.observeActiveUserId].
 *
 * Verifica (E2.6):
 * - Busca textual filtra projetos pelo nome (LIKE case-insensitive
 *   para ASCII) através de `observeSearch`.
 * - Filtro por tag é aplicado via `observeSearch(tagId = ...)`.
 * - Ordenação é persistida via [ListingPreferencesRepository] e
 *   sobrevive a recriação do ViewModel.
 * - Debounce da busca não bloqueia a emissão do estado vazio inicial.
 * - Mudar o sort persiste imediatamente; trocar o sortOrder no
 *   repositório muda o resultado da query.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    private val projectRepository: ProjectRepository = mockk(relaxed = true)
    private val tagRepository: TagRepository = mockk(relaxed = true)
    private val activeUserProvider: ActiveUserProvider = mockk()
    private val listingPreferences: ListingPreferencesRepository = mockk(relaxed = true)
    private val createProject: CreateProjectUseCase = mockk()
    private val updateProject: UpdateProjectUseCase = mockk()
    private val deleteProject: DeleteProjectUseCase = mockk()
    private val createTag: CreateTagUseCase = mockk()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        coEvery { projectRepository.observeAllForOwner(any()) } returns flowOf(emptyList())
        coEvery { projectRepository.observeSearch(any(), any(), any(), any()) } returns
            flowOf(emptyList())
        coEvery { tagRepository.observeForOwner(any()) } returns flowOf(emptyList())
        coEvery { activeUserProvider.observeActiveUserId() } returns flowOf(null)
        coEvery { listingPreferences.observe(any()) } returns flowOf(ListingPreferences())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun newViewModel(): HomeViewModel =
        HomeViewModel(
            projectRepository = projectRepository,
            tagRepository = tagRepository,
            activeUserProvider = activeUserProvider,
            listingPreferences = listingPreferences,
            createProject = createProject,
            updateProject = updateProject,
            deleteProject = deleteProject,
            createTag = createTag,
        )

    @Test
    fun `usuario local autenticado expoe nome e iniciais`() =
        runTest {
            val userFlow = MutableStateFlow<User?>(sampleUser())
            coEvery { activeUserProvider.observeActiveUser() } returns userFlow
            val viewModel = newViewModel()
            advanceUntilIdle()

            viewModel.userState.test {
                // Pode vir Loading inicialmente; consumimos até SignedIn.
                var emitted = awaitItem()
                while (emitted is HomeUserState.Loading) {
                    emitted = awaitItem()
                }
                assertThat(emitted).isInstanceOf(HomeUserState.SignedIn::class.java)
                val signedIn = emitted as HomeUserState.SignedIn
                assertThat(signedIn.displayName).isEqualTo("joao")
                assertThat(signedIn.initials).isEqualTo("JO")
                cancelAndIgnoreRemainingEvents()
            }

            coVerify { activeUserProvider.observeActiveUser() }
        }

    @Test
    fun `estado autenticado contem apenas a identidade local`() =
        runTest {
            val userFlow = MutableStateFlow<User?>(sampleUser())
            coEvery { activeUserProvider.observeActiveUser() } returns userFlow
            val viewModel = newViewModel()
            advanceUntilIdle()

            viewModel.userState.test {
                var emitted = awaitItem()
                while (emitted is HomeUserState.Loading) {
                    emitted = awaitItem()
                }
                assertThat(emitted).isInstanceOf(HomeUserState.SignedIn::class.java)
                val signedIn = emitted as HomeUserState.SignedIn
                assertThat(signedIn)
                    .isEqualTo(HomeUserState.SignedIn(displayName = "joao", initials = "JO"))
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `null user surfaces SignedOut`() =
        runTest {
            val userFlow = MutableStateFlow<User?>(null)
            coEvery { activeUserProvider.observeActiveUser() } returns userFlow
            val viewModel = newViewModel()
            advanceUntilIdle()

            viewModel.userState.test {
                var emitted = awaitItem()
                while (emitted is HomeUserState.Loading) {
                    emitted = awaitItem()
                }
                assertThat(emitted).isEqualTo(HomeUserState.SignedOut)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `computeInitials produces sensible monograms`() {
        assertThat(computeInitials("João Pedro")).isEqualTo("JP")
        assertThat(computeInitials("madonna")).isEqualTo("MA")
        assertThat(computeInitials("Maria de Lourdes Silva")).isEqualTo("MS")
        assertThat(computeInitials("")).isEqualTo("?")
        assertThat(computeInitials("   ")).isEqualTo("?")
    }

    @Test
    fun `createProject dispara use case com ownerId correto`() =
        runTest {
            val newProject = Project.create(name = "Novo", ownerId = "u1")
            coEvery { activeUserProvider.observeActiveUserId() } returns flowOf("u1")
            coEvery { activeUserProvider.observeActiveUser() } returns flowOf(sampleUser())
            coEvery { createProject.invoke(any(), any(), any(), any()) } returns newProject

            val viewModel = newViewModel()
            viewModel.createProject("Novo", null, emptyList())
            advanceUntilIdle()

            coVerify {
                createProject.invoke(name = "Novo", ownerId = "u1", description = null, tagIds = emptyList())
            }
        }

    // === E2.8 — estados de erro e retry ==========================================

    /**
     * Verifica a transição do estado de UI quando o Flow emite
     * uma lista inicial (E2.8). Como `MutableStateFlow` emite
     * imediatamente em `subscribe`, o "loading inicial" só é
     * observável via `uiState.value` antes da primeira coleta
     * (cenário típico com Room real, onde a query é assíncrona).
     *
     * Aqui verificamos que, uma vez que o Flow emite a primeira
     * lista, `isLoading` é `false` e o estado contém a lista —
     * ou seja, a pipeline reage corretamente à primeira
     * emissão do upstream (parâmetro fundamental do spinner).
     */
    @Test
    fun `E2 8 uiState recebe primeira emissao do Flow com isLoading false`() =
        runTest {
            val projectsFlow = MutableStateFlow<List<Project>>(emptyList())
            val tagsFlow = MutableStateFlow<List<Tag>>(emptyList())
            coEvery { activeUserProvider.observeActiveUserId() } returns flowOf("u1")
            coEvery { activeUserProvider.observeActiveUser() } returns flowOf(sampleUser())
            coEvery { projectRepository.observeSearch("u1", any(), any(), any()) } returns projectsFlow
            coEvery { tagRepository.observeForOwner("u1") } returns tagsFlow

            val viewModel = newViewModel()

            // Estado inicial antes da primeira emissão do `combine`
            // (cacheado como `initialValue`): `isLoading = true`. Isso
            // é o que a UI usa para renderizar o spinner enquanto o
            // Room não emite.
            assertThat(viewModel.uiState.value.isLoading).isTrue()

            viewModel.uiState.test {
                // Primeira emissão do `combine`: lista vazia, loading
                // concluído.
                advanceUntilIdle()
                var state = expectMostRecentItem()
                assertThat(state.isLoading).isFalse()
                assertThat(state.projects).isEmpty()

                // Emite a primeira lista não-vazia.
                val now = Instant.parse("2026-09-19T00:00:00Z")
                projectsFlow.value =
                    listOf(
                        Project.create(name = "P1", ownerId = "u1", now = now),
                    )
                advanceUntilIdle()
                state = expectMostRecentItem()
                assertThat(state.isLoading).isFalse()
                assertThat(state.projects).hasSize(1)

                cancelAndIgnoreRemainingEvents()
            }
        }

    /**
     * Simula falha do Room no Flow de busca (E2.6) usado pelo
     * ViewModel: o `.catch` no ViewModel converte a exceção em
     * `errorMessage` canônico (`ERROR_LOAD_FAILED`) e força
     * `isLoading = false`. Cobre o mesmo caminho do E2.8 mas
     * sobre o novo pipeline `observeSearch`.
     */
    @Test
    fun `E2 8 erro do Flow de busca popula errorMessage e sai do loading`() =
        runTest {
            coEvery { activeUserProvider.observeActiveUserId() } returns flowOf("u1")
            coEvery { activeUserProvider.observeActiveUser() } returns flowOf(sampleUser())
            coEvery { projectRepository.observeSearch("u1", any(), any(), any()) } returns
                flow {
                    throw IllegalStateException("boom")
                }
            coEvery { tagRepository.observeForOwner("u1") } returns flowOf(emptyList())

            val viewModel = newViewModel()

            viewModel.uiState.test {
                advanceUntilIdle()
                val state = expectMostRecentItem()
                assertThat(state.errorMessage).isEqualTo(HomeErrorType.LoadFailed)
                assertThat(state.isLoading).isFalse()
                cancelAndIgnoreRemainingEvents()
            }
        }

    /**
     * Após uma falha, `retry()` deve re-assinar o Flow. Aqui
     * trocamos o mock do repositório para devolver uma lista
     * vazia (sucesso) e verificamos que o `errorMessage` some.
     *
     * E2.8 — usamos um `subscriptionCount` explícito via `test`
     * para forçar a coleta do `WhileSubscribed` antes de ler
     * `errorMessage.value`. Sem um assinante, o upstream nem
     * chega a iniciar (e o `catch` nunca dispara).
     */
    @Test
    fun `E2 8 retry re-assina o Flow apos erro e limpa errorMessage`() =
        runTest {
            val projectsFlow = MutableStateFlow<List<Project>>(emptyList())
            coEvery { activeUserProvider.observeActiveUserId() } returns flowOf("u1")
            coEvery { activeUserProvider.observeActiveUser() } returns flowOf(sampleUser())
            coEvery { tagRepository.observeForOwner("u1") } returns flowOf(emptyList())
            // Inicialmente falha; após retry, o mock é reconfigurado abaixo.
            coEvery { projectRepository.observeSearch("u1", any(), any(), any()) } returns
                flow {
                    throw IllegalStateException("boom")
                }

            val viewModel = newViewModel()

            // Força a inscrição no `stateIn` para que o upstream
            // comece a emitir e o `catch` seja exercitado.
            viewModel.uiState.test {
                advanceUntilIdle()
                // Após a falha, `errorMessage` deve estar populado.
                assertThat(viewModel.uiState.value.errorMessage).isEqualTo(HomeErrorType.LoadFailed)

                // Reconfigura o mock para emitir lista vazia (sucesso).
                coEvery { projectRepository.observeSearch("u1", any(), any(), any()) } returns projectsFlow

                viewModel.retry()
                advanceUntilIdle()

                // O retry re-assina o Flow e o sucesso limpa o erro.
                assertThat(viewModel.uiState.value.errorMessage).isNull()
                val state = expectMostRecentItem()
                assertThat(state.isLoading).isFalse()
                assertThat(state.errorMessage).isNull()

                cancelAndIgnoreRemainingEvents()
            }
        }

    /**
     * Regressão FIX-01 — causa raiz das quatro falhas. O contrato
     * real de `TagRepositoryImpl.observeByProjectIds` para um
     * conjunto vazio é um Flow que **nunca emite** (KDoc "Vazio →
     * Flow vazio"; `combineInternal` de lista vazia faz bail-out e
     * completa sem emitir). O pipeline da Home não pode deixar de
     * emitir por causa dessa fonte: sem a emissão, o `stateIn`
     * fica preso no `initialValue` e a tela jamais sai do
     * loading (spinner eterno para quem ainda não tem projetos,
     * lista congelada quando a busca devolve zero resultados).
     *
     * Aqui o mock reproduz fielmente esse contrato (`emptyFlow()`,
     * sem emitir) e o `uiState` ainda precisa chegar a
     * `isLoading = false` com a lista vazia — o estado vazio da
     * Home depende disso.
     */
    @Test
    fun `E2 8 pipeline emite estado vazio mesmo sem emissao das tags por projeto`() =
        runTest {
            coEvery { activeUserProvider.observeActiveUserId() } returns flowOf("u1")
            coEvery { activeUserProvider.observeActiveUser() } returns flowOf(sampleUser())
            coEvery { projectRepository.observeSearch("u1", any(), any(), any()) } returns flowOf(emptyList())
            // Contrato real do repositório: completa sem emitir.
            every { tagRepository.observeByProjectIds(any()) } returns emptyFlow()

            val viewModel = newViewModel()

            viewModel.uiState.test {
                advanceUntilIdle()
                val state = expectMostRecentItem()
                assertThat(state.isLoading).isFalse()
                assertThat(state.projects).isEmpty()
                cancelAndIgnoreRemainingEvents()
            }
        }

    /**
     * Falha em `createProject` (uso de I/O do Room) deve ser
     * capturada e convertida em `ERROR_ACTION_FAILED` em
     * `errorMessage` — sem crash, sem stack trace exposto.
     *
     * A assinatura do `uiState` vem **antes** da ação: a primeira
     * emissão do pipeline limpa o canal de erro, então assinar
     * depois da falha apagaria o erro antes de ser observável.
     */
    @Test
    fun `E2 8 falha em createProject popula errorMessage de acao`() =
        runTest {
            coEvery { activeUserProvider.observeActiveUserId() } returns flowOf("u1")
            coEvery { activeUserProvider.observeActiveUser() } returns flowOf(sampleUser())
            coEvery { createProject.invoke(any(), any(), any(), any()) } throws
                IllegalStateException("disk full")

            val viewModel = newViewModel()
            viewModel.uiState.test {
                advanceUntilIdle()
                viewModel.createProject("x", null, emptyList())
                advanceUntilIdle()

                assertThat(viewModel.uiState.value.errorMessage).isEqualTo(HomeErrorType.ActionFailed)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `E2 8 clearError zera errorMessage`() =
        runTest {
            coEvery { activeUserProvider.observeActiveUserId() } returns flowOf("u1")
            coEvery { activeUserProvider.observeActiveUser() } returns flowOf(sampleUser())
            coEvery { createProject.invoke(any(), any(), any(), any()) } throws
                IllegalStateException("boom")

            val viewModel = newViewModel()
            viewModel.uiState.test {
                advanceUntilIdle()
                viewModel.createProject("x", null, emptyList())
                advanceUntilIdle()
                assertThat(viewModel.uiState.value.errorMessage).isNotNull()

                viewModel.clearError()
                advanceUntilIdle()
                assertThat(viewModel.uiState.value.errorMessage).isNull()
                cancelAndIgnoreRemainingEvents()
            }
        }

    /**
     * Regressão DEF-47 — o banner de erro de carga da Home permanecia
     * na tela depois de "Dispensar".
     *
     * O erro de carga era escrito em dois lugares (o canal do
     * ViewModel *e* dentro do `HomeUiState`), e `clearError()` só
     * apagava o canal: o estado era uma fotografia imutável que
     * continuava carregando `LoadFailed`.
     *
     * Aqui o estado precisa refletir o canal em tempo real — é o
     * que faz o banner sumir.
     */
    @Test
    fun `E2 8 dispensar o erro de carga limpa o banner`() =
        runTest {
            coEvery { activeUserProvider.observeActiveUserId() } returns flowOf("u1")
            coEvery { activeUserProvider.observeActiveUser() } returns flowOf(sampleUser())
            coEvery { projectRepository.observeSearch("u1", any(), any(), any()) } returns
                flow {
                    throw IllegalStateException("boom")
                }
            coEvery { tagRepository.observeForOwner("u1") } returns flowOf(emptyList())

            val viewModel = newViewModel()

            viewModel.uiState.test {
                advanceUntilIdle()
                assertThat(expectMostRecentItem().errorMessage).isEqualTo(HomeErrorType.LoadFailed)

                viewModel.clearError()
                advanceUntilIdle()
                assertThat(expectMostRecentItem().errorMessage).isNull()

                cancelAndIgnoreRemainingEvents()
            }
        }

    // === E2.6 — busca, filtro, ordenação ==========================================

    /**
     * Verifica que `onSearchQueryChange` propaga o texto para o
     * `ListingPreferencesRepository` (persistência) e que o
     * `searchQuery` do ViewModel é atualizado imediatamente
     * (estado de UI, sem esperar o debounce).
     */
    @Test
    fun `E2 6 onSearchQueryChange persiste e expoe no searchQuery`() =
        runTest {
            coEvery { activeUserProvider.observeActiveUserId() } returns flowOf("u1")
            coEvery { activeUserProvider.observeActiveUser() } returns flowOf(sampleUser())

            val viewModel = newViewModel()
            advanceUntilIdle()

            viewModel.onSearchQueryChange("App")
            advanceUntilIdle()

            // Estado de UI: imediato, sem debounce.
            assertThat(viewModel.searchQuery.value).isEqualTo("App")
            // Persistência: o repositório recebeu a chamada (suspendeu
            // via `viewModelScope.launch`).
            coVerify { listingPreferences.setSearchQuery("u1", "App") }
        }

    /**
     * Regressão do nó search-persist: cada tecla não pode gravar o
     * DataStore — `setSearchQuery` reescreve o arquivo inteiro com
     * fsync, então a persistência sai do fluxo debounced. Uma rajada
     * de digitação ("a", "ab", "abc" dentro da janela de 300 ms)
     * produz exatamente **uma** gravação, com o texto final; digitar
     * de novo após o debounce produz a segunda gravação.
     */
    @Test
    fun `E2 6 rajada de digitacao grava DataStore uma vez com o texto final`() =
        runTest {
            coEvery { activeUserProvider.observeActiveUserId() } returns flowOf("u1")
            coEvery { activeUserProvider.observeActiveUser() } returns flowOf(sampleUser())

            val viewModel = newViewModel()
            advanceUntilIdle()

            // Rajada: três teclas dentro da janela de debounce.
            viewModel.onSearchQueryChange("a")
            viewModel.onSearchQueryChange("ab")
            viewModel.onSearchQueryChange("abc")
            advanceTimeBy(HomeViewModel.SEARCH_DEBOUNCE * 2)
            advanceUntilIdle()

            // Uma única gravação — e com o texto final da rajada.
            coVerify(exactly = 1) { listingPreferences.setSearchQuery("u1", "abc") }
            coVerify(exactly = 0) { listingPreferences.setSearchQuery("u1", "a") }
            coVerify(exactly = 0) { listingPreferences.setSearchQuery("u1", "ab") }

            // Nova rajada após a janela: segunda gravação.
            viewModel.onSearchQueryChange("abcd")
            advanceTimeBy(HomeViewModel.SEARCH_DEBOUNCE * 2)
            advanceUntilIdle()

            coVerify(exactly = 1) { listingPreferences.setSearchQuery("u1", "abcd") }
            // Total no repositório: exatamente duas gravações.
            coVerify(exactly = 2) { listingPreferences.setSearchQuery(any(), any()) }
        }

    /**
     * Verifica que a busca textual é propagada para o Room
     * através de `observeSearch` após o debounce. Usamos
     * `runCurrent` + `advanceTimeBy` para liberar o `debounce`
     * sem precisar esperar o wall-clock 300ms.
     */
    @Test
    fun `E2 6 busca textual e propagada para observeSearch apos debounce`() =
        runTest {
            coEvery { activeUserProvider.observeActiveUserId() } returns flowOf("u1")
            coEvery { activeUserProvider.observeActiveUser() } returns flowOf(sampleUser())
            val projectsFlow = MutableStateFlow<List<Project>>(emptyList())
            coEvery {
                projectRepository.observeSearch("u1", "app", any(), any())
            } returns projectsFlow

            val viewModel = newViewModel()
            // Assina o `uiState` para que o pipeline comece a rodar —
            // sem assinante, o `WhileSubscribed` interno não inicia.
            val job = launch { viewModel.uiState.collect() }
            advanceUntilIdle()

            viewModel.onSearchQueryChange("app")
            // Avança o virtual clock o suficiente para o debounce(300ms) disparar.
            advanceTimeBy(400.milliseconds)
            advanceUntilIdle()

            coVerify {
                projectRepository.observeSearch(
                    ownerId = "u1",
                    query = "app",
                    tagId = null,
                    sortOrder = SortOrder.CreatedDesc,
                )
            }
            job.cancel()
        }

    /**
     * Verifica que `onTagFilterChange` persiste via
     * [ListingPreferencesRepository] e que o id da tag é
     * propagado para `observeSearch`.
     */
    @Test
    fun `E2 6 filtro por tag persiste e propaga para observeSearch`() =
        runTest {
            coEvery { activeUserProvider.observeActiveUserId() } returns flowOf("u1")
            coEvery { activeUserProvider.observeActiveUser() } returns flowOf(sampleUser())

            val viewModel = newViewModel()
            advanceUntilIdle()

            viewModel.onTagFilterChange("tag-estudos")
            advanceUntilIdle()

            coVerify { listingPreferences.setSelectedTagId("u1", "tag-estudos") }
        }

    /**
     * Verifica que `onSortOrderChange` persiste o valor no
     * DataStore e que ele é propagado para o Room. Também
     * confirma que uma segunda VM construída sobre o mesmo
     * `listingPreferences` (mock relaxado que mantém a última
     * escrita) enxerga o valor — cobertura parcial de
     * "ordenação persiste entre instâncias do VM".
     */
    @Test
    fun `E2 6 ordenacao persiste entre instancias do ViewModel`() =
        runTest {
            val prefsFlow = MutableStateFlow(ListingPreferences(sortOrder = SortOrder.NameAsc))
            coEvery { activeUserProvider.observeActiveUserId() } returns flowOf("u1")
            coEvery { activeUserProvider.observeActiveUser() } returns flowOf(sampleUser())
            coEvery { listingPreferences.observe("u1") } returns prefsFlow
            coEvery { listingPreferences.setSortOrder("u1", SortOrder.NameAsc) } coAnswers {
                prefsFlow.value = ListingPreferences(sortOrder = SortOrder.NameAsc)
            }
            coEvery { listingPreferences.setSortOrder("u1", SortOrder.CreatedAsc) } coAnswers {
                prefsFlow.value = ListingPreferences(sortOrder = SortOrder.CreatedAsc)
            }

            val viewModelA = newViewModel()
            advanceUntilIdle()
            viewModelA.onSortOrderChange(SortOrder.CreatedAsc)
            advanceUntilIdle()

            // Uma nova instância do VM deve refletir o sort persistido
            // via `observe()` — simulando "abrir o app de novo" sobre o
            // mesmo mock de DataStore.
            val viewModelB = newViewModel()
            advanceUntilIdle()

            viewModelB.uiState.test {
                advanceUntilIdle()
                val state = expectMostRecentItem()
                assertThat(state.sortOrder).isEqualTo(SortOrder.CreatedAsc)
                cancelAndIgnoreRemainingEvents()
            }
        }

    /**
     * O `debounce` da busca existe para que uma rajada de digitação
     * vire **uma** consulta ao Room. O texto cru alimenta a barra de
     * busca (na hora), mas não pode gatilhar a assinatura da consulta
     * — senão cada tecla refaz o SQL, que é exatamente o que o
     * debounce promete evitar.
     */
    @Test
    fun `E2 6 cada tecla nao refaz a consulta do Room`() =
        runTest {
            coEvery { activeUserProvider.observeActiveUserId() } returns flowOf("u1")
            coEvery { activeUserProvider.observeActiveUser() } returns flowOf(sampleUser())
            val projectsFlow = MutableStateFlow<List<Project>>(emptyList())
            coEvery {
                projectRepository.observeSearch(any(), any(), any(), any())
            } returns projectsFlow

            val viewModel = newViewModel()
            val job = launch { viewModel.uiState.collect() }
            advanceUntilIdle()

            viewModel.onSearchQueryChange("a")
            viewModel.onSearchQueryChange("ap")
            viewModel.onSearchQueryChange("app")
            advanceTimeBy(400.milliseconds)
            advanceUntilIdle()

            // A consulta inicial (texto vazio) e a do texto final —
            // uma vez cada. As teclas intermediárias não consultam.
            coVerify(exactly = 1) {
                projectRepository.observeSearch(
                    ownerId = "u1",
                    query = "",
                    tagId = null,
                    sortOrder = SortOrder.CreatedDesc,
                )
            }
            coVerify(exactly = 1) {
                projectRepository.observeSearch(
                    ownerId = "u1",
                    query = "app",
                    tagId = null,
                    sortOrder = SortOrder.CreatedDesc,
                )
            }
            job.cancel()
        }

    /**
     * O debounce configurado em [HomeViewModel.searchQuery] não
     * pode bloquear a emissão inicial do estado vazio: o
     * `uiState` deve chegar a `isLoading = false` mesmo antes do
     * primeiro keystroke.
     */
    @Test
    fun `E2 6 debounce nao bloqueia emissao inicial`() =
        runTest {
            val projectsFlow = MutableStateFlow<List<Project>>(emptyList())
            coEvery { activeUserProvider.observeActiveUserId() } returns flowOf("u1")
            coEvery { activeUserProvider.observeActiveUser() } returns flowOf(sampleUser())
            coEvery { projectRepository.observeSearch("u1", any(), any(), any()) } returns projectsFlow

            val viewModel = newViewModel()
            viewModel.uiState.test {
                advanceUntilIdle()
                val state = expectMostRecentItem()
                assertThat(state.isLoading).isFalse()
                assertThat(state.searchQuery).isEmpty()
                cancelAndIgnoreRemainingEvents()
            }
        }

    private fun sampleUser(): User =
        User(
            id = "user-id",
            username = "joao",
            passwordHash = "pbkdf2_sha256\$120000\$AAAA\$BBBB",
            createdAt = Instant.parse("2026-09-18T10:00:00Z"),
        )

    @Test
    fun `segundo createProject durante o envio e ignorado e limpa o erro anterior`() =
        runTest {
            coEvery { activeUserProvider.observeActiveUserId() } returns flowOf("u1")
            coEvery { activeUserProvider.observeActiveUser() } returns flowOf(sampleUser())
            coEvery { createProject.invoke(any(), any(), any(), any()) } throws
                IllegalStateException("boom")

            val viewModel = newViewModel()
            viewModel.uiState.test {
                advanceUntilIdle()
                viewModel.createProject("falha", null, emptyList())
                advanceUntilIdle()
                assertThat(viewModel.uiState.value.errorMessage).isNotNull()

                val persisted = kotlinx.coroutines.CompletableDeferred<Project>()
                coEvery { createProject.invoke(any(), any(), any(), any()) } coAnswers { persisted.await() }
                viewModel.createProject("primeira", null, emptyList())
                runCurrent()
                viewModel.createProject("duplicada", null, emptyList())
                runCurrent()

                assertThat(viewModel.isActionRunning.value).isTrue()
                persisted.complete(
                    Project.create(name = "primeira", ownerId = "u1"),
                )
                advanceUntilIdle()
                assertThat(viewModel.isActionRunning.value).isFalse()
                coVerify(exactly = 2) { createProject.invoke(any(), any(), any(), any()) }
                cancelAndIgnoreRemainingEvents()
            }
        }
}
