// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.core.domain.usecase

import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertThrows
import org.junit.Test
import pucgo.joaopedrogmsilva.brainout.core.domain.error.InvalidStateTransitionException
import pucgo.joaopedrogmsilva.brainout.core.domain.error.ProjectTaskLimitReachedException
import pucgo.joaopedrogmsilva.brainout.core.domain.error.TaskNotFoundException
import pucgo.joaopedrogmsilva.brainout.core.domain.model.Task
import pucgo.joaopedrogmsilva.brainout.core.domain.model.TaskStatus
import pucgo.joaopedrogmsilva.brainout.core.domain.notification.DeadlineNotificationScheduler
import pucgo.joaopedrogmsilva.brainout.core.domain.repository.TaskRepository
import java.time.Instant

/**
 * Testes do caso de uso [ChangeTaskStatusUseCase].
 *
 * A escolha do caminho de escrita (cascata para DONE, reabertura ao
 * sair de DONE, escrita simples nas transições intermediárias) e os
 * guards de RN01/RN03 vivem no [TaskRepository] — a cobertura deles
 * está em `TaskRepositoryImplTest` e `TaskSaveAuditTest`. Aqui o que
 * se verifica é o contrato do caso de uso: delegar a mudança à porta
 * e reconciliar o lembrete de prazo (marco E3.6), propagando as
 * exceções de domínio.
 */
class ChangeTaskStatusUseCaseTest {
    private val repository: TaskRepository = mockk()
    private val deadlineScheduler: DeadlineNotificationScheduler = mockk(relaxed = true)
    private val useCase = ChangeTaskStatusUseCase(repository, deadlineScheduler)

    private fun activeTask(
        status: TaskStatus = TaskStatus.DOING,
        dueDate: Instant? = Instant.now().plus(java.time.Duration.ofHours(4)),
    ): Task =
        Task.create(
            projectId = "p1",
            title = "Tarefa",
            status = status,
            dueDate = dueDate,
        )

    @Test
    fun `delega transicao intermediaria ao repositorio`() =
        runTest {
            val task = activeTask(status = TaskStatus.DOING)
            val target = task.transitionTo(TaskStatus.TODO)
            coEvery { repository.changeStatus(task.id, TaskStatus.TODO) } returns target

            val result = useCase(task.id, TaskStatus.TODO)

            assertThat(result).isEqualTo(target)
            coVerify(exactly = 1) { repository.changeStatus(task.id, TaskStatus.TODO) }
        }

    @Test
    fun `tarefa ativa sem prazo cancela lembrete remanescente`() =
        runTest {
            val task = activeTask(status = TaskStatus.DOING, dueDate = null)
            val target = task.transitionTo(TaskStatus.TODO)
            coEvery { repository.changeStatus(task.id, TaskStatus.TODO) } returns target

            useCase(task.id, TaskStatus.TODO)

            verify(exactly = 1) { deadlineScheduler.cancel(task.id) }
            verify(exactly = 0) { deadlineScheduler.schedule(any(), any()) }
        }

    @Test
    fun `propaga TaskNotFoundException sem tocar no lembrete`() =
        runTest {
            coEvery { repository.changeStatus("ausente", TaskStatus.DOING) } throws
                TaskNotFoundException("ausente")

            val ex =
                assertThrows(TaskNotFoundException::class.java) {
                    kotlinx.coroutines.runBlocking { useCase("ausente", TaskStatus.DOING) }
                }

            assertThat(ex.message).contains("ausente")
            verify(exactly = 0) { deadlineScheduler.schedule(any(), any()) }
            verify(exactly = 0) { deadlineScheduler.cancel(any()) }
        }

    @Test
    fun `propaga ProjectTaskLimitReachedException da reabertura`() =
        runTest {
            coEvery { repository.changeStatus("t1", TaskStatus.DOING) } throws
                ProjectTaskLimitReachedException("p1", MAX_ACTIVE_TASKS_PER_PROJECT)

            val ex =
                assertThrows(ProjectTaskLimitReachedException::class.java) {
                    kotlinx.coroutines.runBlocking { useCase("t1", TaskStatus.DOING) }
                }

            assertThat(ex.message).contains("$MAX_ACTIVE_TASKS_PER_PROJECT")
            verify(exactly = 0) { deadlineScheduler.schedule(any(), any()) }
            verify(exactly = 0) { deadlineScheduler.cancel(any()) }
        }

    @Test
    fun `propaga InvalidStateTransitionException do dominio`() =
        runTest {
            coEvery { repository.changeStatus("t1", TaskStatus.TODO) } throws
                InvalidStateTransitionException("Transição de status inválida: DONE -> TODO")

            val ex =
                assertThrows(InvalidStateTransitionException::class.java) {
                    kotlinx.coroutines.runBlocking { useCase("t1", TaskStatus.TODO) }
                }

            assertThat(ex.message).contains("DONE")
            verify(exactly = 0) { deadlineScheduler.schedule(any(), any()) }
            verify(exactly = 0) { deadlineScheduler.cancel(any()) }
        }
}
