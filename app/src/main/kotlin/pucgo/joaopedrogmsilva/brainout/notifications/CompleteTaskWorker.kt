// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.notifications

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import pucgo.joaopedrogmsilva.brainout.core.domain.error.DomainException
import pucgo.joaopedrogmsilva.brainout.core.domain.model.TaskStatus
import pucgo.joaopedrogmsilva.brainout.core.domain.usecase.ChangeTaskStatusUseCase

private const val TAG = "BrainOut:CompleteTaskWorker"

/**
 * Quantas execuções antes de desistir de uma falha transitória.
 *
 * `runAttemptCount` começa em 0: a tentativa terminal é a de índice
 * 2 (terceira execução).
 */
private const val MAX_ATTEMPTS = 3

/**
 * Worker que conclui a tarefa quando o usuário toca em **"Concluir"**
 * na notificação de prazo (marco E3.6).
 *
 * O [DeadlineReceiver] enfileira este worker em vez de executar a
 * escrita diretamente no receiver — o critério do ROADMAP exige que
 * "a ação altera o status da Task via WorkManager". Usar o
 * WorkManager aqui garante ainda que a escrita sobreviva ao ciclo de
 * vida efêmero do receiver (processo pode morrer antes do commit).
 *
 * A alteração passa pelo [ChangeTaskStatusUseCase] (que também
 * cancela o lembrete pendente via [WorkManagerDeadlineScheduler]).
 * Tarefa inexistente termina com sucesso — idempotência contra
 * corridas com a exclusão em outro ponto da UI.
 */
@HiltWorker
class CompleteTaskWorker
    @AssistedInject
    constructor(
        @Assisted appContext: Context,
        @Assisted params: WorkerParameters,
        private val changeTaskStatus: ChangeTaskStatusUseCase,
    ) : CoroutineWorker(appContext, params) {
        override suspend fun doWork(): Result {
            val taskId = inputData.getString(DeadlineKeys.TASK_ID)
            if (taskId == null) {
                Log.e(TAG, "doWork falhou: id da tarefa ausente nos dados de entrada")
                return Result.failure()
            }
            Log.d(TAG, "Concluindo tarefa $taskId via notificação")
            return try {
                changeTaskStatus(taskId, TaskStatus.DONE)
                Log.d(TAG, "Tarefa $taskId marcada como DONE com sucesso")
                Result.success()
            } catch (e: DomainException) {
                // Tarefa inexistente (excluída em outro ponto) ou outra
                // violação de regra permanente — idempotente: encerra
                // com sucesso para que o WorkManager não reprocesse
                Log.w(
                    TAG,
                    "Domínio rejeitou alteração de status da tarefa $taskId: ${e.message}. Finalizando idempotente.",
                )
                Result.success()
            } catch (e: CancellationException) {
                // O WorkManager trata o cancelamento separadamente.
                throw e
            } catch (e: Exception) {
                // Room lança SQLException (não IOException) em falha de
                // banco; qualquer outra exceção fora do domínio também é
                // tratada como transitória. Sem o teto de tentativas, um
                // erro permanente reprocessaria para sempre.
                if (runAttemptCount >= MAX_ATTEMPTS - 1) {
                    Log.e(TAG, "Falha ao concluir tarefa $taskId após $MAX_ATTEMPTS tentativas; desistindo", e)
                    Result.failure()
                } else {
                    Log.e(TAG, "Falha transitória ao concluir tarefa $taskId: ${e.message}. Solicitando retry.")
                    Result.retry()
                }
            }
        }
    }
