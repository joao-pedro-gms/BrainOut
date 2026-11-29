// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.core.data.repository

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import pucgo.joaopedrogmsilva.brainout.core.data.local.dao.CompletionStatsRow
import pucgo.joaopedrogmsilva.brainout.core.data.local.dao.PriorityCountRow
import pucgo.joaopedrogmsilva.brainout.core.data.local.dao.ProjectDao
import pucgo.joaopedrogmsilva.brainout.core.data.local.dao.TaskDao
import pucgo.joaopedrogmsilva.brainout.core.data.local.entity.ProjectEntity
import pucgo.joaopedrogmsilva.brainout.core.data.local.entity.TaskEntity
import pucgo.joaopedrogmsilva.brainout.core.domain.error.InvalidModelException
import pucgo.joaopedrogmsilva.brainout.core.domain.error.InvalidStateTransitionException
import pucgo.joaopedrogmsilva.brainout.core.domain.error.ProjectTaskLimitReachedException
import pucgo.joaopedrogmsilva.brainout.core.domain.error.TaskNotFoundException
import pucgo.joaopedrogmsilva.brainout.core.domain.model.TaskStatus
import pucgo.joaopedrogmsilva.brainout.core.domain.usecase.MAX_ACTIVE_TASKS_PER_PROJECT
import java.time.Instant

/**
 * Testes diretos do [TaskRepositoryImpl] (gap Kover 60% do módulo).
 *
 * Cobre persistência local, a matriz de transições e
 * as cascatas RN03 (E2.5) — incluindo o comportamento P0-2 de
 * `completeAndCascade`/`changeStatus` lançando [TaskNotFoundException]
 * em vez de `IllegalArgumentException` cru.
 */
class TaskRepositoryImplTest {
    @Test
    fun `findById mapeia entidade para dominio`() =
        runTest {
            val taskDao = FakeTaskDao()
            val task = sampleTask()
            taskDao.storage[task.id] = TaskEntity.fromDomain(task)
            val repository = newRepository(taskDao)

            assertThat(repository.findById(task.id)).isEqualTo(task)
        }

    @Test
    fun `findById retorna null quando ausente`() =
        runTest {
            assertThat(newRepository(FakeTaskDao()).findById("ausente")).isNull()
        }

    @Test
    fun `findIdsByProject devolve apenas ids de projeto da conta`() =
        runTest {
            val taskDao = FakeTaskDao()
            val t1 = sampleTask(projectId = "p1")
            val t2 = sampleTask(projectId = "p1").copy(id = "t-2")
            taskDao.storage[t1.id] = TaskEntity.fromDomain(t1)
            taskDao.storage[t2.id] = TaskEntity.fromDomain(t2)
            val repository = newRepository(taskDao)

            assertThat(repository.findIdsByProject("p1")).containsExactly(t1.id, t2.id)
            assertThat(repository.findIdsByProject("ausente")).isEmpty()
        }

    @Test
    fun `create persiste localmente`() =
        runTest {
            val taskDao = FakeTaskDao()
            val localTransaction = FakeLocalTransaction()
            val repository = TaskRepositoryImpl(taskDao, RecordingProjectDao(taskDao), testAccess(localTransaction))
            val task = sampleTask()

            repository.create(task)

            assertThat(taskDao.storage[task.id]?.toDomain()).isEqualTo(task)
        }

    @Test
    fun `update persiste localmente`() =
        runTest {
            val taskDao = FakeTaskDao()
            val localTransaction = FakeLocalTransaction()
            val repository = TaskRepositoryImpl(taskDao, RecordingProjectDao(taskDao), testAccess(localTransaction))
            val task = sampleTask()
            taskDao.storage[task.id] = TaskEntity.fromDomain(task)
            val updated = task.copy(title = "Título novo")

            repository.update(updated)

            assertThat(taskDao.storage[task.id]?.title).isEqualTo("Título novo")
        }

    @Test
    fun `update rejeita mudanca de status fora do fluxo de transicao`() =
        runTest {
            val taskDao = FakeTaskDao()
            val repository = TaskRepositoryImpl(taskDao, RecordingProjectDao(taskDao), testAccess())
            val task = sampleTask(status = TaskStatus.TODO)
            taskDao.storage[task.id] = TaskEntity.fromDomain(task)

            // RN03: `update` não pode gravar DONE sem a cascata do projeto.
            val thrown =
                runCatching { repository.update(task.copy(status = TaskStatus.DOING)) }
                    .exceptionOrNull()

            assertThat(thrown).isInstanceOf(InvalidModelException::class.java)
            assertThat(taskDao.storage[task.id]?.status).isEqualTo(TaskStatus.TODO.name)
        }

    @Test
    fun `create rejeita insercao quando o projeto esta no teto de ativas`() =
        runTest {
            val taskDao = FakeTaskDao()
            taskDao.activeCounts["p1"] = MAX_ACTIVE_TASKS_PER_PROJECT
            val localTransaction = FakeLocalTransaction()
            val repository = TaskRepositoryImpl(taskDao, RecordingProjectDao(taskDao), testAccess(localTransaction))
            val task = sampleTask()

            val thrown = runCatching { repository.create(task) }.exceptionOrNull()

            assertThat(thrown).isInstanceOf(ProjectTaskLimitReachedException::class.java)
            assertThat(taskDao.storage).doesNotContainKey(task.id)
        }

    @Test
    fun `changeStatus lanca TaskNotFoundException quando ausente`() =
        runTest {
            val repository = newRepository(FakeTaskDao())

            val thrown =
                runCatching { repository.changeStatus("ausente", TaskStatus.DONE) }
                    .exceptionOrNull()

            assertThat(thrown).isInstanceOf(TaskNotFoundException::class.java)
        }

    @Test
    fun `changeStatus aplica matriz localmente`() =
        runTest {
            val taskDao = FakeTaskDao()
            val localTransaction = FakeLocalTransaction()
            val repository = TaskRepositoryImpl(taskDao, RecordingProjectDao(taskDao), testAccess(localTransaction))
            val task = sampleTask(status = TaskStatus.DOING)
            taskDao.storage[task.id] = TaskEntity.fromDomain(task)

            val updated = repository.changeStatus(task.id, TaskStatus.DONE)

            assertThat(updated.status).isEqualTo(TaskStatus.DONE)
            assertThat(updated.completedAt).isNotNull()
            assertThat(taskDao.storage[task.id]?.status).isEqualTo(TaskStatus.DONE.name)
        }

    @Test
    fun `changeStatus rejeita transicao invalida sem gravar`() =
        runTest {
            val taskDao = FakeTaskDao()
            val localTransaction = FakeLocalTransaction()
            val repository = TaskRepositoryImpl(taskDao, RecordingProjectDao(taskDao), testAccess(localTransaction))
            val done = sampleTask(status = TaskStatus.DONE)
            taskDao.storage[done.id] = TaskEntity.fromDomain(done)

            val thrown =
                runCatching { repository.changeStatus(done.id, TaskStatus.TODO) }
                    .exceptionOrNull()

            assertThat(thrown).isInstanceOf(InvalidStateTransitionException::class.java)
        }

    @Test
    fun `changeStatus para DONE delega para a cascata de conclusao`() =
        runTest {
            val taskDao = FakeTaskDao()
            val projectDao = RecordingProjectDao(taskDao)
            val repository = TaskRepositoryImpl(taskDao, projectDao, testAccess())
            val task = sampleTask(status = TaskStatus.DOING)
            taskDao.storage[task.id] = TaskEntity.fromDomain(task)

            // RN03: o caminho público não pode gravar DONE sem cascata.
            repository.changeStatus(task.id, TaskStatus.DONE)

            assertThat(projectDao.completeCalls.map { it.taskId }).containsExactly(task.id)
            assertThat(projectDao.reopenCalls).isEmpty()
        }

    @Test
    fun `changeStatus saindo de DONE delega para a cascata de reabertura`() =
        runTest {
            val taskDao = FakeTaskDao()
            val projectDao = RecordingProjectDao(taskDao)
            val repository = TaskRepositoryImpl(taskDao, projectDao, testAccess())
            val task = sampleTask(status = TaskStatus.DONE)
            taskDao.storage[task.id] = TaskEntity.fromDomain(task)

            repository.changeStatus(task.id, TaskStatus.DOING)

            assertThat(projectDao.reopenCalls.map { it.first }).containsExactly(task.id)
            assertThat(projectDao.completeCalls).isEmpty()
        }

    @Test
    fun `delete de tarefa ausente lanca TaskNotFoundException`() =
        runTest {
            val localTransaction = FakeLocalTransaction()
            val repository =
                TaskRepositoryImpl(FakeTaskDao(), RecordingProjectDao(FakeTaskDao()), testAccess(localTransaction))

            val thrown = runCatching { repository.delete("ausente") }.exceptionOrNull()

            assertThat(thrown).isInstanceOf(TaskNotFoundException::class.java)
        }

    @Test
    fun `delete de tarefa ativa apaga a tarefa e dispara o cascade`() =
        runTest {
            val taskDao = FakeTaskDao()
            val projectDao = RecordingProjectDao(taskDao)
            val localTransaction = FakeLocalTransaction()
            val repository = TaskRepositoryImpl(taskDao, projectDao, testAccess(localTransaction))
            val task = sampleTask(status = TaskStatus.DOING)
            taskDao.storage[task.id] = TaskEntity.fromDomain(task)

            repository.delete(task.id)

            assertThat(taskDao.storage).doesNotContainKey(task.id)
            assertThat(projectDao.deleteCalls).containsExactly(
                DeleteCall(task.id, task.projectId, true),
            )
        }

    @Test
    fun `completeAndCascade lanca TaskNotFoundException quando ausente`() =
        runTest {
            val repository = newRepository(FakeTaskDao())

            val thrown =
                runCatching { repository.completeAndCascade("ausente") }
                    .exceptionOrNull()

            assertThat(thrown).isInstanceOf(TaskNotFoundException::class.java)
        }

    @Test
    fun `completeAndCascade retorna no-op quando ja DONE`() =
        runTest {
            val taskDao = FakeTaskDao()
            val localTransaction = FakeLocalTransaction()
            val repository = TaskRepositoryImpl(taskDao, RecordingProjectDao(taskDao), testAccess(localTransaction))
            val done = sampleTask(status = TaskStatus.DONE)
            taskDao.storage[done.id] = TaskEntity.fromDomain(done)

            assertThat(repository.completeAndCascade(done.id)).isEqualTo(done)
        }

    @Test
    fun `completeAndCascade encadeia TODO ate DONE e chama cascadeCompleteTask`() =
        runTest {
            val taskDao = FakeTaskDao()
            val projectDao = RecordingProjectDao(taskDao)
            val localTransaction = FakeLocalTransaction()
            val repository = TaskRepositoryImpl(taskDao, projectDao, testAccess(localTransaction))
            val todo = sampleTask(status = TaskStatus.TODO)
            taskDao.storage[todo.id] = TaskEntity.fromDomain(todo)

            repository.completeAndCascade(todo.id)

            assertThat(projectDao.completeCalls.map { it.taskId }).containsExactly(todo.id)
        }

    @Test
    fun `reopenAndCascade lanca TaskNotFoundException quando ausente`() =
        runTest {
            val repository = newRepository(FakeTaskDao())

            val thrown =
                runCatching { repository.reopenAndCascade("ausente", TaskStatus.DOING) }
                    .exceptionOrNull()

            assertThat(thrown).isInstanceOf(TaskNotFoundException::class.java)
        }

    @Test
    fun `reopenAndCascade recusa reabrir tarefa que nao esta DONE`() =
        runTest {
            val taskDao = FakeTaskDao()
            val repository = newRepository(taskDao)
            val todo = sampleTask(status = TaskStatus.TODO)
            taskDao.storage[todo.id] = TaskEntity.fromDomain(todo)

            val thrown =
                runCatching { repository.reopenAndCascade(todo.id, TaskStatus.DOING) }
                    .exceptionOrNull()

            assertThat(thrown).isInstanceOf(InvalidStateTransitionException::class.java)
        }

    @Test
    fun `observeCountByPriority preenche niveis 0 a 4 ausentes com zero`() =
        runTest {
            val taskDao = FakeTaskDao()
            taskDao.priorityCounts["u1"] = PriorityCountRow(priorityCode = 2, taskCount = 3)
            val repository = newRepository(taskDao)

            val counts = repository.observeCountByPriority("u1").first()

            assertThat(counts).hasSize(5)
            assertThat(counts.map { it.priorityCode }).containsExactly(0, 1, 2, 3, 4).inOrder()
            assertThat(counts[2].count).isEqualTo(3)
            assertThat(counts[0].count).isEqualTo(0)
            assertThat(counts[4].count).isEqualTo(0)
        }

    @Test
    fun `countActiveByProject delega para o DAO`() =
        runTest {
            val taskDao = FakeTaskDao()
            taskDao.activeCounts["p1"] = 7
            val repository = newRepository(taskDao)

            assertThat(repository.countActiveByProject("p1")).isEqualTo(7)
        }

    @Test
    fun `observeCompletionStats mapeia row para dominio`() =
        runTest {
            val taskDao = FakeTaskDao()
            taskDao.completionStats["u1"] =
                CompletionStatsRow(
                    totalCount = 10,
                    doneCount = 4,
                    doneThisWeekCount = 2,
                )
            val repository = newRepository(taskDao)

            val stats = repository.observeCompletionStats("u1", 0L).first()

            assertThat(stats.totalCount).isEqualTo(10)
            assertThat(stats.doneCount).isEqualTo(4)
            assertThat(stats.doneThisWeekCount).isEqualTo(2)
        }

    private fun newRepository(taskDao: TaskDao): TaskRepositoryImpl =
        TaskRepositoryImpl(taskDao, RecordingProjectDao(taskDao), testAccess())

    /** Registra uma chamada a `cascadeDeleteTask`. */
    private data class DeleteCall(
        val taskId: String,
        val projectId: String,
        val wasActive: Boolean,
    )

    /** Registra uma chamada a `cascadeCompleteTask`. */
    private data class CompleteCall(
        val taskId: String,
        val newStatus: String,
        val projectId: String,
    )

    /**
     * Fake de [TaskDao]. Armazena tarefas por id e mantém mapas de
     * contagem/estatísticas que os testes podem preencher diretamente.
     */
    private class FakeTaskDao : TaskDao {
        val storage: MutableMap<String, TaskEntity> = mutableMapOf()
        val activeCounts: MutableMap<String, Int> = mutableMapOf()
        val priorityCounts: MutableMap<String, PriorityCountRow> = mutableMapOf()
        val completionStats: MutableMap<String, CompletionStatsRow> = mutableMapOf()

        override fun observeForProject(projectId: String): Flow<List<TaskEntity>> =
            MutableStateFlow(storage.values.filter { it.projectId == projectId })

        override fun observeAllForOwner(ownerId: String): Flow<List<TaskEntity>> =
            MutableStateFlow(storage.values.toList())

        override fun observeCountByPriority(ownerId: String): Flow<List<PriorityCountRow>> =
            MutableStateFlow(priorityCounts.values.toList())

        override fun observeCompletionStats(
            ownerId: String,
            weekStartMillis: Long,
        ): Flow<CompletionStatsRow> =
            MutableStateFlow(
                completionStats[ownerId] ?: CompletionStatsRow(),
            )

        override suspend fun findById(id: String): TaskEntity? = storage[id]

        override suspend fun findIdsByProject(projectId: String): List<String> =
            storage.values.filter { it.projectId == projectId }.map { it.id }

        override suspend fun countActiveByProject(projectId: String): Int = activeCounts[projectId] ?: 0

        override suspend fun insert(task: TaskEntity) {
            check(!storage.containsKey(task.id)) { "id duplicado" }
            storage[task.id] = task
        }

        override suspend fun update(task: TaskEntity) {
            storage[task.id] = task
        }

        override suspend fun updateStatusAndCompletedAt(
            id: String,
            status: String,
            completedAt: Instant?,
        ) {
            val current = storage[id] ?: return
            storage[id] = current.copy(status = status, completedAt = completedAt)
        }

        override suspend fun deleteById(id: String) {
            storage.remove(id)
        }
    }

    /**
     * Fake de [ProjectDao] que registra as chamadas de cascata.
     * As cascatas delegam para o [TaskDao] compartilhado para simular
     * a escrita real do Room.
     *
     * As demais operações vêm do [FakeProjectDao] compartilhado.
     */
    private class RecordingProjectDao(
        private val taskDao: TaskDao,
    ) : FakeProjectDao() {
        init {
            projects["p1"] =
                ProjectEntity
                    .fromDomain(sampleProject())
        }

        val deleteCalls: MutableList<DeleteCall> = mutableListOf()
        val completeCalls: MutableList<CompleteCall> = mutableListOf()
        val reopenCalls: MutableList<Triple<String, String, String>> = mutableListOf()

        override suspend fun cascadeCompleteTask(
            taskDao: TaskDao,
            taskId: String,
            newStatus: String,
            completedAt: Instant,
            projectId: String,
        ) {
            completeCalls += CompleteCall(taskId, newStatus, projectId)
            taskDao.updateStatusAndCompletedAt(taskId, newStatus, completedAt)
        }

        override suspend fun cascadeReopenTask(
            taskDao: TaskDao,
            taskId: String,
            newStatus: String,
            projectId: String,
        ) {
            reopenCalls += Triple(taskId, newStatus, projectId)
            taskDao.updateStatusAndCompletedAt(taskId, newStatus, null)
        }

        override suspend fun cascadeDeleteTask(
            taskDao: TaskDao,
            taskId: String,
            projectId: String,
            wasActive: Boolean,
        ) {
            deleteCalls += DeleteCall(taskId, projectId, wasActive)
            taskDao.deleteById(taskId)
        }
    }
}
