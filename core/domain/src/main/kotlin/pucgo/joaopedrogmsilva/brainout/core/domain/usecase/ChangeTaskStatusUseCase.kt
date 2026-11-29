// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.core.domain.usecase

import pucgo.joaopedrogmsilva.brainout.core.domain.model.Task
import pucgo.joaopedrogmsilva.brainout.core.domain.model.TaskStatus
import pucgo.joaopedrogmsilva.brainout.core.domain.notification.DeadlineNotificationScheduler
import pucgo.joaopedrogmsilva.brainout.core.domain.notification.reconcileTaskReminder
import pucgo.joaopedrogmsilva.brainout.core.domain.repository.TaskRepository
import javax.inject.Inject

/**
 * Caso de uso responsável por alterar o [Task.status] de uma [Task]
 * **e** reconciliar o lembrete de prazo associado (marco E3.6).
 *
 * A escolha do caminho de escrita — `completeAndCascade` para DONE,
 * `reopenAndCascade` ao sair de DONE e `changeStatus` nas transições
 * intermediárias — mora no [TaskRepository]. A porta pública é o
 * único caminho de escrita de status, então a cascata de RN03 e o
 * teto de RN01 valem mesmo para quem não passa por este caso de uso.
 * Antes, um `findById` aqui decidia o caminho fora da transação e um
 * concorrente podia tornar a decisão obsoleta.
 *
 * A matriz de transições válidas é aplicada pelo domínio via
 * [Task.transitionTo]; o repositório apenas materializa a mudança.
 * Lança [pucgo.joaopedrogmsilva.brainout.core.domain.error.InvalidStateTransitionException]
 * quando a transição pedida não é permitida (ex.: DONE → TODO),
 * [pucgo.joaopedrogmsilva.brainout.core.domain.error.ProjectTaskLimitReachedException]
 * quando a reabertura estouraria o teto de tarefas ativas e
 * [pucgo.joaopedrogmsilva.brainout.core.domain.error.TaskNotFoundException]
 * quando a tarefa não existe.
 *
 * Regra de agendamento do lembrete: uma única, compartilhada com os
 * demais casos de uso em [reconcileTaskReminder] — tarefa concluída
 * cancela o lembrete; tarefa ativa com prazo futuro (re)agenda; prazo
 * no passado ou ausente cancela o agendamento remanescente.
 */
class ChangeTaskStatusUseCase
    @Inject
    constructor(
        private val repository: TaskRepository,
        private val deadlineScheduler: DeadlineNotificationScheduler,
    ) {
        /**
         * @param taskId Identificador da tarefa.
         * @param target Estado desejado.
         * @return A [Task] atualizada.
         */
        suspend operator fun invoke(
            taskId: String,
            target: TaskStatus,
        ): Task {
            val updated = repository.changeStatus(taskId, target)
            deadlineScheduler.reconcileTaskReminder(updated.id, updated.status, updated.dueDate)
            return updated
        }
    }
