// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.core.ui.theme

import androidx.compose.ui.graphics.Color

private const val HEX_COLOR_BASE: Int = 16
private const val HEX_COLOR_LENGTH: Int = 6
private const val HEX_COLOR_RED_SHIFT: Int = 16
private const val HEX_COLOR_GREEN_SHIFT: Int = 8
private const val HEX_COLOR_CHANNEL_MASK: Long = 0xFFL

/**
 * Converte um hex `#RRGGBB` para [Color] **sem lançar**: um valor fora
 * do formato devolve [fallback]. Diferente de
 * `Color(android.graphics.Color.parseColor(...))`, que lança em hex
 * inválido — a UI não pode quebrar por uma cor persistida corrompida.
 *
 * A estratégia era duplicada (parser manual no card de projeto, com
 * fallback cinza fora da paleta; `parseColor` com `runCatching` nas
 * amostras de cor). Esta é a única; o [fallback] fica com o chamador,
 * que o escolhe entre os papéis da identidade.
 */
fun parseNeoHexColor(
    hex: String,
    fallback: Color,
): Color {
    val cleaned = hex.removePrefix("#")
    // Só o formato do domínio (`#RRGGBB`); um tamanho diferente não é
    // "quase certo", é cor inválida.
    if (cleaned.length != HEX_COLOR_LENGTH) return fallback
    val value = cleaned.toLongOrNull(HEX_COLOR_BASE) ?: return fallback
    val r = ((value shr HEX_COLOR_RED_SHIFT) and HEX_COLOR_CHANNEL_MASK).toInt()
    val g = ((value shr HEX_COLOR_GREEN_SHIFT) and HEX_COLOR_CHANNEL_MASK).toInt()
    val b = (value and HEX_COLOR_CHANNEL_MASK).toInt()
    return Color(red = r, green = g, blue = b)
}
