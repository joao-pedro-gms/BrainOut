// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.core.domain.model

import pucgo.joaopedrogmsilva.brainout.core.domain.error.InvalidModelException

/**
 * Estado de uma [Task] dentro do fluxo de trabalho.
 *
 * Transições válidas:
 * - [TODO] -> [DOING]
 * - [DOING] -> [DONE]
 * - [DOING] -> [TODO]  (reabertura parcial)
 * - [DONE] -> [DOING]  (reabertura total)
 *
 * Transições proibidas (regra do domínio E1.4):
 * - [DONE] -> [TODO]   (não é permitido regredir direto)
 * - Qualquer transição para o mesmo estado é no-op (ver [Task.transitionTo]).
 */
enum class TaskStatus {
    TODO,
    DOING,
    DONE,
    ;

    /**
     * Indica se a transição deste estado para [target] é permitida.
     *
     * Implementa a matriz:
     * - TODO  -> DOING ✓ | DONE ✗
     * - DOING -> TODO  ✓ | DONE ✓
     * - DONE  -> DOING ✓ | TODO ✗
     */
    fun canTransitionTo(target: TaskStatus): Boolean =
        when (this) {
            TODO -> target == DOING
            DOING -> target == TODO || target == DONE
            DONE -> target == DOING
        }

    companion object {
        /**
         * Converte o nome persistido em `tasks.status`.
         *
         * Um valor desconhecido (banco ou backup corrompido) falha com
         * [InvalidModelException] em vez de `IllegalArgumentException`
         * cru de `valueOf`, para a camada de cima classificar o erro.
         */
        fun fromStorage(value: String): TaskStatus =
            entries.firstOrNull { it.name == value }
                ?: throw InvalidModelException("Status de tarefa inválido: $value")
    }
}
