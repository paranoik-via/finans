package ru.rashody.app.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import ru.rashody.app.R
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import ru.rashody.app.ui.categories.CategoriesScreen
import ru.rashody.app.ui.expenses.ExpensesScreen
import ru.rashody.app.ui.home.HomeScreen
import ru.rashody.app.ui.persons.PersonsScreen
import ru.rashody.app.ui.planned.PlansScreen
import ru.rashody.app.ui.report.ReportScreen
import ru.rashody.app.ui.settings.SettingsScreen
import kotlinx.coroutines.launch

private val DRAWER_WIDTH = 300.dp

private data class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val topLevelDestinations = listOf(
    TopLevelDestination("home", "Главная", Icons.Filled.Home),
    TopLevelDestination("expenses", "Расходы", Icons.Filled.List),
    TopLevelDestination("plans", "Планы", Icons.Filled.Refresh),
    TopLevelDestination("report", "Отчёт", Icons.Filled.DateRange),
    TopLevelDestination("settings", "Настройки", Icons.Filled.Settings)
)

/** Корневая навигация: боковое меню (бургер на каждом разделе) и разделы внутри него. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinansNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val openDrawer: () -> Unit = { scope.launch { drawerState.open() } }
    val closeDrawer: () -> Unit = { scope.launch { drawerState.close() } }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            // Фиксированная ширина: с «резиновой» шириной закрытый лист выглядывает из-за края.
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .width(DRAWER_WIDTH)
                    .fillMaxHeight()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = 24.dp, bottom = 16.dp)
                    )
                    HorizontalDivider()
                    Spacer(Modifier.padding(top = 8.dp))
                    topLevelDestinations.forEach { destination ->
                        val selected = currentDestination?.hierarchy?.any {
                            it.route == destination.route
                        } == true
                        NavigationDrawerItem(
                            label = { Text(destination.label) },
                            icon = {
                                Icon(destination.icon, contentDescription = null)
                            },
                            selected = selected,
                            onClick = {
                                closeDrawer()
                                // Защита от двойного тапа: второй тап по
                                // закрывающемуся меню не запускает навигацию заново.
                                if (currentDestination?.route == destination.route) return@NavigationDrawerItem
                                if (destination.route == "home") {
                                    // «Главная» — корень стека: обычный popBackStack
                                    // без navigate/restoreState — восстановление
                                    // сохранённого стека могло открывать прошлый
                                    // экран вместо главной. saveState сохраняет
                                    // состояния остальных разделов, как раньше.
                                    if (!navController.popBackStack(
                                            "home", inclusive = false, saveState = true
                                        )
                                    ) {
                                        navController.navigate("home") { launchSingleTop = true }
                                    }
                                } else {
                                    navController.navigate(destination.route) {
                                        popUpTo("home") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    ) {
        NavHost(
            navController = navController,
            startDestination = "home"
        ) {
            composable("home") {
                HomeScreen(
                    onMenu = openDrawer,
                    onOpenSettings = {
                        navController.navigate("settings") { launchSingleTop = true }
                    }
                )
            }
            composable("expenses") { ExpensesScreen(onMenu = openDrawer) }
            composable("plans") { PlansScreen(onMenu = openDrawer) }
            composable("categories") {
                CategoriesScreen(onBack = { navController.popBackStack() })
            }
            composable("persons") {
                PersonsScreen(onBack = { navController.popBackStack() })
            }
            composable("report") { ReportScreen(onMenu = openDrawer) }
            composable("settings") {
                SettingsScreen(
                    onMenu = openDrawer,
                    onOpenCategories = { navController.navigate("categories") },
                    onOpenPersons = { navController.navigate("persons") }
                )
            }
        }
    }
}
