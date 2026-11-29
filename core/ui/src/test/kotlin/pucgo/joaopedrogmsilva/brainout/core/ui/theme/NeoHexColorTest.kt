// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.core.ui.theme

import androidx.compose.ui.graphics.Color
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Contrato do parser de cor das tags: converte hex válido e nunca lança. */
class NeoHexColorTest {
    private val fallback = Color(0xFF123456)

    @Test
    fun `converte hex com e sem cerquilha`() {
        assertThat(parseNeoHexColor("#A51D2D", fallback)).isEqualTo(Color(0xFFA51D2D))
        assertThat(parseNeoHexColor("A51D2D", fallback)).isEqualTo(Color(0xFFA51D2D))
    }

    @Test
    fun `hex invalido devolve o fallback sem lancar`() {
        assertThat(parseNeoHexColor("", fallback)).isEqualTo(fallback)
        assertThat(parseNeoHexColor("#zzzzzz", fallback)).isEqualTo(fallback)
        assertThat(parseNeoHexColor("#12345", fallback)).isEqualTo(fallback)
        assertThat(parseNeoHexColor("#1234567", fallback)).isEqualTo(fallback)
    }
}
