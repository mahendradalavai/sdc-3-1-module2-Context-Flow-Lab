package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.AppDatabase
import com.example.data.repository.ContextFlowRepository
import com.example.data.repository.ContextFlowViewModel
import com.example.ui.components.ContextInspectorSheet
import com.example.ui.screens.ChatLabScreen
import com.example.ui.screens.FlowAnalyticsScreen
import com.example.ui.screens.ScenarioLibraryScreen
import com.example.ui.theme.ContextFlowLabTheme

class MainActivity : ComponentActivity() {

    private val db by lazy { AppDatabase.getDatabase(applicationContext) }
    private val repository by lazy { ContextFlowRepository(db.contextFlowDao()) }
    private val viewModel: ContextFlowViewModel by viewModels {
        ContextFlowViewModel.Factory(repository)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            ContextFlowLabTheme {
                val navController = rememberNavController()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route ?: "chat_studio"

                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

                Scaffold(
                    bottomBar = {
                        NavigationBar(
                            modifier = Modifier.testTag("bottom_navigation_bar")
                        ) {
                            NavigationBarItem(
                                selected = currentRoute == "chat_studio",
                                onClick = {
                                    navController.navigate("chat_studio") {
                                        popUpTo("chat_studio") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Default.ChatBubbleOutline,
                                        contentDescription = "Chat Studio"
                                    )
                                },
                                label = { Text("Chat Studio") },
                                modifier = Modifier.testTag("nav_item_chat_studio")
                            )

                            NavigationBarItem(
                                selected = currentRoute == "flow_analytics",
                                onClick = {
                                    navController.navigate("flow_analytics") {
                                        popUpTo("chat_studio") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Default.Analytics,
                                        contentDescription = "Analytics"
                                    )
                                },
                                label = { Text("Analytics") },
                                modifier = Modifier.testTag("nav_item_analytics")
                            )

                            NavigationBarItem(
                                selected = currentRoute == "scenario_library",
                                onClick = {
                                    navController.navigate("scenario_library") {
                                        popUpTo("chat_studio") { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Default.Science,
                                        contentDescription = "Benchmarks"
                                    )
                                },
                                label = { Text("Benchmarks") },
                                modifier = Modifier.testTag("nav_item_benchmarks")
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = "chat_studio",
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        composable("chat_studio") {
                            ChatLabScreen(
                                uiState = uiState,
                                onStrategySelected = { viewModel.setStrategy(it) },
                                onWindowSizeChanged = { viewModel.setWindowSize(it) },
                                onSendMessage = { viewModel.sendMessage(it) },
                                onInspectTurn = { viewModel.openInspectorForTurn(it) },
                                onOpenInspector = {
                                    if (uiState.activeProcessedContext != null || uiState.turns.isNotEmpty()) {
                                        viewModel.openInspectorForTurn(
                                            uiState.turns.lastOrNull { it.sender == "USER" }
                                                ?: uiState.turns.first()
                                        )
                                    }
                                },
                                onClearHistory = { viewModel.clearHistory() },
                                onExecuteScenarioNextStep = { viewModel.executeNextScenarioStep() }
                            )
                        }

                        composable("flow_analytics") {
                            FlowAnalyticsScreen(
                                uiState = uiState,
                                onUpdateSystemInstruction = { viewModel.setSystemInstruction(it) }
                            )
                        }

                        composable("scenario_library") {
                            ScenarioLibraryScreen(
                                onLoadScenario = { scenario ->
                                    viewModel.loadScenario(scenario)
                                    navController.navigate("chat_studio")
                                }
                            )
                        }
                    }

                    if (uiState.isInspectorOpen) {
                        ContextInspectorSheet(
                            processedContext = uiState.activeProcessedContext,
                            inspectedTurn = uiState.inspectedTurn,
                            sheetState = sheetState,
                            onDismiss = { viewModel.closeInspector() }
                        )
                    }
                }
            }
        }
    }
}
