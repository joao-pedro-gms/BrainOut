// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.core.domain.usecase

import pucgo.joaopedrogmsilva.brainout.core.domain.error.UserNotFoundException
import pucgo.joaopedrogmsilva.brainout.core.domain.notification.DeadlineNotificationScheduler
import pucgo.joaopedrogmsilva.brainout.core.domain.repository.ActiveUserPort
import pucgo.joaopedrogmsilva.brainout.core.domain.repository.ProjectRepository
import pucgo.joaopedrogmsilva.brainout.core.domain.repository.TaskRepository
import javax.inject.Inject

/**
 * Caso de uso responsável por remover um [pucgo.joaopedrogmsilva.brainout.core.domain.model.Project].
 *
 * Tarefas e associações `project_tags` são removidas em cascata pela
 * implementação. Como o `ON DELETE CASCADE` não passa pelo scheduler,
 * o caso de uso lê os ids das tarefas **antes** de apagar o projeto e
 * cancela o lembrete de prazo de cada uma depois da exclusão — sem
 * isso, notificações órfãs continuariam agendadas no WorkManager.
 *
 * A operação exige uma conta ativa. O repositório valida que o projeto
 * pertence à conta atual antes de executar a exclusão em cascata; se
 * ela falhar, os lembretes são preservados (o projeto continua lá).
 */
class DeleteProjectUseCase
    @Inject
    constructor(
        private val repository: ProjectRepository,
        private val taskRepository: TaskRepository,
        private val deadlineScheduler: DeadlineNotificationScheduler,
        private val activeUser: ActiveUserPort,
    ) {
        /** @param projectId Identificador do projeto a remover. */
        suspend operator fun invoke(projectId: String) {
            activeUser.currentUser() ?: throw UserNotFoundException()
            val taskIds = taskRepository.findIdsByProject(projectId)
            repository.delete(projectId)
            taskIds.forEach(deadlineScheduler::cancel)
        }
    }
