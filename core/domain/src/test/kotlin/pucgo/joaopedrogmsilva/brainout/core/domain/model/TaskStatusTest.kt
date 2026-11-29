// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.core.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import pucgo.joaopedrogmsilva.brainout.core.domain.error.InvalidModelException

/** Conversão do nome persistido em `tasks.status` (RN03/E1.4). */
class TaskStatusTest {
    @Test
    fun `fromStorage converte os tres estados persistidos`() {
        TaskStatus.entries.forEach { status ->
            assertThat(TaskStatus.fromStorage(status.name)).isEqualTo(status)
        }
    }

    @Test
    fun `fromStorage rejeita valor desconhecido com erro tipado`() {
        val ex = runCatching { TaskStatus.fromStorage("PAUSED") }.exceptionOrNull()

        assertThat(ex).isInstanceOf(InvalidModelException::class.java)
        assertThat(ex?.message).contains("PAUSED")
    }
}
