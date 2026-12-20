package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Healing
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.MainViewModel
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.BowelTrackerScreen
import com.example.ui.screens.DailyContextSheet
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EveningCheckInSheet
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SettingsSheet
import com.example.ui.screens.UlcerTrackerScreen
import com.example.ui.theme.GutUlcerTrackerTheme
import kotlinx.coroutines.flow.collectLatest

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_BOWEL = "bowel"
const val ROUTE_ULCERS = "ulcers"
const val ROUTE_ANALYTICS = "analytics"
const val ROUTE_HISTORY = "history"

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TopDestinations = listOf(
    NavDestination(ROUTE_DASHBOARD, R.string.nav_dashboard, Icons.Filled.Home, Icons.Outlined.Home),
    NavDestination(ROUTE_BOWEL, R.string.nav_bowel, Icons.Filled.WaterDrop, Icons.Outlined.WaterDrop),
    NavDestination(ROUTE_ULCERS, R.string.nav_ulcers, Icons.Filled.Healing, Icons.Outlined.Healing),
    NavDestination(ROUTE_ANALYTICS, R.string.nav_analytics, Icons.Filled.Analytics, Icons.Outlined.Analytics),
    NavDestination(ROUTE_HISTORY, R.string.nav_history, Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth)
)

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            GutUlcerTrackerTheme(themeMode = prefs.themeMode) {
                GutUlcerRootApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun GutUlcerRootApp(viewModel: MainViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val allData by viewModel.allData.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val selectedDateIso by viewModel.selectedDateIso.collectAsStateWithLifecycle()
    val dashboardReport by viewModel.dashboardReport.collectAsStateWithLifecycle()
    val analyticsReport by viewModel.analyticsReport.collectAsStateWithLifecycle()
    val rangeSelection by viewModel.rangeSelection.collectAsStateWithLifecycle()
    val hypothesisQuery by viewModel.hypothesisQuery.collectAsStateWithLifecycle()
    val hypothesisResult by viewModel.hypothesisResult.collectAsStateWithLifecycle()

    var showEveningCheckIn by remember { mutableStateOf(false) }
    var showContextSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var openAddUlcerOnNavigate by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessage.collectLatest { msg ->
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.shareIntentEvent.collectLatest { intent ->
            val chooser = Intent.createChooser(intent, "Share health data")
            context.startActivity(chooser)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_DASHBOARD

    fun navigateTop(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        TopDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTop(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        TopDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTop(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_DASHBOARD
                    ) {
                        composable(ROUTE_DASHBOARD) {
                            DashboardScreen(
                                allData = allData,
                                report7d = dashboardReport,
                                onLogBowelClick = { navigateTop(ROUTE_BOWEL) },
                                onLogUlcerClick = { navigateTop(ROUTE_ULCERS) },
                                onAddNewUlcerClick = {
                                    openAddUlcerOnNavigate = true
                                    navigateTop(ROUTE_ULCERS)
                                },
                                onEveningCheckInClick = { showEveningCheckIn = true },
                                onOpenContextClick = { showContextSheet = true },
                                onOpenAnalyticsClick = { navigateTop(ROUTE_ANALYTICS) },
                                onOpenSettingsClick = { showSettingsSheet = true }
                            )
                        }
                        composable(ROUTE_BOWEL) {
                            BowelTrackerScreen(
                                selectedDateIso = selectedDateIso,
                                allData = allData,
                                onDateSelected = viewModel::setSelectedDate,
                                onQuickLog = viewModel::quickLogBowel,
                                onUpdateEntry = viewModel::updateBowelEntry,
                                onDeleteEntry = viewModel::deleteBowelEntry
                            )
                        }
                        composable(ROUTE_ULCERS) {
                            UlcerTrackerScreen(
                                selectedDateIso = selectedDateIso,
                                allData = allData,
                                onDateSelected = viewModel::setSelectedDate,
                                onSaveDailyLog = viewModel::saveDailyUlcerLog,
                                onAddNewUlcer = viewModel::addNewUlcer,
                                onFollowUp = viewModel::logUlcerFollowUp,
                                onReopenUlcer = viewModel::reopenUlcer,
                                onDeleteUlcer = viewModel::deleteUlcer,
                                onAddPhoto = viewModel::addPhotoToUlcer,
                                onDeletePhoto = viewModel::deletePhoto,
                                openAddDialogImmediately = openAddUlcerOnNavigate,
                                onConsumedOpenAddDialog = { openAddUlcerOnNavigate = false }
                            )
                        }
                        composable(ROUTE_ANALYTICS) {
                            AnalyticsScreen(
                                report = analyticsReport,
                                rangeSelection = rangeSelection,
                                hypothesisQuery = hypothesisQuery,
                                hypothesisResult = hypothesisResult,
                                poorThreshold = prefs.poorBowelThreshold,
                                episodeMinDays = prefs.episodeMinDays,
                                episodeWindowDays = prefs.episodeWindowDays,
                                onSelectRange = viewModel::selectRangePreset,
                                onSetCustomRange = viewModel::setCustomRange,
                                onUpdateHypothesis = viewModel::updateHypothesis,
                                onUpdateCriteria = viewModel::updateAnalysisCriteria,
                                onExportCsv = viewModel::exportCsv,
                                onExportPdf = viewModel::exportPdf
                            )
                        }
                        composable(ROUTE_HISTORY) {
                            HistoryScreen(
                                selectedDateIso = selectedDateIso,
                                allData = allData,
                                poorThreshold = prefs.poorBowelThreshold,
                                onSelectDate = viewModel::setSelectedDate,
                                onOpenBowelForDate = { d ->
                                    viewModel.setSelectedDate(d)
                                    navigateTop(ROUTE_BOWEL)
                                },
                                onOpenUlcerForDate = { d ->
                                    viewModel.setSelectedDate(d)
                                    navigateTop(ROUTE_ULCERS)
                                },
                                onOpenContextForDate = { d ->
                                    viewModel.setSelectedDate(d)
                                    showContextSheet = true
                                },
                                onDeleteBowelEntry = viewModel::deleteBowelEntry,
                                onDeleteUlcerLog = viewModel::deleteDailyUlcerLog
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEveningCheckIn) {
        val ctx = allData.contexts.firstOrNull { it.dateIso == selectedDateIso }
        EveningCheckInSheet(
            dateIso = selectedDateIso,
            existingContext = ctx,
            onDismiss = { showEveningCheckIn = false },
            onSave = { b, u, e, n -> viewModel.saveEveningCheckIn(selectedDateIso, b, u, e, n) }
        )
    }

    if (showContextSheet) {
        val ctx = allData.contexts.firstOrNull { it.dateIso == selectedDateIso }
        DailyContextSheet(
            dateIso = selectedDateIso,
            existing = ctx,
            medications = allData.medications,
            onDismiss = { showContextSheet = false },
            onSaveContext = viewModel::saveDailyContext,
            onSaveMedication = viewModel::saveMedication,
            onDeleteMedication = viewModel::deleteMedication
        )
    }

    if (showSettingsSheet) {
        SettingsSheet(
            preferences = prefs,
            onDismiss = { showSettingsSheet = false },
            onSetThemeMode = viewModel::setThemeMode,
            onUpdateCriteria = viewModel::updateAnalysisCriteria,
            onToggleReminder = viewModel::toggleReminder,
            onExportCsv = viewModel::exportCsv,
            onExportPdf = viewModel::exportPdf,
            onCreateBackup = viewModel::writeBackup,
            onRestoreBackup = viewModel::restoreBackup,
            onClearAllData = viewModel::clearAllData
        )
    }
}
