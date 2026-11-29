// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import pucgo.joaopedrogmsilva.brainout.core.domain.notification.DeadlineNotificationScheduler
import javax.inject.Inject

/**
 * Receiver da notificação de lembrete de prazo (marco E3.6).
 *
 * Ações:
 * - [ACTION_COMPLETE_TASK] ("Concluir"): enfileira o
 *   [CompleteTaskWorker] no WorkManager — a mudança de status da
 *   Task acontece **via WorkManager**, conforme o critério do
 *   ROADMAP — e cancela a notificação em exibição. O trabalho é
 *   enfileirado como único por tarefa com `REPLACE`: dois toques
 *   seguidos não duplicam a conclusão.
 * - Qualquer outra ação (não existe ação "Dispensar" no produto):
 *   apenas cancela o lembrete agendado e limpa a notificação da
 *   barrinha. O tap no corpo já é coberto pelo `setAutoCancel(true)`
 *   — ver [DeadlineWorker].
 *
 * O receiver é registrado no `AndroidManifest.xml` com
 * `android:exported="false"` — só o app pode disparar os intents de
 * ação.
 */
@AndroidEntryPoint
class DeadlineReceiver : BroadcastReceiver() {
    @Inject
    lateinit var deadlineScheduler: DeadlineNotificationScheduler

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val taskId = intent.getStringExtra(DeadlineKeys.TASK_ID) ?: return
        val result = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                if (intent.action == ACTION_COMPLETE_TASK) {
                    // A alteração de status ocorre via WorkManager (requisito
                    // do critério E3.6): enfileiramos o worker dedicado e
                    // deixamos o WorkManager decidir quando executá-lo.
                    val request =
                        OneTimeWorkRequestBuilder<CompleteTaskWorker>()
                            .setInputData(workDataOf(DeadlineKeys.TASK_ID to taskId))
                            .addTag(WorkManagerDeadlineScheduler.COMPLETE_TASK_TAG)
                            .build()
                    WorkManager
                        .getInstance(context)
                        .enqueueUniqueWork(
                            completeWorkName(taskId),
                            ExistingWorkPolicy.REPLACE,
                            request,
                        )
                }
                deadlineScheduler.cancel(taskId)
            } finally {
                NotificationDismissal.dismiss(context, taskId)
                scope.cancel()
                result.finish()
            }
        }
    }

    companion object {
        /** Ação do botão "Concluir" da notificação. */
        const val ACTION_COMPLETE_TASK: String = "pucgo.joaopedrogmsilva.brainout.action.COMPLETE_TASK"

        /** Nome do trabalho único de conclusão de uma tarefa. */
        fun completeWorkName(taskId: String): String = "complete-task-$taskId"
    }
}
