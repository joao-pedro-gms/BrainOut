// João Pedro G M Silva - PUC Goiás ADS - 20251012000740
package pucgo.joaopedrogmsilva.brainout.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import pucgo.joaopedrogmsilva.brainout.core.ui.R
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoNavigationBar
import pucgo.joaopedrogmsilva.brainout.core.ui.components.NeoNavigationItem
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.LocalNeoWindowInfo
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoLayout
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoMotion
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoSizes
import pucgo.joaopedrogmsilva.brainout.core.ui.theme.NeoWindowProvider
import pucgo.joaopedrogmsilva.brainout.feature.tasks.navigation.TasksRoutes

/**
 * Uma aba principal: rota, rótulo e ícone no mesmo descriptor.
 *
 * A lista única evita que `mainTabs` (usado na seleção e na limpeza
 * de pilhas) e os itens visuais da barra/rail divirjam.
 */
private data class MainTab(
    val route: String,
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int,
)

private val mainTabDescriptors: List<MainTab> =
    listOf(
        MainTab(BrainOutRoutes.ProjectsGraph, R.string.neo_tab_projects, R.drawable.neo_ic_folder),
        MainTab(BrainOutRoutes.TasksGraph, R.string.neo_tab_tasks, R.drawable.neo_ic_assignment),
        MainTab(BrainOutRoutes.DashboardGraph, R.string.neo_tab_dashboard, R.drawable.neo_ic_bar_chart),
        MainTab(BrainOutRoutes.SettingsGraph, R.string.neo_tab_settings, R.drawable.neo_ic_settings),
    )

internal val mainTabs: List<String> = mainTabDescriptors.map { it.route }

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun BrainOutShell(
    navController: NavHostController,
    content: @Composable (Modifier) -> Unit,
) {
    val entry by navController.currentBackStackEntryAsState()
    val selected =
        entry
            ?.destination
            ?.hierarchy
            ?.firstOrNull { it.route in mainTabs }
            ?.route
    val keyboardVisible = WindowInsets.isImeVisible
    NeoWindowProvider {
        val windowInfo = LocalNeoWindowInfo.current
        val useRail = windowInfo.widthDp >= NeoLayout.mediumMinWidth
        val showNavigation = selected != null && !keyboardVisible
        val items = mainNavigationItems()
        Scaffold(
            contentWindowInsets = WindowInsets(0),
            bottomBar = {
                if (showNavigation && !useRail) {
                    // Tag própria da barra inferior (o `NeoNavigationBar`
                    // mantém "main_navigation" por compatibilidade).
                    Box(Modifier.testTag("main_navigation_bar")) {
                        NeoNavigationBar(
                            items = items,
                            selectedId = selected,
                            onSelect = { navController.selectMainTab(it) },
                        )
                    }
                }
            },
        ) { padding ->
            Row(Modifier.fillMaxSize().padding(padding)) {
                if (showNavigation && useRail) {
                    MainNavigationRail(
                        items = items,
                        selectedId = selected,
                        onSelect = { navController.selectMainTab(it) },
                    )
                }
                content(Modifier.weight(1f).fillMaxHeight().consumeWindowInsets(padding))
            }
        }
    }
}

@Composable
private fun mainNavigationItems(): List<NeoNavigationItem> =
    mainTabDescriptors.map { tab ->
        NeoNavigationItem(
            tab.route,
            stringResource(tab.labelRes),
            tab.iconRes,
        )
    }

@Composable
private fun MainNavigationRail(
    items: List<NeoNavigationItem>,
    selectedId: String?,
    onSelect: (String) -> Unit,
) {
    // Tag própria do rail; o `NavigationRail` mantém "main_navigation"
    // (os testes do shell consultam esse valor).
    Box(Modifier.testTag("main_navigation_rail")) {
        NavigationRail(modifier = Modifier.testTag("main_navigation")) {
            items.forEach { item ->
                val selected = item.id == selectedId
                // A receita de cores e a animação de seleção espelham a
                // `NeoNavigationBar` (:core:ui): indicador em primaryContainer
                // e o ícone que cresce ao ser selecionado.
                val scale by animateFloatAsState(
                    targetValue = if (selected) RAIL_SELECTED_SCALE else 1f,
                    animationSpec = tween(NeoMotion.selection),
                    label = "railSelection",
                )
                NavigationRailItem(
                    selected = selected,
                    colors =
                        NavigationRailItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    onClick = { if (!selected) onSelect(item.id) },
                    icon = {
                        Icon(
                            painter = painterResource(item.icon),
                            contentDescription = null,
                            modifier =
                                Modifier.size(NeoSizes.icon).graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                },
                        )
                    },
                    label = { Text(item.label) },
                    modifier = Modifier.testTag("main_tab_${item.id}"),
                )
            }
        }
    }
}

/** Mesma escala da seleção na `NeoNavigationBar` (:core:ui). */
private const val RAIL_SELECTED_SCALE = 1.12f

internal fun NavHostController.selectMainTab(route: String) {
    require(route in mainTabs)
    if (currentDestination?.hierarchy?.any { it.route == route } == true) return
    navigate(route) {
        popUpTo(BrainOutRoutes.Home) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Remove inclusive os estados estacionados de abas de uma sessão anterior. */
internal fun NavHostController.clearMainBackStacks() {
    mainTabs.forEach { clearBackStack(it) }
}

/** Topologia compartilhada pelos destinos reais e testes do shell. */
internal fun androidx.navigation.NavGraphBuilder.mainDestinations(
    projects: androidx.navigation.NavGraphBuilder.() -> Unit,
    tasks: androidx.navigation.NavGraphBuilder.() -> Unit,
    dashboard: androidx.navigation.NavGraphBuilder.() -> Unit,
    settings: androidx.navigation.NavGraphBuilder.() -> Unit,
) {
    navigation(startDestination = BrainOutRoutes.ProjectsGraph, route = BrainOutRoutes.MainGraph) {
        navigation(startDestination = BrainOutRoutes.Home, route = BrainOutRoutes.ProjectsGraph, builder = projects)
        navigation(startDestination = TasksRoutes.TASKS, route = BrainOutRoutes.TasksGraph, builder = tasks)
        navigation(startDestination = TasksRoutes.DASHBOARD, route = BrainOutRoutes.DashboardGraph, builder = dashboard)
        navigation(startDestination = BrainOutRoutes.Settings, route = BrainOutRoutes.SettingsGraph, builder = settings)
    }
}
