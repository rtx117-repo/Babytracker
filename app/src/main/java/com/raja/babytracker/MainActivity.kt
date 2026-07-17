package com.raja.babytracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Vaccines
import androidx.compose.material3.*
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import com.raja.babytracker.ui.screens.*
import com.raja.babytracker.ui.theme.BabyTrackerTheme

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Home", Icons.Filled.Home),
    Tab("history", "History", Icons.Filled.History),
    Tab("growth", "Growth", Icons.Filled.MonitorWeight),
    Tab("vaccines", "Vaccines", Icons.Filled.Vaccines)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BabyTrackerTheme {
                val nav = rememberNavController()
                val vm: BabyViewModel = viewModel()

                Scaffold(
                    bottomBar = {
                        NavigationBar {
                            val backStack by nav.currentBackStackEntryAsState()
                            val current = backStack?.destination?.route
                            tabs.forEach { tab ->
                                NavigationBarItem(
                                    selected = current == tab.route,
                                    onClick = {
                                        nav.navigate(tab.route) {
                                            popUpTo(nav.graph.startDestinationId) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }
                ) { padding ->
                    NavHost(
                        navController = nav,
                        startDestination = "home",
                        modifier = Modifier.padding(padding)
                    ) {
                        composable("home") { HomeScreen(vm) }
                        composable("history") { HistoryScreen(vm) }
                        composable("growth") { GrowthScreen(vm) }
                        composable("vaccines") { VaccineScreen(vm) }
                    }
                }
            }
        }
    }
}
