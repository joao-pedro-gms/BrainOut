// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.core.data.backup

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import pucgo.joaopedrogmsilva.brainout.core.domain.error.BackupRestoreException

/**
 * Validação de registros do backup: um campo corrompido (prioridade ou
 * status desconhecidos) precisa chegar à UI como falha de restauração,
 * não como "erro inesperado".
 */
class BackupAccountTransferTest {
    @Test
    fun `status desconhecido vira BackupRestoreException`() {
        val ex = runCatching { payload(taskStatus = "PAUSED").validateAccounts() }.exceptionOrNull()

        assertThat(ex).isInstanceOf(BackupRestoreException::class.java)
        assertThat(ex?.message).contains("PAUSED")
    }

    @Test
    fun `prioridade fora da faixa vira BackupRestoreException`() {
        val ex = runCatching { payload(priorityCode = 9).validateAccounts() }.exceptionOrNull()

        assertThat(ex).isInstanceOf(BackupRestoreException::class.java)
        assertThat(ex?.message).contains("9")
    }

    private fun payload(
        taskStatus: String = "TODO",
        priorityCode: Int = 1,
    ): BackupPayload {
        val user =
            BackupUser(
                id = "u1",
                username = "pessoa",
                createdAtEpochMillis = 0L,
            )
        val project =
            BackupProject(
                id = "p1",
                ownerId = "u1",
                name = "Projeto",
                description = null,
                createdAtEpochMillis = 0L,
                isCompleted = false,
            )
        val task =
            BackupTask(
                id = "t1",
                projectId = "p1",
                title = "Tarefa",
                priorityCode = priorityCode,
                status = taskStatus,
                assigneeId = null,
                dueDateEpochMillis = null,
                createdAtEpochMillis = 0L,
                completedAtEpochMillis = null,
            )
        return BackupPayload(
            users = listOf(user),
            projects = listOf(project),
            tasks = listOf(task),
            tags = emptyList(),
            projectTags = emptyList(),
            preferences = BackupPreferences(themeMode = "system", sortOrderByUser = emptyMap()),
        )
    }
}
