package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.configureAppCheck
import com.example.data.AppMode
import com.example.data.LocalCanteenStore
import com.example.data.OrderStatus
import com.example.data.UiState
import com.example.data.copyFor
import com.example.ui.components.BrandTopBar
import com.example.ui.screens.AdminLoginScreen
import com.example.ui.screens.LocalPosInvoice
import com.example.ui.screens.OwnerAdminScreen
import com.example.ui.screens.OwnerDashboardScreen
import com.example.ui.screens.OwnerFinanceScreen
import com.example.ui.screens.OwnerGstScreen
import com.example.ui.screens.OwnerInventorySuppliersScreen
import com.example.ui.screens.OwnerKitchenScreen
import com.example.ui.screens.OwnerMenuSlotsScreen
import com.example.ui.screens.OwnerMoreHubScreen
import com.example.ui.screens.OwnerOrdersScreen
import com.example.data.CanteenRole
import com.example.data.initialTabIndex
import com.example.ui.screens.OwnerInstitutionAnalyticsScreen
import com.example.ui.screens.OwnerPaymentLedgerScreen
import com.example.ui.screens.OwnerPosScreen
import com.example.ui.screens.OwnerReportsScreen
import com.example.ui.screens.OwnerStaffManagementScreen
import com.example.ui.screens.StudentCartScreen
import com.example.ui.screens.StudentHomeScreen
import com.example.ui.screens.StudentMenuScreen
import com.example.ui.screens.StudentOrdersScreen
import com.example.ui.screens.StudentProfileScreen
import com.example.ui.screens.StudentSavedScreen
import com.example.ui.theme.SuSmartCanteenTheme
import com.example.viewmodel.CanteenViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure App Check before setContent or any Firebase AI Logic calls (used by receipt OCR).
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            SuSmartCanteenTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    SmartCanteenApp()
                }
            }
        }
    }
}

private data class NavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

@Composable
private fun SmartCanteenApp() {
    val vm: CanteenViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                CanteenViewModel(
                    store = LocalCanteenStore(app.applicationContext),
                )
            }
        },
    )

    val appMode by vm.appMode.collectAsStateWithLifecycle()
    val showAdminLogin by vm.showAdminLogin.collectAsStateWithLifecycle()
    val isAdminLoggedIn by vm.isAdminLoggedIn.collectAsStateWithLifecycle()
    val adminLoginError by vm.adminLoginError.collectAsStateWithLifecycle()
    val isUsingDefaultAdminPassword by vm.isUsingDefaultAdminPassword.collectAsStateWithLifecycle()

    val customerIdentity by vm.customerIdentity.collectAsStateWithLifecycle()
    val savedDishIds by vm.savedDishIds.collectAsStateWithLifecycle()
    val selectedLanguage by vm.selectedLanguage.collectAsStateWithLifecycle()
    val copy = remember(selectedLanguage) { copyFor(selectedLanguage) }
    val settings by vm.merchantSettings.collectAsStateWithLifecycle()
    val menuState by vm.menuState.collectAsStateWithLifecycle()
    val slots by vm.breakSlots.collectAsStateWithLifecycle()
    val selectedDept by vm.selectedDepartment.collectAsStateWithLifecycle()
    val selectedCategory by vm.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val jainOnly by vm.jainOnlyFilter.collectAsStateWithLifecycle()
    val cart by vm.cart.collectAsStateWithLifecycle()
    val selectedSlotId by vm.selectedSlotId.collectAsStateWithLifecycle()
    val selectedPaymentApp by vm.selectedPaymentApp.collectAsStateWithLifecycle()
    val activeReservation by vm.activeReservation.collectAsStateWithLifecycle()
    val utrInput by vm.utrInput.collectAsStateWithLifecycle()
    val receiptUri by vm.receiptUri.collectAsStateWithLifecycle()
    val verificationState by vm.verificationState.collectAsStateWithLifecycle()
    val isSubmitting by vm.isSubmittingOrder.collectAsStateWithLifecycle()
    val ordersState by vm.ordersState.collectAsStateWithLifecycle()
    val trackedOrder by vm.trackedOrder.collectAsStateWithLifecycle()
    val auditLogs by vm.auditLogsState.collectAsStateWithLifecycle()
    val batchPreparedCounts by vm.batchPreparedCounts.collectAsStateWithLifecycle()
    val inventory by vm.inventory.collectAsStateWithLifecycle()
    val expenses by vm.expenses.collectAsStateWithLifecycle()
    val bannerMessage by vm.bannerMessage.collectAsStateWithLifecycle()
    val syncState by vm.syncState.collectAsStateWithLifecycle()
    val activeStaff by vm.activeStaffAccount.collectAsStateWithLifecycle()
    val staffAccounts by vm.staffAccounts.collectAsStateWithLifecycle()
    val staffActivityLogs by vm.staffActivityLogs.collectAsStateWithLifecycle()
    val activeRole = activeStaff?.role ?: CanteenRole.CANTEEN_OWNER
    val appContext = androidx.compose.ui.platform.LocalContext.current

    androidx.compose.runtime.DisposableEffect(appContext) {
        val unregister = vm.startConnectivityObserver(appContext)
        onDispose { unregister() }
    }

    var studentTab by rememberSaveable { mutableIntStateOf(0) }
    var ownerTab by rememberSaveable { mutableIntStateOf(0) }
    var moreSection by rememberSaveable { mutableStateOf("") }
    var showStudentCart by rememberSaveable { mutableStateOf(false) }
    val localPosInvoices = remember { androidx.compose.runtime.mutableStateListOf<LocalPosInvoice>() }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(bannerMessage) {
        bannerMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.dismissBanner()
        }
    }

    LaunchedEffect(activeStaff?.id) {
        activeStaff?.let { staff ->
            ownerTab = staff.role.initialTabIndex()
            moreSection = ""
        }
    }

    if (!isAdminLoggedIn) {
        AdminLoginScreen(
            errorMessage = adminLoginError,
            isUsingDefaultPassword = isUsingDefaultAdminPassword,
            onLogin = vm::loginAdmin,
            onBackToOrdering = null,
        )
        return
    }

    // Back button returns from More sub-screen to More hub, then to Dashboard
    BackHandler(enabled = ownerTab != 0 || moreSection.isNotEmpty()) {
        if (ownerTab == 4 && moreSection.isNotEmpty()) {
            moreSection = ""
        } else {
            ownerTab = 0
        }
    }

    val allOrdersList = (ordersState as? UiState.Success)?.data.orEmpty()
    val pendingOrdersCount = remember(allOrdersList) {
        allOrdersList.count { it.parsedOrderStatus() == OrderStatus.SUBMITTED }
    }

    val ownerTabs = listOf(
        NavTab("Dashboard", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
        NavTab("Orders", Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
        NavTab("POS", Icons.Rounded.PointOfSale, Icons.Outlined.PointOfSale),
        NavTab("Kitchen", Icons.Rounded.Kitchen, Icons.Outlined.Kitchen),
        NavTab("More", Icons.Rounded.Menu, Icons.Outlined.Menu),
    )

    val activeTabs = ownerTabs
    val activeIndex = ownerTab
    val setActiveIndex: (Int) -> Unit = { idx ->
        ownerTab = idx
        if (idx != 4) moreSection = ""
    }

    val dishes = (menuState as? UiState.Success)?.data.orEmpty()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        activeTabs.forEachIndexed { idx, tab ->
                            val badgeCount = if (idx == 1) pendingOrdersCount else 0
                            NavigationBarItem(
                                selected = activeIndex == idx,
                                onClick = { setActiveIndex(idx) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (badgeCount > 0) Badge { Text("$badgeCount") }
                                        }
                                    ) {
                                        Icon(
                                            if (activeIndex == idx) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
                                    }
                                },
                                label = { Text(tab.label, maxLines = 1) },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        activeTabs.forEachIndexed { idx, tab ->
                            val badgeCount = if (idx == 1) pendingOrdersCount else 0
                            NavigationRailItem(
                                selected = activeIndex == idx,
                                onClick = { setActiveIndex(idx) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (badgeCount > 0) Badge { Text("$badgeCount") }
                                        }
                                    ) {
                                        Icon(
                                            if (activeIndex == idx) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
                                    }
                                },
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    BrandTopBar(
                        title = "Smart Canteen · ${activeRole.displayLabel}",
                        canteenOpen = settings.canteenOpen,
                        appMode = AppMode.OWNER,
                        isAdminLoggedIn = true,
                        cartBadgeCount = 0,
                        onOpenCart = null,
                        onToggleAdminOrCustomer = vm::logoutAdmin,
                    )

                    when (ownerTab) {
                        0 -> OwnerDashboardScreen(
                            ordersState = ordersState,
                            slots = slots,
                            batchPreparedCounts = batchPreparedCounts,
                            settings = settings,
                            syncState = syncState,
                            menuDishCount = dishes.size,
                            onToggleCanteenOpen = { open ->
                                vm.saveMerchantSettings(
                                    settings.canteenName,
                                    settings.upiVpa,
                                    open,
                                    settings.announcement,
                                    settings.openingHours,
                                )
                            },
                            onNavigateTab = { ownerTab = it },
                            modifier = Modifier.weight(1f),
                        )
                        1 -> OwnerOrdersScreen(
                            ordersState = ordersState,
                            availableSlots = slots,
                            onConfirmMerchantPayment = vm::confirmMerchantPayment,
                            onRequestClarification = vm::requestEvidenceClarification,
                            onMarkSuperseded = vm::markEvidenceSuperseded,
                            onRescheduleOrder = vm::rescheduleOrder,
                            onAcceptOrder = { id -> vm.updateOrderStatus(id, OrderStatus.ACCEPTED) },
                            onRejectOrder = { id, reason -> vm.updateOrderStatus(id, OrderStatus.REJECTED, reason) },
                            onUpdateRefundState = vm::updateRefundState,
                            modifier = Modifier.weight(1f),
                        )
                        2 -> OwnerPosScreen(
                            dishes = dishes,
                            issuedInvoices = localPosInvoices,
                            onRecordPosInvoice = { inv -> localPosInvoices.add(0, inv) },
                            modifier = Modifier.weight(1f),
                        )
                        3 -> OwnerKitchenScreen(
                            ordersState = ordersState,
                            batchPreparedCounts = batchPreparedCounts,
                            onRecordBatchPrepared = vm::recordBatchPrepared,
                            onAdvanceOrder = { id, next -> vm.updateOrderStatus(id, next) },
                            modifier = Modifier.weight(1f),
                        )
                        else -> when (moreSection) {
                            "menu" -> OwnerMenuSlotsScreen(
                                dishes = dishes,
                                slots = slots,
                                menuIsSeededInCloud = true,
                                onSeedCatalog = vm::resetCatalogToDefault,
                                onToggleDish = vm::toggleDishAvailability,
                                onSaveDish = vm::saveMenuItem,
                                onDeleteDish = vm::deleteMenuItem,
                                onToggleSlot = vm::toggleSlotStatus,
                                onSetSlotStatus = vm::setSlotStatus,
                                modifier = Modifier.weight(1f),
                            )
                            "finance" -> OwnerFinanceScreen(
                                orders = allOrdersList,
                                expenses = expenses,
                                posInvoices = localPosInvoices,
                                onBack = { moreSection = "" },
                                modifier = Modifier.weight(1f),
                            )
                            "gst" -> OwnerGstScreen(
                                posInvoices = localPosInvoices,
                                onBack = { moreSection = "" },
                                modifier = Modifier.weight(1f),
                            )
                            "inventory" -> OwnerInventorySuppliersScreen(
                                inventory = inventory,
                                onBack = { moreSection = "" },
                                modifier = Modifier.weight(1f),
                            )
                            "ledger" -> OwnerPaymentLedgerScreen(
                                orders = allOrdersList,
                                onBack = { moreSection = "" },
                                modifier = Modifier.weight(1f),
                            )
                            "institution" -> OwnerInstitutionAnalyticsScreen(
                                orders = allOrdersList,
                                slots = slots,
                                auditLogs = auditLogs,
                                menuDishCount = dishes.size,
                                onBack = { moreSection = "" },
                                modifier = Modifier.weight(1f),
                            )
                            "staff" -> OwnerStaffManagementScreen(
                                staffAccounts = staffAccounts,
                                activeStaff = activeStaff,
                                activityLogs = staffActivityLogs,
                                onBack = { moreSection = "" },
                                modifier = Modifier.weight(1f),
                            )
                            "reports" -> OwnerReportsScreen(
                                orders = allOrdersList,
                                auditLogs = auditLogs,
                                posInvoices = localPosInvoices,
                                onBack = { moreSection = "" },
                                modifier = Modifier.weight(1f),
                            )
                            "settings" -> OwnerAdminScreen(
                                orders = allOrdersList,
                                auditLogs = auditLogs,
                                inventory = inventory,
                                expenses = expenses,
                                settings = settings,
                                adminUsername = vm.adminUsername,
                                isUsingDefaultPassword = isUsingDefaultAdminPassword,
                                onVerifyAndCollectOrder = { id -> vm.updateOrderStatus(id, OrderStatus.COLLECTED) },
                                onSaveSettings = vm::saveMerchantSettings,
                                onSaveInventory = vm::saveInventoryItem,
                                onDeleteInventory = vm::deleteInventoryItem,
                                onAddExpense = vm::addExpense,
                                onDeleteExpense = vm::deleteExpense,
                                onChangeAdminPassword = vm::changeAdminPassword,
                                onLogoutAdmin = vm::logoutAdmin,
                                syncState = syncState,
                                onSaveRemoteEndpoints = vm::updateRemoteEndpoints,
                                onCheckBackendHealth = vm::checkBackendHealth,
                                onNavigateToMenu = { moreSection = "menu" },
                                onToggleCanteenOpen = { open ->
                                    vm.saveMerchantSettings(
                                        settings.canteenName,
                                        settings.upiVpa,
                                        open,
                                        settings.announcement,
                                        settings.openingHours,
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                            else -> OwnerMoreHubScreen(
                                syncState = syncState,
                                menuDishCount = dishes.size,
                                inventoryCount = inventory.size,
                                lowStockCount = inventory.count { it.currentStock <= it.lowStockThreshold },
                                posInvoiceCount = localPosInvoices.size,
                                auditCount = auditLogs.size,
                                activeRole = activeRole,
                                onSelectSection = { moreSection = it },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}
