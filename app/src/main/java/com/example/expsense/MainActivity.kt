package com.example.expsense

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.expsense.data.AppDatabase
import com.example.expsense.data.ExpenseRepository
import com.example.expsense.ui.ExpenseViewModel
import com.example.expsense.ui.ExpenseViewModelFactory
import com.example.expsense.ui.screens.AddExpenseScreen
import com.example.expsense.ui.screens.HomeScreen
import com.example.expsense.ui.screens.StatsScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = AppDatabase.getDatabase(this)
        val repository = ExpenseRepository(database.expenseDao(), this)

        setContent {
            MaterialTheme {
                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route

                Scaffold(
                    bottomBar = {
                        if (currentRoute == "home" || currentRoute == "stats") {
                            NavigationBar {
                                NavigationBarItem(
                                    selected = currentRoute == "home",
                                    onClick = {
                                        navController.navigate("home") {
                                            popUpTo(navController.graph.startDestinationId)
                                            launchSingleTop = true
                                        }
                                    },
                                    icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                                    label = { Text("Home") }
                                )
                                NavigationBarItem(
                                    selected = currentRoute == "stats",
                                    onClick = {
                                        navController.navigate("stats") {
                                            popUpTo(navController.graph.startDestinationId)
                                            launchSingleTop = true
                                        }
                                    },
                                    icon = { Icon(Icons.Default.Menu, contentDescription = "Stats") },
                                    label = { Text("Stats") }
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    val viewModel: ExpenseViewModel = viewModel(
                        factory = ExpenseViewModelFactory(repository)
                    )

                    NavHost(
                        navController = navController,
                        startDestination = "home",
                        modifier = Modifier.padding(innerPadding),
                        enterTransition = { fadeIn(animationSpec = tween(300)) },
                        exitTransition = { fadeOut(animationSpec = tween(300)) },
                        popEnterTransition = { fadeIn(animationSpec = tween(300)) },
                        popExitTransition = { fadeOut(animationSpec = tween(300)) }
                    ) {
                        composable("home") {
                            HomeScreen(
                                viewModel = viewModel,
                                onNavigateToAdd = { navController.navigate("addExpense") },
                                onNavigateToEdit = { expenseId -> navController.navigate("addExpense?expenseId=$expenseId") }
                            )
                        }
                        composable("stats") {
                            StatsScreen(viewModel = viewModel)
                        }
                        composable(
                            route = "addExpense?expenseId={expenseId}",
                            arguments = listOf(navArgument("expenseId") {
                                type = NavType.IntType
                                defaultValue = -1
                            }),
                            enterTransition = { slideInVertically(initialOffsetY = { it }, animationSpec = tween(300)) + fadeIn() },
                            exitTransition = { slideOutVertically(targetOffsetY = { it }, animationSpec = tween(300)) + fadeOut() },
                            popExitTransition = { slideOutVertically(targetOffsetY = { it }, animationSpec = tween(300)) + fadeOut() }
                        ) { backStackEntry ->
                            val expenseId = backStackEntry.arguments?.getInt("expenseId") ?: -1
                            AddExpenseScreen(
                                viewModel = viewModel,
                                expenseId = if (expenseId != -1) expenseId else null,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
