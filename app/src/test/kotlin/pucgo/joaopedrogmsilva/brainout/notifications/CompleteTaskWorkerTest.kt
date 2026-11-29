// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.notifications

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pucgo.joaopedrogmsilva.brainout.core.domain.error.TaskNotFoundException
import pucgo.joaopedrogmsilva.brainout.core.domain.model.Task
import pucgo.joaopedrogmsilva.brainout.core.domain.model.TaskStatus
import pucgo.joaopedrogmsilva.brainout.core.domain.notification.DeadlineNotificationScheduler
import pucgo.joaopedrogmsilva.brainout.core.domain.repository.TaskRepository
import pucgo.joaopedrogmsilva.brainout.core.domain.usecase.ChangeTaskStatusUseCase
import java.time.Instant

/**
 * Testes do [CompleteTaskWorker] (marco E3.6): o botão "Concluir" da
 * notificação deve alterar o status da Task via WorkManager —
 * exercitado aqui com Robolectric + [TestListenableWorkerBuilder],
 * exatamente o caminho que o WorkManager usa em produção.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class CompleteTaskWorkerTest {
    private lateinit var context: Context
    private lateinit var taskRepository: TaskRepository
    private lateinit var deadlineScheduler: DeadlineNotificationScheduler

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        taskRepository = io.mockk.mockk(relaxed = true)
        deadlineScheduler = io.mockk.mockk(relaxed = true)
    }

    private fun buildWorker(runAttemptCount: Int = 0): CompleteTaskWorker {
        val useCase = ChangeTaskStatusUseCase(taskRepository, deadlineScheduler)
        return TestListenableWorkerBuilder<CompleteTaskWorker>(context)
            .setInputData(workDataOf(DeadlineKeys.TASK_ID to "t1"))
            .setRunAttemptCount(runAttemptCount)
            .setWorkerFactory(completeTaskWorkerFactory(useCase))
            .build()
    }

    @Test
    fun `worker conclui task ativa com prazo`() =
        runBlocking {
            // DOING → DONE é uma transição válida na matriz TaskStatus
            // (TODO → DONE é proibida pela regra de domínio E1.4).
            //
            // A cascata de conclusão (marcar o projeto e cancelar
            // lembretes) vive dentro do repositório desde a unificação
            // do caminho de escrita: o use case chama
            // `changeStatus(taskId, DONE)` e a transação Room cuida do
            // resto.
            val task =
                Task.create(
                    projectId = "p1",
                    title = "Entrega do relatório",
                    status = TaskStatus.DOING,
                    dueDate = Instant.now().plus(java.time.Duration.ofHours(2)),
                )
            val done = task.transitionTo(TaskStatus.DONE)
            coEvery { taskRepository.changeStatus("t1", TaskStatus.DONE) } returns done

            val result = buildWorker().doWork()

            assertThat(result).isEqualTo(ListenableWorker.Result.success())
            coVerify(exactly = 1) { taskRepository.changeStatus("t1", TaskStatus.DONE) }
            // ChangeTaskStatusUseCase cancela o lembrete ao concluir (o id
            // cancelado é o id da Task criada dentro do use case).
            io.mockk.verify(exactly = 1) { deadlineScheduler.cancel(task.id) }
        }

    @Test
    fun `worker sem task_id falha imediatamente`() =
        runBlocking {
            val useCase = ChangeTaskStatusUseCase(taskRepository, deadlineScheduler)
            val worker =
                TestListenableWorkerBuilder<CompleteTaskWorker>(context)
                    .setWorkerFactory(completeTaskWorkerFactory(useCase))
                    .build()

            val result = worker.doWork()

            assertThat(result).isEqualTo(ListenableWorker.Result.failure())
            coVerify(exactly = 0) { taskRepository.completeAndCascade(any()) }
            coVerify(exactly = 0) { taskRepository.changeStatus(any(), any()) }
        }

    @Test
    fun `worker com tarefa inexistente termina com sucesso (idempotencia)`() =
        runBlocking {
            // E2.5 (PR #58): o caminho DONE passa por
            // `completeAndCascade(taskId)`; quando o id não existe,
            // o repositório lança `TaskNotFoundException` (Domínio) e o
            // worker encerra com `success()` — idempotente, não deve
            // reprocessar (P0-2).
            coEvery { taskRepository.completeAndCascade("t-desaparecida") } throws
                TaskNotFoundException("t-desaparecida")

            val useCase = ChangeTaskStatusUseCase(taskRepository, deadlineScheduler)
            val worker =
                TestListenableWorkerBuilder<CompleteTaskWorker>(context)
                    .setInputData(workDataOf(DeadlineKeys.TASK_ID to "t-desaparecida"))
                    .setWorkerFactory(completeTaskWorkerFactory(useCase))
                    .build()

            val result = worker.doWork()

            assertThat(result).isEqualTo(ListenableWorker.Result.success())
        }

    @Test
    fun `falha de SQLException pede retry e a terceira tentativa falha`() =
        runBlocking {
            // Room propaga falhas de banco como SQLException (não
            // IOException) — precisa ser tratada como transitória, com
            // teto para não reprocessar para sempre.
            coEvery { taskRepository.changeStatus("t1", TaskStatus.DONE) } throws
                java.sql.SQLException("banco indisponível")

            assertThat(buildWorker(runAttemptCount = 0).doWork())
                .isEqualTo(ListenableWorker.Result.retry())
            assertThat(buildWorker(runAttemptCount = 1).doWork())
                .isEqualTo(ListenableWorker.Result.retry())
            assertThat(buildWorker(runAttemptCount = 2).doWork())
                .isEqualTo(ListenableWorker.Result.failure())
        }
}
