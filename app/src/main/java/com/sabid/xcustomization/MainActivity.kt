package com.sabid.xcustomization

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.sabid.xcustomization.ui.ActionShortcutsRoute
import com.sabid.xcustomization.ui.ActionShortcutsScreen
import com.sabid.xcustomization.ui.CustomGestureStudioRoute
import com.sabid.xcustomization.ui.CustomGestureStudioScreen
import com.sabid.xcustomization.ui.DashboardRoute
import com.sabid.xcustomization.ui.DashboardScreen
import com.sabid.xcustomization.ui.FeatureHubRoute
import com.sabid.xcustomization.ui.FeatureHubScreen
import com.sabid.xcustomization.ui.GatingAutomationRoute
import com.sabid.xcustomization.ui.GatingAutomationScreen
import com.sabid.xcustomization.ui.MainViewModel
import com.sabid.xcustomization.ui.VibrateTimerRoute
import com.sabid.xcustomization.ui.VibrateTimerScreen
import com.sabid.xcustomization.ui.theme.XCutomizationTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            XCutomizationTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val backStack = rememberNavBackStack(FeatureHubRoute)

                    NavDisplay(
                        backStack = backStack,
                        onBack = { backStack.removeLastOrNull() },
                        entryProvider = entryProvider {
                            entry<FeatureHubRoute> {
                                FeatureHubScreen(
                                    viewModel = viewModel,
                                    onOpenDashboard = dropUnlessResumed {
                                        backStack.add(DashboardRoute)
                                    },
                                    onOpenCustomGestures = dropUnlessResumed {
                                        backStack.add(CustomGestureStudioRoute)
                                    },
                                    onOpenVibrateTimer = dropUnlessResumed {
                                        backStack.add(VibrateTimerRoute)
                                    },
                                    onOpenActionShortcuts = dropUnlessResumed {
                                        backStack.add(ActionShortcutsRoute)
                                    },
                                    onOpenGatingAutomation = dropUnlessResumed {
                                        backStack.add(GatingAutomationRoute)
                                    }
                                )
                            }

                            entry<DashboardRoute> {
                                DashboardScreen(
                                    viewModel = viewModel,
                                    onOpenCustomGestures = dropUnlessResumed {
                                        backStack.add(CustomGestureStudioRoute)
                                    },
                                    onOpenActionShortcuts = dropUnlessResumed {
                                        backStack.add(ActionShortcutsRoute)
                                    },
                                    onNavigateBack = { backStack.removeLastOrNull() }
                                )
                            }

                            entry<VibrateTimerRoute> {
                                VibrateTimerScreen(
                                    viewModel = viewModel,
                                    onNavigateBack = { backStack.removeLastOrNull() }
                                )
                            }

                            entry<CustomGestureStudioRoute> {
                                CustomGestureStudioScreen(
                                    viewModel = viewModel,
                                    onNavigateBack = { backStack.removeLastOrNull() }
                                )
                            }

                            entry<ActionShortcutsRoute> {
                                ActionShortcutsScreen(
                                    viewModel = viewModel,
                                    onNavigateBack = { backStack.removeLastOrNull() }
                                )
                            }

                            entry<GatingAutomationRoute> {
                                GatingAutomationScreen(
                                    viewModel = viewModel,
                                    onNavigateBack = { backStack.removeLastOrNull() }
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}
