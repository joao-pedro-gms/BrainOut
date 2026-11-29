// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.core.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import pucgo.joaopedrogmsilva.brainout.core.data.local.dao.ProjectDao
import pucgo.joaopedrogmsilva.brainout.core.data.local.dao.TaskDao
import pucgo.joaopedrogmsilva.brainout.core.data.local.entity.TaskEntity
import pucgo.joaopedrogmsilva.brainout.core.data.session.AccountAccess
import pucgo.joaopedrogmsilva.brainout.core.data.util.logDebug
import pucgo.joaopedrogmsilva.brainout.core.domain.error.InvalidModelException
import pucgo.joaopedrogmsilva.brainout.core.domain.error.InvalidStateTransitionException
import pucgo.joaopedrogmsilva.brainout.core.domain.error.OwnershipException
import pucgo.joaopedrogmsilva.brainout.core.domain.error.ProjectNotFoundException
import pucgo.joaopedrogmsilva.brainout.core.domain.error.ProjectTaskLimitReachedException
import pucgo.joaopedrogmsilva.brainout.core.domain.error.TaskNotFoundException
import pucgo.joaopedrogmsilva.brainout.core.domain.model.Task
import pucgo.joaopedrogmsilva.brainout.core.domain.model.TaskPriority
import pucgo.joaopedrogmsilva.brainout.core.domain.model.TaskStatus
import pucgo.joaopedrogmsilva.brainout.core.domain.repository.TaskCompletionStats
import pucgo.joaopedrogmsilva.brainout.core.domain.repository.TaskPriorityCount
import pucgo.joaopedrogmsilva.brainout.core.domain.repository.TaskRepository
import pucgo.joaopedrogmsilva.brainout.core.domain.usecase.MAX_ACTIVE_TASKS_PER_PROJECT
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "BrainOut:TaskRepo"

/** Persistência local de task, com transações Room para escritas e cascatas. */
@Singleton
// O port tem 15 operações; o limite do detekt para classe é 15.
@Suppress("TooManyFunctions")
class TaskRepositoryImpl
    @Inject
    constructor(
        private val taskDao: TaskDao,
        private val projectDao: ProjectDao,
        private val access: AccountAccess,
    ) : TaskRepository {
        override fun observeForProject(projectId: String): Flow<List<Task>> =
            access.observe(emptyList()) { owner ->
                if (projectDao.findById(projectId)?.ownerId == owner) {
                    taskDao.observeForProject(projectId).map { rows -> rows.map { it.toDomain() } }
                } else {
                    flowOf(emptyList())
                }
            }

        override fun observeAllForOwner(ownerId: String): Flow<List<Task>> =
            access.observeOwner(ownerId, emptyList()) {
                taskDao.observeAllForOwner(ownerId).map { rows ->
                    rows.map { it.toDomain() }
                }
            }

        override suspend fun findById(id: String): Task? =
            taskDao
                .findById(id)
                ?.takeIf {
                    access.owns(ownerOf(it.projectId))
                }?.toDomain()

        override suspend fun findIdsByProject(projectId: String): List<String> {
            val project = projectDao.findById(projectId) ?: return emptyList()
            if (!access.owns(project.ownerId)) return emptyList()
            return taskDao.findIdsByProject(projectId)
        }

        override suspend fun create(task: Task): Task {
            logDebug(TAG, "Criando tarefa id=${task.id}, title=${task.title}, projectId=${task.projectId}")
            val owner = ownerOf(task.projectId)
            access.write(owner) {
                validateAssignee(task, owner)
                // RN01 dentro da transação: duas criações concorrentes
                // não podem contar o mesmo estado e estourar o teto.
                val active = taskDao.countActiveByProject(task.projectId)
                if (active >= MAX_ACTIVE_TASKS_PER_PROJECT) {
                    throw ProjectTaskLimitReachedException(task.projectId, MAX_ACTIVE_TASKS_PER_PROJECT)
                }
                taskDao.insert(TaskEntity.fromDomain(task))
            }
            return task
        }

        override suspend fun update(task: Task): Task {
            logDebug(TAG, "Atualizando tarefa id=${task.id}, title=${task.title}, status=${task.status}")
            val stored = findById(task.id) ?: throw TaskNotFoundException(task.id)
            if (stored.projectId != task.projectId) throw OwnershipException()
            val owner = ownerOf(stored.projectId)
            access.write(owner) {
                // Leitura dentro da transação: um delete/conclusão
                // concorrente não é sobrescrito por um objeto velho.
                val persisted = taskDao.findById(task.id) ?: throw TaskNotFoundException(task.id)
                // RN03: `update` edita campos; status e completed_at só
                // mudam por changeStatus/completeAndCascade/reopenAndCascade,
                // que aplicam a cascata em `projects.is_completed`.
                if (persisted.status != task.status.name) {
                    throw InvalidModelException(
                        "Status da tarefa ${task.id} não pode mudar por update " +
                            "(persistido=${persisted.status}, recebido=${task.status})",
                    )
                }
                if (task.assigneeId != persisted.assigneeId) validateAssignee(task, owner)
                taskDao.update(TaskEntity.fromDomain(task).copy(completedAt = persisted.completedAt))
            }
            return task
        }

        override suspend fun changeStatus(
            id: String,
            target: TaskStatus,
        ): Task {
            logDebug(TAG, "Alterando status da tarefa id=$id para target=$target")
            // RN03: a porta pública não pode contornar a cascata.
            if (target == TaskStatus.DONE) return completeAndCascade(id)
            val stored = findById(id) ?: throw TaskNotFoundException(id)
            val owner = ownerOf(stored.projectId)
            return access.write(owner) {
                val persisted = taskDao.findById(id)?.toDomain() ?: throw TaskNotFoundException(id)
                if (persisted.status == TaskStatus.DONE) {
                    reopenWithinTransaction(persisted, target)
                } else {
                    val updated = persisted.transitionTo(target)
                    taskDao.update(TaskEntity.fromDomain(updated))
                    updated
                }
            }
        }

        override suspend fun delete(id: String) {
            logDebug(TAG, "Deletando tarefa id=$id")
            val current =
                taskDao.findById(id)?.takeIf { access.owns(ownerOf(it.projectId)) }
                    ?: throw TaskNotFoundException(id)
            val wasActive = current.status != TaskStatus.DONE.name
            access.write(ownerOf(current.projectId)) {
                projectDao.cascadeDeleteTask(
                    taskDao = taskDao,
                    taskId = id,
                    projectId = current.projectId,
                    wasActive = wasActive,
                )
            }
        }

        override suspend fun countActiveByProject(projectId: String): Int {
            access.requireOwner(ownerOf(projectId))
            return taskDao.countActiveByProject(projectId)
        }

        override fun observeCountByPriority(ownerId: String): Flow<List<TaskPriorityCount>> =
            access.observeOwner(ownerId, emptyList()) {
                taskDao.observeCountByPriority(ownerId).map { rows ->
                    val byCode = rows.associate { it.priorityCode to it.taskCount }
                    TaskPriority.VALID_CODES.map { code ->
                        TaskPriorityCount(priorityCode = code, count = byCode[code] ?: 0)
                    }
                }
            }

        override fun observeCompletionStats(
            ownerId: String,
            weekStartMillis: Long,
        ): Flow<TaskCompletionStats> =
            access.observeOwner(ownerId, TaskCompletionStats(0, 0, 0)) {
                taskDao.observeCompletionStats(ownerId, weekStartMillis).map { row ->
                    TaskCompletionStats(
                        totalCount = row.totalCount,
                        doneCount = row.doneCount,
                        doneThisWeekCount = row.doneThisWeekCount,
                    )
                }
            }

        override suspend fun completeAndCascade(taskId: String): Task {
            logDebug(TAG, "Concluindo tarefa id=$taskId em cascata com projeto")
            val stored = findById(taskId) ?: throw TaskNotFoundException(taskId)
            val owner = ownerOf(stored.projectId)
            return access.write(owner) {
                val persisted = taskDao.findById(taskId)?.toDomain() ?: throw TaskNotFoundException(taskId)
                if (persisted.status == TaskStatus.DONE) {
                    logDebug(TAG, "completeAndCascade: tarefa $taskId já em DONE — reidratando a cascata do projeto")
                    // Reconciliação nos dois sentidos, com a contagem
                    // dentro da mesma transação: marca se não há ativas,
                    // desmarca se ainda há.
                    val activeAfter = taskDao.countActiveByProject(persisted.projectId)
                    projectDao.updateIsCompleted(persisted.projectId, activeAfter == 0)
                    persisted
                } else {
                    // Encadeia a transição para respeitar a matriz do domínio
                    // (E1.4). Cada `transitionTo` valida a próxima etapa.
                    val doing = persisted.transitionTo(TaskStatus.DOING)
                    val done = doing.transitionTo(TaskStatus.DONE)
                    val completedAt =
                        done.completedAt
                            ?: Instant.now() // fallback defensivo: transitionTo popula
                    projectDao.cascadeCompleteTask(
                        taskDao = taskDao,
                        taskId = taskId,
                        newStatus = TaskStatus.DONE.name,
                        completedAt = completedAt,
                        projectId = persisted.projectId,
                    )
                    done
                }
            }
        }

        override suspend fun reopenAndCascade(
            taskId: String,
            target: TaskStatus,
        ): Task {
            logDebug(TAG, "Reabrindo tarefa id=$taskId para target=$target em cascata com projeto")
            if (target == TaskStatus.DONE) {
                throw InvalidStateTransitionException(
                    "reopenAndCascade aceita apenas estados ativos; use completeAndCascade para DONE",
                )
            }
            val stored = findById(taskId) ?: throw TaskNotFoundException(taskId)
            val owner = ownerOf(stored.projectId)
            return access.write(owner) {
                val persisted = taskDao.findById(taskId)?.toDomain() ?: throw TaskNotFoundException(taskId)
                reopenWithinTransaction(persisted, target)
            }
        }

        /** Reabertura com os guards de RN01/RN03, já dentro da transação. */
        private suspend fun reopenWithinTransaction(
            persisted: Task,
            target: TaskStatus,
        ): Task {
            if (persisted.status != TaskStatus.DONE) {
                throw InvalidStateTransitionException(
                    "Reabertura só é válida a partir de DONE; tarefa ${persisted.id} está em ${persisted.status}",
                )
            }
            // RN01: reabrir aumenta a contagem de ativas e não pode
            // ultrapassar o teto por um caminho que não seja `create`.
            val active = taskDao.countActiveByProject(persisted.projectId)
            if (active >= MAX_ACTIVE_TASKS_PER_PROJECT) {
                throw ProjectTaskLimitReachedException(persisted.projectId, MAX_ACTIVE_TASKS_PER_PROJECT)
            }
            val updated = persisted.transitionTo(target)
            // cascadeReopenTask é @Transaction — a reabertura da tarefa
            // e a desmarcação do projeto são aplicadas atomicamente.
            projectDao.cascadeReopenTask(
                taskDao = taskDao,
                taskId = persisted.id,
                newStatus = target.name,
                projectId = persisted.projectId,
            )
            return updated
        }

        private suspend fun ownerOf(projectId: String): String =
            projectDao.findById(projectId)?.ownerId ?: throw ProjectNotFoundException(projectId)
    }

private fun validateAssignee(
    task: Task,
    owner: String,
) {
    if (task.assigneeId != null && task.assigneeId != owner) throw OwnershipException()
}
