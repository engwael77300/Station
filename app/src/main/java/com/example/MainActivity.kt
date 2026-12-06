package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.FuelDatabase
import com.example.data.repository.FuelRepository
import com.example.ui.FuelStationViewModel
import com.example.ui.UiEvent
import com.example.ui.screens.BackupScreen
import com.example.ui.screens.BranchesScreen
import com.example.ui.screens.CustomerDetailScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.ReportScreen
import com.example.ui.screens.SalesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.FuelStationTheme
import kotlinx.coroutines.launch

object Routes {
    const val SALES = "sales"
    const val CUSTOMERS = "customers"
    const val CUSTOMER_DETAIL = "customer_detail/{customerId}"
    const val EXPENSES = "expenses"
    const val REPORT = "report"
    const val SETTINGS = "settings"
    const val BRANCHES = "branches"
    const val BACKUP = "backup"

    fun customerDetail(customerId: Long): String = "customer_detail/$customerId"
}

private data class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val bottomTabs = listOf(
    BottomTab(Routes.SALES, "المبيعات", Icons.Filled.LocalGasStation, Icons.Outlined.LocalGasStation, "nav_sales"),
    BottomTab(Routes.CUSTOMERS, "العملاء", Icons.Filled.People, Icons.Outlined.People, "nav_customers"),
    BottomTab(Routes.EXPENSES, "المصروفات", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_expenses"),
    BottomTab(Routes.REPORT, "التقرير", Icons.Filled.Assessment, Icons.Outlined.Assessment, "nav_report")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val database = FuelDatabase.getInstance(applicationContext)
        val repository = FuelRepository(database.fuelDao())

        setContent {
            FuelStationTheme {
                val viewModel: FuelStationViewModel = viewModel(
                    factory = FuelStationViewModel.Factory(repository, applicationContext)
                )
                FuelStationApp(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FuelStationApp(viewModel: FuelStationViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: Routes.SALES

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is UiEvent.ShareFile -> {
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        event.file
                    )
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = event.mimeType
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "مشاركة الملف"))
                }
            }
        }
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = state.activeBranch.stationTitle.ifBlank { "إدارة محطة الوقود" },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = state.activeBranch.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                HorizontalDivider()
                Spacer(Modifier.padding(top = 8.dp))
                NavigationDrawerItem(
                    label = { Text("الإعدادات والعمال") },
                    selected = currentRoute == Routes.SETTINGS,
                    onClick = {
                        scope.launch { drawerState.close() }
                        navigateTopLevel(Routes.SETTINGS)
                    },
                    icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                NavigationDrawerItem(
                    label = { Text("الفروع") },
                    selected = currentRoute == Routes.BRANCHES,
                    onClick = {
                        scope.launch { drawerState.close() }
                        navigateTopLevel(Routes.BRANCHES)
                    },
                    icon = { Icon(Icons.Outlined.Business, contentDescription = null) },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                NavigationDrawerItem(
                    label = { Text("النسخ الاحتياطي") },
                    selected = currentRoute == Routes.BACKUP,
                    onClick = {
                        scope.launch { drawerState.close() }
                        navigateTopLevel(Routes.BACKUP)
                    },
                    icon = { Icon(Icons.Outlined.Backup, contentDescription = null) },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = when {
                                    currentRoute == Routes.SETTINGS -> "الإعدادات والعمال"
                                    currentRoute == Routes.BRANCHES -> "الفروع"
                                    currentRoute == Routes.BACKUP -> "النسخ الاحتياطي"
                                    else -> "إدارة محطة الوقود"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("open_drawer_button")
                            ) {
                                Icon(Icons.Filled.Menu, contentDescription = "فتح القائمة")
                            }
                        },
                        actions = {
                            if (state.branches.size > 1) {
                                var branchMenuOpen by remember { mutableStateOf(false) }
                                Box {
                                    TextButton(onClick = { branchMenuOpen = true }) {
                                        Text(state.activeBranch.name)
                                    }
                                    DropdownMenu(
                                        expanded = branchMenuOpen,
                                        onDismissRequest = { branchMenuOpen = false }
                                    ) {
                                        state.branches.forEach { b ->
                                            DropdownMenuItem(
                                                text = { Text(b.name) },
                                                onClick = {
                                                    viewModel.switchBranch(b.id)
                                                    branchMenuOpen = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            titleContentColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                },
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            bottomTabs.forEach { item ->
                                val selected = currentRoute == item.route ||
                                    (item.route == Routes.CUSTOMERS && currentRoute.startsWith("customer_detail"))
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    },
                                    label = { Text(item.label) },
                                    modifier = Modifier.testTag(item.testTag)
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
                    if (useNavigationRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            bottomTabs.forEach { item ->
                                val selected = currentRoute == item.route ||
                                    (item.route == Routes.CUSTOMERS && currentRoute.startsWith("customer_detail"))
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    },
                                    label = { Text(item.label) },
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = Routes.SALES,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 680.dp)
                        ) {
                            composable(Routes.SALES) {
                                SalesScreen(
                                    state = state,
                                    viewModel = viewModel,
                                    onOpenSettings = { navigateTopLevel(Routes.SETTINGS) },
                                    onShowMessage = { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                )
                            }
                            composable(Routes.CUSTOMERS) {
                                CustomersScreen(
                                    state = state,
                                    viewModel = viewModel,
                                    onCustomerClick = { customerId ->
                                        navController.navigate(Routes.customerDetail(customerId))
                                    }
                                )
                            }
                            composable(
                                route = Routes.CUSTOMER_DETAIL,
                                arguments = listOf(navArgument("customerId") { type = NavType.LongType })
                            ) { backStackEntry ->
                                val customerId = backStackEntry.arguments?.getLong("customerId") ?: -1L
                                val customer = state.customers.firstOrNull { it.id == customerId }
                                if (customer != null) {
                                    CustomerDetailScreen(
                                        customer = customer,
                                        state = state,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() }
                                    )
                                } else {
                                    LaunchedEffect(Unit) { navController.popBackStack() }
                                }
                            }
                            composable(Routes.EXPENSES) {
                                ExpensesScreen(
                                    state = state,
                                    viewModel = viewModel
                                )
                            }
                            composable(Routes.REPORT) {
                                ReportScreen(
                                    state = state,
                                    viewModel = viewModel
                                )
                            }
                            composable(Routes.SETTINGS) {
                                SettingsScreen(
                                    state = state,
                                    viewModel = viewModel
                                )
                            }
                            composable(Routes.BRANCHES) {
                                BranchesScreen(
                                    state = state,
                                    viewModel = viewModel
                                )
                            }
                            composable(Routes.BACKUP) {
                                BackupScreen(
                                    state = state,
                                    viewModel = viewModel
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
