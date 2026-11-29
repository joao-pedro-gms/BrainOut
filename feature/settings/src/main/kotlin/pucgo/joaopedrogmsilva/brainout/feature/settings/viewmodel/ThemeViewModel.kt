// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.feature.settings.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pucgo.joaopedrogmsilva.brainout.core.domain.model.ThemeMode
import pucgo.joaopedrogmsilva.brainout.core.domain.repository.ThemePreferencesRepository
import javax.inject.Inject

/**
 * ViewModel da escolha de tema (NB-27): observa o modo persistido e
 * grava a escolha do usuário.
 *
 * O `MainActivity` continua sendo o ponto único de resolução do tema —
 * este ViewModel só escreve a preferência; a Activity reage ao mesmo
 * `Flow` do [ThemePreferencesRepository] e recompõe a árvore.
 */
@HiltViewModel
class ThemeViewModel
    @Inject
    constructor(
        private val themePreferences: ThemePreferencesRepository,
    ) : ViewModel() {
        /** Modo atual; `SYSTEM` até a primeira leitura do `DataStore`. */
        val themeMode: StateFlow<ThemeMode> =
            themePreferences
                .observe()
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(5_000),
                    initialValue = ThemeMode.SYSTEM,
                )

        /** Persiste a escolha manual (Sistema/Claro/Escuro). */
        fun setThemeMode(mode: ThemeMode) {
            viewModelScope.launch {
                themePreferences.set(mode)
            }
        }
    }
