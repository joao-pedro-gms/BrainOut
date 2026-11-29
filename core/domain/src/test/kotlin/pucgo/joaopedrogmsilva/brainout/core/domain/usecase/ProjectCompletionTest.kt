// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.core.domain.usecase

import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Test
import pucgo.joaopedrogmsilva.brainout.core.domain.model.Task
import pucgo.joaopedrogmsilva.brainout.core.domain.model.TaskPriority
import pucgo.joaopedrogmsilva.brainout.core.domain.model.TaskStatus
import pucgo.joaopedrogmsilva.brainout.core.domain.notification.DeadlineNotificationScheduler
import pucgo.joaopedrogmsilva.brainout.core.domain.repository.TaskRepository
import java.time.Instant

/**
 * RN03 (E2.5) — conclusão cascata.
 *
 * A decisão de cascata, o teto de RN01 e a reconciliação de
 * `projects.is_completed` moram no repositório (uma única transação),
 * onde são testados com Room de verdade (`TaskRepositoryImplTest` e
 * `TaskSaveAuditTest`). Aqui se fixa o contrato do domínio: concluir e
 * reabrir passam pela mesma porta de escrita, e o lembrete de prazo é
 * reconciliado com o estado que o repositório devolveu.
 */
class ProjectCompletionTest {
    private val repository: TaskRepository = mockk()
    private val deadlineScheduler: DeadlineNotificationScheduler = mockk(relaxed = true)
    private val useCase = ChangeTaskStatusUseCase(repository, deadlineScheduler)

    private fun task(
        id: String = "t-1",
        status: TaskStatus = TaskStatus.DOING,
        dueDate: Instant? = null,
    ): Task =
        Task(
            id = id,
            projectId = "p-1",
            title = "Tarefa",
            priority = TaskPriority.MEDIUM,
            status = status,
            assigneeId = null,
            dueDate = dueDate,
            createdAt = Instant.parse("2026-09-21T10:00:00Z"),
        )

    @Test
    fun `concluir tarefa delega a cascata ao repositorio e cancela o lembrete`() =
        runTest {
            val current = task(id = "last", status = TaskStatus.DOING)
            val done = current.transitionTo(TaskStatus.DONE)
            coEvery { repository.changeStatus("last", TaskStatus.DONE) } returns done

            val result = useCase("last", TaskStatus.DONE)

            assertThat(result).isEqualTo(done)
            coVerify(exactly = 1) { repository.changeStatus("last", TaskStatus.DONE) }
            verify(exactly = 1) { deadlineScheduler.cancel("last") }
        }

    @Test
    fun `reabrir tarefa delega a cascata e reagenda o lembrete`() =
        runTest {
            val dueDate = Instant.now().plus(java.time.Duration.ofHours(4))
            val done =
                task(id = "reopen-me", status = TaskStatus.DOING, dueDate = dueDate)
                    .transitionTo(TaskStatus.DONE)
            val reopened = done.transitionTo(TaskStatus.DOING)
            coEvery { repository.changeStatus("reopen-me", TaskStatus.DOING) } returns reopened

            val result = useCase("reopen-me", TaskStatus.DOING)

            assertThat(result).isEqualTo(reopened)
            coVerify(exactly = 1) { repository.changeStatus("reopen-me", TaskStatus.DOING) }
            verify(exactly = 1) {
                deadlineScheduler.schedule(
                    taskId = "reopen-me",
                    triggerAt = match { it == dueDate.minus(DeadlineNotificationScheduler.REMINDER_LEAD) },
                )
            }
        }
}
