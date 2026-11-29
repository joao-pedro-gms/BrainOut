// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.core.domain.usecase

import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Test
import pucgo.joaopedrogmsilva.brainout.core.domain.error.ProjectNotFoundException
import pucgo.joaopedrogmsilva.brainout.core.domain.error.UserNotFoundException
import pucgo.joaopedrogmsilva.brainout.core.domain.model.User
import pucgo.joaopedrogmsilva.brainout.core.domain.notification.DeadlineNotificationScheduler
import pucgo.joaopedrogmsilva.brainout.core.domain.repository.ActiveUserPort
import pucgo.joaopedrogmsilva.brainout.core.domain.repository.ProjectRepository
import pucgo.joaopedrogmsilva.brainout.core.domain.repository.TaskRepository

/**
 * Testes do caso de uso [DeleteProjectUseCase]: tarefas e
 * `project_tags` caem por `ON DELETE CASCADE` do schema Room, mas o
 * scheduler de lembretes não — o caso de uso lê os ids das tarefas
 * antes da exclusão e cancela cada lembrete depois.
 *
 * A operação exige uma conta ativa; o repositório restringe a exclusão
 * aos dados dessa conta.
 */
class DeleteProjectUseCaseTest {
    private val repository: ProjectRepository = mockk(relaxed = true)
    private val taskRepository: TaskRepository = mockk(relaxed = true)
    private val deadlineScheduler: DeadlineNotificationScheduler = mockk(relaxed = true)
    private val activeUser: ActiveUserPort = mockk()
    private val useCase = DeleteProjectUseCase(repository, taskRepository, deadlineScheduler, activeUser)

    private fun usuario(): User =
        User.create(
            username = "pessoa",
            passwordHash = "hash",
        )

    @Test
    fun `delete le as tarefas antes de apagar e cancela cada lembrete depois`() =
        runTest {
            coEvery { activeUser.currentUser() } returns usuario()
            coEvery { taskRepository.findIdsByProject("p1") } returns listOf("t1", "t2")

            useCase("p1")

            // Ordem: ler ids → apagar o projeto → cancelar lembretes.
            coVerifyOrder {
                taskRepository.findIdsByProject("p1")
                repository.delete("p1")
                deadlineScheduler.cancel("t1")
                deadlineScheduler.cancel("t2")
            }
        }

    @Test
    fun `projeto sem tarefas apaga sem cancelar lembretes`() =
        runTest {
            coEvery { activeUser.currentUser() } returns usuario()
            coEvery { taskRepository.findIdsByProject("p1") } returns emptyList()

            useCase("p1")

            coVerify(exactly = 1) { repository.delete("p1") }
            verify(exactly = 0) { deadlineScheduler.cancel(any()) }
        }

    @Test
    fun `propaga ProjectNotFoundException do repositorio sem cancelar lembretes`() =
        runTest {
            coEvery { activeUser.currentUser() } returns usuario()
            coEvery { taskRepository.findIdsByProject("p9") } returns listOf("t9")
            coEvery { repository.delete("p9") } throws ProjectNotFoundException("p9")

            val erro =
                runCatching {
                    useCase("p9")
                }.exceptionOrNull()

            assertThat(erro).isInstanceOf(ProjectNotFoundException::class.java)
            assertThat(erro?.message).contains("p9")
            // O projeto continua existindo: os lembretes seguem válidos.
            verify(exactly = 0) { deadlineScheduler.cancel(any()) }
        }

    @Test
    fun `sem sessao nao apaga o projeto e o repositorio nao e tocado`() =
        runTest {
            coEvery { activeUser.currentUser() } returns null

            val erro =
                runCatching {
                    useCase("p1")
                }.exceptionOrNull()

            assertThat(erro).isInstanceOf(UserNotFoundException::class.java)
            coVerify(exactly = 0) { repository.delete(any()) }
            verify(exactly = 0) { deadlineScheduler.cancel(any()) }
        }
}
