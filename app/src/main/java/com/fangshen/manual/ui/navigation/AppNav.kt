package com.fangshen.manual.ui.navigation

import android.app.Application
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.fangshen.manual.model.VisualMode
import com.fangshen.manual.ui.theme.LocalVisualMode
import ui.feice.mochi.anim.mochiReduceMotion
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.fangshen.manual.ui.theme.LocalDarkMode
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.fangshen.manual.ui.LocalApplication
import com.fangshen.manual.ui.drug.DrugDetailScreen
import com.fangshen.manual.ui.drug.DrugDetailViewModel
import com.fangshen.manual.ui.drug.DrugEditScreen
import com.fangshen.manual.ui.drug.DrugEditViewModel
import com.fangshen.manual.ui.drug.DrugListScreen
import com.fangshen.manual.ui.drug.DrugListViewModel
import com.fangshen.manual.ui.entry.DoseRecordScreen
import com.fangshen.manual.ui.entry.DoseRecordViewModel
import com.fangshen.manual.ui.entry.EntryDetailScreen
import com.fangshen.manual.ui.entry.EntryDetailViewModel
import com.fangshen.manual.ui.entry.EntryEditScreen
import com.fangshen.manual.ui.entry.EntryEditViewModel
import com.fangshen.manual.ui.home.HomeScreen
import com.fangshen.manual.ui.home.HomeViewModel
import com.fangshen.manual.ui.prescription.PrescriptionEditScreen
import com.fangshen.manual.ui.prescription.PrescriptionEditViewModel
import com.fangshen.manual.ui.prescription.PrescriptionListScreen
import com.fangshen.manual.ui.prescription.PrescriptionListViewModel
import com.fangshen.manual.ui.report.ReportEditScreen
import com.fangshen.manual.ui.report.ReportEditViewModel
import com.fangshen.manual.ui.report.ReportListScreen
import com.fangshen.manual.ui.report.ReportListViewModel
import com.fangshen.manual.ui.report.ReportReaderScreen
import com.fangshen.manual.ui.report.ReportReaderViewModel
import com.fangshen.manual.ui.settings.AboutScreen
import com.fangshen.manual.ui.settings.DataManagementScreen
import com.fangshen.manual.ui.settings.DataManagementViewModel
import com.fangshen.manual.ui.settings.DisclaimerScreen
import com.fangshen.manual.ui.alert.AlertScreen
import com.fangshen.manual.ui.alert.AlertViewModel
import com.fangshen.manual.ui.profile.ProfileViewModel
import com.fangshen.manual.ui.settings.ProfileScreen
import com.fangshen.manual.ui.settings.ScheduleListScreen
import com.fangshen.manual.ui.entry.ScheduleListViewModel
import com.fangshen.manual.ui.handbook.HandbookScreen
import com.fangshen.manual.ui.settings.SettingsScreen
import com.fangshen.manual.ui.docs.DocReaderScreen
import com.fangshen.manual.ui.docs.DocsScreen
import com.fangshen.manual.ui.stats.StatsScreen

@Composable
fun AppNav(application: Application) {
    val navController = rememberNavController()
    val reduce = mochiReduceMotion()
    val expressive = LocalVisualMode.current == VisualMode.EXPRESSIVE
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    val duration = if (expressive) 280 else 210
    val travel = if (expressive) 3 else 7
    val refresh = com.fangshen.manual.ui.LocalRefreshRate.current
    val destination = navController.currentBackStackEntryAsState().value
    androidx.compose.runtime.LaunchedEffect(destination) {
        if (destination != null) refresh.interact()
    }
    val dark = LocalDarkMode.current
    val classic = com.fangshen.manual.ui.theme.LocalClassic.current
    val classicHome = classic && destination?.destination?.route == Routes.HOME
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
        val bars = WindowCompat.getInsetsController(window, view)
        bars.isAppearanceLightStatusBars = !dark && !classicHome
        bars.isAppearanceLightNavigationBars = !dark
        if (android.os.Build.VERSION.SDK_INT < 29) {
            window.navigationBarColor = if (dark || android.os.Build.VERSION.SDK_INT < 26) {
                android.graphics.Color.BLACK
            } else android.graphics.Color.WHITE
        }
    }
    CompositionLocalProvider(LocalApplication provides application) {
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            enterTransition = {
                if (reduce) EnterTransition.None else
                    slideInHorizontally(tween(duration)) { direction * it / travel } + fadeIn(tween(160))
            },
            exitTransition = {
                when {
                    reduce -> ExitTransition.None
                    expressive -> scaleOut(tween(duration), targetScale = 0.95f) + fadeOut(tween(190))
                    else -> fadeOut(tween(120))
                }
            },
            popEnterTransition = {
                when {
                    reduce -> EnterTransition.None
                    expressive -> scaleIn(tween(duration), initialScale = 0.95f) + fadeIn(tween(190))
                    else -> fadeIn(tween(160))
                }
            },
            popExitTransition = {
                if (reduce) ExitTransition.None else
                    slideOutHorizontally(tween(duration)) { direction * it / travel } + fadeOut(tween(150))
            },
        ) {
            composable(Routes.HOME) {
                val vm: HomeViewModel = viewModel(
                    factory = HomeViewModel.provideFactory(application),
                )
                com.fangshen.manual.ui.settings.LegacyMigration(firstLaunch = true)
                if (classic) com.fangshen.manual.classic.home.HomeScreen(
                    onNavigate = { route -> navController.navigate(route) },
                    viewModel = vm,
                ) else HomeScreen(
                    onNavigate = { route -> navController.navigate(route) },
                    viewModel = vm,
                    prescriptionViewModel = viewModel(
                        factory = PrescriptionListViewModel.provideFactory(application),
                    ),
                )
            }
            composable(Routes.DRUG_LIST) {
                val vm: DrugListViewModel = viewModel(
                    factory = DrugListViewModel.provideFactory(application),
                )
                if (classic) com.fangshen.manual.classic.drug.DrugListScreen(
                    onNavigate = { route -> navController.navigate(route) },
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                ) else DrugListScreen(
                    onNavigate = { route -> navController.navigate(route) },
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                )
            }
            composable(
                route = Routes.DRUG_DETAIL,
                arguments = listOf(
                    navArgument("drugId") { type = NavType.StringType },
                ),
            ) { backStackEntry ->
                val drugId = backStackEntry.arguments?.getString("drugId").orEmpty()
                val vm: DrugDetailViewModel = viewModel(
                    factory = DrugDetailViewModel.provideFactory(application, drugId),
                )
                if (classic) com.fangshen.manual.classic.drug.DrugDetailScreen(
                    onNavigate = { route -> navController.navigate(route) },
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                ) else DrugDetailScreen(
                    onNavigate = { route -> navController.navigate(route) },
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                )
            }
            composable(
                route = Routes.DRUG_EDIT,
                arguments = listOf(navArgument("drugId") { type = NavType.StringType }),
            ) { backStackEntry ->
                val drugId = backStackEntry.arguments?.getString("drugId").orEmpty()
                val vm: DrugEditViewModel = viewModel(
                    factory = DrugEditViewModel.provideFactory(application, drugId),
                )
                if (classic) com.fangshen.manual.classic.drug.DrugEditScreen(
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                ) else DrugEditScreen(
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                )
            }
            composable(
                route = Routes.ENTRY_NEW,
                arguments = listOf(
                    navArgument("type") { type = NavType.StringType },
                    navArgument("uri") {
                        type = NavType.StringType
                        defaultValue = ""
                        nullable = true
                    },
                    navArgument("drugId") {
                        type = NavType.StringType
                        defaultValue = ""
                        nullable = true
                    },
                ),
            ) { backStackEntry ->
                val type = backStackEntry.arguments?.getString("type").orEmpty()
                val uri = backStackEntry.arguments?.getString("uri")
                val drugId = backStackEntry.arguments?.getString("drugId")
                when (type) {
                    "DOSE" -> {
                        val vm: DoseRecordViewModel = viewModel(
                            factory = DoseRecordViewModel.provideFactory(
                                application, drugId?.takeIf { it.isNotBlank() },
                            ),
                        )
                        if (classic) com.fangshen.manual.classic.entry.DoseRecordScreen(
                            onBack = { navController.popBackStack() },
                            viewModel = vm,
                        ) else DoseRecordScreen(
                            onBack = { navController.popBackStack() },
                            viewModel = vm,
                        )
                    }
                    else -> {
                        val vm: EntryEditViewModel = viewModel(
                            factory = EntryEditViewModel.provideFactory(
                                application, type, uri?.takeIf { it.isNotBlank() }, 0L,
                            ),
                        )
                        if (classic) com.fangshen.manual.classic.entry.EntryEditScreen(
                            onBack = { navController.popBackStack() },
                            viewModel = vm,
                        ) else EntryEditScreen(
                            onBack = { navController.popBackStack() },
                            viewModel = vm,
                        )
                    }
                }
            }
            composable(
                route = Routes.ENTRY_DETAIL,
                arguments = listOf(navArgument("entryId") { type = NavType.LongType }),
            ) { backStackEntry ->
                val entryId = backStackEntry.arguments?.getLong("entryId") ?: 0L
                val vm: EntryDetailViewModel = viewModel(
                    factory = EntryDetailViewModel.provideFactory(application, entryId),
                )
                if (classic) com.fangshen.manual.classic.entry.EntryDetailScreen(
                    onNavigate = { route -> navController.navigate(route) },
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                ) else EntryDetailScreen(
                    onNavigate = { route -> navController.navigate(route) },
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                )
            }
            composable(
                route = Routes.ENTRY_EDIT,
                arguments = listOf(navArgument("entryId") { type = NavType.LongType }),
            ) { backStackEntry ->
                val entryId = backStackEntry.arguments?.getLong("entryId") ?: 0L
                // 编辑已有条目时复用详情 VM 读取类型不可行，这里通过详情数据流读取
                val vm: EntryEditViewModel = viewModel(
                    factory = EntryEditViewModel.provideFactory(application, "", null, entryId),
                )
                if (classic) com.fangshen.manual.classic.entry.EntryEditScreen(
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                ) else EntryEditScreen(
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                )
            }
            composable(Routes.SCHEDULE_LIST) {
                val vm: ScheduleListViewModel = viewModel(
                    factory = ScheduleListViewModel.provideFactory(application),
                )
                if (classic) com.fangshen.manual.classic.settings.ScheduleListScreen(
                    onNavigate = { route -> navController.navigate(route) },
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                ) else ScheduleListScreen(
                    onNavigate = { route -> navController.navigate(route) },
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                )
            }
            composable(Routes.REPORTS) {
                val vm: ReportListViewModel = viewModel(
                    factory = ReportListViewModel.provideFactory(application),
                )
                if (classic) com.fangshen.manual.classic.report.ReportListScreen(
                    onOpenReport = { fileName -> navController.navigate(Routes.reportReader(fileName)) },
                    onEditReport = { fileName -> navController.navigate(Routes.reportEdit(fileName)) },
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                ) else ReportListScreen(
                    onOpenReport = { fileName -> navController.navigate(Routes.reportReader(fileName)) },
                    onEditReport = { fileName -> navController.navigate(Routes.reportEdit(fileName)) },
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                )
            }
            composable(
                route = Routes.REPORT_READER,
                arguments = listOf(
                    navArgument("fileName") { type = NavType.StringType },
                ),
            ) { backStackEntry ->
                val fileName = backStackEntry.arguments?.getString("fileName").orEmpty()
                val vm: ReportReaderViewModel = viewModel(
                    factory = ReportReaderViewModel.provideFactory(
                        application, fileName,
                    ),
                )
                if (classic) com.fangshen.manual.classic.report.ReportReaderScreen(
                    fileName = fileName,
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                ) else ReportReaderScreen(
                    fileName = fileName,
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                )
            }
            composable(Routes.PRESCRIPTIONS) {
                val vm: PrescriptionListViewModel = viewModel(
                    factory = PrescriptionListViewModel.provideFactory(application),
                )
                if (classic) com.fangshen.manual.classic.prescription.PrescriptionListScreen(
                    onBack = { navController.popBackStack() },
                    onEdit = { displayName ->
                        navController.navigate(Routes.prescriptionEdit(displayName))
                    },
                    viewModel = vm,
                ) else PrescriptionListScreen(
                    onBack = { navController.popBackStack() },
                    onEdit = { displayName ->
                        navController.navigate(Routes.prescriptionEdit(displayName))
                    },
                    viewModel = vm,
                )
            }
            composable(
                route = Routes.PRESCRIPTION_EDIT,
                arguments = listOf(
                    navArgument("displayName") { type = NavType.StringType },
                ),
            ) { backStackEntry ->
                val displayName = backStackEntry.arguments?.getString("displayName").orEmpty()
                val vm: PrescriptionEditViewModel = viewModel(
                    factory = PrescriptionEditViewModel.provideFactory(
                        application, displayName,
                    ),
                )
                if (classic) com.fangshen.manual.classic.prescription.PrescriptionEditScreen(
                    displayName = displayName,
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                ) else PrescriptionEditScreen(
                    displayName = displayName,
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                )
            }
            composable(
                route = Routes.REPORT_EDIT,
                arguments = listOf(navArgument("fileName") { type = NavType.StringType }),
            ) { backStackEntry ->
                val fileName = backStackEntry.arguments?.getString("fileName").orEmpty()
                val vm: ReportEditViewModel = viewModel(
                    factory = ReportEditViewModel.provideFactory(
                        application, fileName,
                    ),
                )
                if (classic) com.fangshen.manual.classic.report.ReportEditScreen(
                    fileName = fileName,
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                ) else ReportEditScreen(
                    fileName = fileName,
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                )
            }
            composable(Routes.ALERTS) {
                val vm: AlertViewModel = viewModel(
                    factory = AlertViewModel.provideFactory(application),
                )
                if (classic) com.fangshen.manual.classic.alert.AlertScreen(
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                ) else AlertScreen(
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                )
            }
            composable(Routes.PROFILE) {
                val vm: ProfileViewModel = viewModel(
                    factory = ProfileViewModel.provideFactory(application),
                )
                if (classic) com.fangshen.manual.classic.settings.ProfileScreen(
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                ) else ProfileScreen(
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                )
            }
            composable(Routes.DATA_MANAGEMENT) {
                val vm: DataManagementViewModel = viewModel(
                    factory = DataManagementViewModel.provideFactory(application),
                )
                DataManagementScreen(
                    onBack = { navController.popBackStack() },
                    viewModel = vm,
                )
            }
            composable(Routes.HANDBOOK) {
                if (classic) com.fangshen.manual.classic.handbook.HandbookScreen(onBack = { navController.popBackStack() }) else HandbookScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.STATS) {
                if (classic) com.fangshen.manual.classic.stats.StatsScreen(
                    onBack = { navController.popBackStack() },
                    onNavigate = { route -> navController.navigate(route) },
                ) else StatsScreen(
                    onBack = { navController.popBackStack() },
                    onNavigate = { route -> navController.navigate(route) },
                )
            }
            composable(Routes.SETTINGS) {
                if (classic) com.fangshen.manual.classic.settings.SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onNavigate = { route -> navController.navigate(route) },
                ) else SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onNavigate = { route -> navController.navigate(route) },
                )
            }
            composable(Routes.DOCUMENTS) {
                if (classic) com.fangshen.manual.classic.docs.DocsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenDoc = { id -> navController.navigate(Routes.docReader(id)) },
                ) else DocsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenDoc = { id -> navController.navigate(Routes.docReader(id)) },
                )
            }
            composable(
                route = Routes.DOC_READER,
                arguments = listOf(navArgument("docId") { type = NavType.StringType }),
            ) { backStackEntry ->
                val docId = backStackEntry.arguments?.getString("docId").orEmpty()
                if (classic) com.fangshen.manual.classic.docs.DocReaderScreen(
                    docId = docId,
                    onBack = { navController.popBackStack() },
                    onOpenDoc = { id -> navController.navigate(Routes.docReader(id)) },
                ) else DocReaderScreen(
                    docId = docId,
                    onBack = { navController.popBackStack() },
                    onOpenDoc = { id -> navController.navigate(Routes.docReader(id)) },
                )
            }
            composable(Routes.ABOUT) { if (classic) com.fangshen.manual.classic.settings.AboutScreen(onBack = { navController.popBackStack() }) else AboutScreen(onBack = { navController.popBackStack() }) }
            composable(Routes.DISCLAIMER) { if (classic) com.fangshen.manual.classic.settings.DisclaimerScreen(onBack = { navController.popBackStack() }) else DisclaimerScreen(onBack = { navController.popBackStack() }) }
        }
    }
}
