// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.core.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import pucgo.joaopedrogmsilva.brainout.core.domain.error.InvalidModelException

class TaskPriorityTest {
    @Test
    fun `fromCode converte codigos validos e rejeita fora do intervalo`() {
        TaskPriority.entries.forEach { priority ->
            assertThat(TaskPriority.fromCode(priority.priorityCode)).isEqualTo(priority)
        }
        listOf(Int.MIN_VALUE, TaskPriority.VALID_RANGE.first - 1, TaskPriority.VALID_RANGE.last + 1, Int.MAX_VALUE)
            .forEach { code ->
                val ex = runCatching { TaskPriority.fromCode(code) }.exceptionOrNull()
                // Erro tipado de modelo (e não IllegalArgumentException
                // cru): permite à restauração de backup classificar um
                // registro corrompido como erro de arquivo.
                assertThat(ex).isInstanceOf(InvalidModelException::class.java)
                assertThat(ex).isInstanceOf(IllegalArgumentException::class.java)
            }
    }
}
