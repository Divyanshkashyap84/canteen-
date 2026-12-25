package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppLanguage
import com.example.data.AppMode
import com.example.data.BreakSlot
import com.example.data.CampusDepartments
import com.example.data.CanteenOrder
import com.example.data.CartEntry
import com.example.data.CentralSyncClient
import com.example.data.CentralSyncConfig
import com.example.data.CentralSyncState
import com.example.data.CustomerIdentity
import com.example.data.ImageGroup
import com.example.data.LocalCanteenStore
import com.example.data.SyncStatus
import com.example.data.MenuItem
import com.example.data.MerchantSettings
import com.example.data.ExpenseEntry
import com.example.data.InventoryIngredient
import com.example.data.OrderStatus
import com.example.data.PaymentApp
import com.example.data.PaymentIntelligenceEngine
import com.example.data.PaymentVerificationReport
import com.example.data.RefundState
import com.example.data.SlotReservation
import com.example.data.SlotStatus
import com.example.data.StaffAccount
import com.example.data.StaffActivityEntry
import com.example.data.StaffDirectory
import com.example.data.UiState
import com.example.data.VerificationAudit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface VerificationUiState {
    data object Idle : VerificationUiState
    data object Analyzing : VerificationUiState
    data class Verified(val report: PaymentVerificationReport) : VerificationUiState
    data class Error(val message: String) : VerificationUiState
}

class CanteenViewModel(
    private val store: LocalCanteenStore,
) : ViewModel() {

    private val paymentEngine = PaymentIntelligenceEngine()
    private val syncClient = CentralSyncClient()

    private val _syncState = MutableStateFlow(
        CentralSyncState(
            status = CentralSyncConfig.resolveStatus(
                apiBaseUrl = store.getRemoteApiBaseUrl(),
                isNetworkConnected = false,
                lastSyncedAtMs = 0L,
                nowMs = System.currentTimeMillis(),
            ),
            apiBaseUrl = store.getRemoteApiBaseUrl(),
            publicWebsiteUrl = store.getPublicWebsiteUrl(),
        )
    )
    val syncState: StateFlow<CentralSyncState> = _syncState.asStateFlow()

    private val _appMode = MutableStateFlow(AppMode.STUDENT)
    val appMode: StateFlow<AppMode> = _appMode.asStateFlow()

    private val _showAdminLogin = MutableStateFlow(false)
    val showAdminLogin: StateFlow<Boolean> = _showAdminLogin.asStateFlow()

    private val _isAdminLoggedIn = MutableStateFlow(false)
    val isAdminLoggedIn: StateFlow<Boolean> = _isAdminLoggedIn.asStateFlow()

    private val _adminLoginError = MutableStateFlow<String?>(null)
    val adminLoginError: StateFlow<String?> = _adminLoginError.asStateFlow()

    private val _isUsingDefaultAdminPassword = MutableStateFlow(store.isUsingDefaultDevPassword())
    val isUsingDefaultAdminPassword: StateFlow<Boolean> = _isUsingDefaultAdminPassword.asStateFlow()

    private val _staffAccounts = MutableStateFlow(StaffDirectory.defaultAccounts())
    val staffAccounts: StateFlow<List<StaffAccount>> = _staffAccounts.asStateFlow()

    private val _activeStaffAccount = MutableStateFlow<StaffAccount?>(null)
    val activeStaffAccount: StateFlow<StaffAccount?> = _activeStaffAccount.asStateFlow()

    private val _staffActivityLogs = MutableStateFlow<List<StaffActivityEntry>>(emptyList())
    val staffActivityLogs: StateFlow<List<StaffActivityEntry>> = _staffActivityLogs.asStateFlow()

    val adminUsername: String get() = _activeStaffAccount.value?.username ?: store.getAdminUsername()

    private val _selectedDepartment = MutableStateFlow(CampusDepartments.ALL.first())
    val selectedDepartment: StateFlow<String> = _selectedDepartment.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _jainOnlyFilter = MutableStateFlow(false)
    val jainOnlyFilter: StateFlow<Boolean> = _jainOnlyFilter.asStateFlow()

    private val _cart = MutableStateFlow<List<CartEntry>>(emptyList())
    val cart: StateFlow<List<CartEntry>> = _cart.asStateFlow()

    private val _selectedSlotId = MutableStateFlow<String?>(null)
    val selectedSlotId: StateFlow<String?> = _selectedSlotId.asStateFlow()

    private val _selectedPaymentApp = MutableStateFlow(PaymentApp.GPAY)
    val selectedPaymentApp: StateFlow<PaymentApp> = _selectedPaymentApp.asStateFlow()

    private val _utrInput = MutableStateFlow("")
    val utrInput: StateFlow<String> = _utrInput.asStateFlow()

    private val _receiptUri = MutableStateFlow<Uri?>(null)
    val receiptUri: StateFlow<Uri?> = _receiptUri.asStateFlow()

    private val _verificationState = MutableStateFlow<VerificationUiState>(VerificationUiState.Idle)
    val verificationState: StateFlow<VerificationUiState> = _verificationState.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _isSubmittingOrder = MutableStateFlow(false)
    val isSubmittingOrder: StateFlow<Boolean> = _isSubmittingOrder.asStateFlow()

    private val _trackedOrder = MutableStateFlow<CanteenOrder?>(null)
    val trackedOrder: StateFlow<CanteenOrder?> = _trackedOrder.asStateFlow()

    val customerIdentity: StateFlow<CustomerIdentity> = store.customerIdentity
    val savedDishIds: StateFlow<Set<String>> = store.savedDishIds
    val selectedLanguage: StateFlow<AppLanguage> = store.selectedLanguage
    val merchantSettings: StateFlow<MerchantSettings> = store.settings
    val breakSlots: StateFlow<List<BreakSlot>> = store.breakSlots
    val activeReservation: StateFlow<SlotReservation?> = store.activeReservation
    val auditLogsState: StateFlow<List<VerificationAudit>> = store.auditLogs
    val batchPreparedCounts: StateFlow<Map<String, Int>> = store.batchPreparedCounts
    val inventory: StateFlow<List<InventoryIngredient>> = store.inventory
    val expenses: StateFlow<List<ExpenseEntry>> = store.expenses

    val menuState: StateFlow<UiState<List<MenuItem>>> = store.menuItems
        .map<List<MenuItem>, UiState<List<MenuItem>>> { UiState.Success(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(store.menuItems.value))

    val ordersState: StateFlow<UiState<List<CanteenOrder>>> = store.orders
        .map<List<CanteenOrder>, UiState<List<CanteenOrder>>> { UiState.Success(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(store.orders.value))

    // --- Admin Portal Authentication (Username / Salted-Hash Password + Rate Limit) ---

    fun openAdminPortal() {
        _adminLoginError.value = null
        if (_isAdminLoggedIn.value) {
            _appMode.value = AppMode.OWNER
            _showAdminLogin.value = false
        } else {
            _showAdminLogin.value = true
        }
    }

    fun closeAdminLogin() {
        _adminLoginError.value = null
        _showAdminLogin.value = false
    }

    fun loginAdmin(username: String, password: String) {
        val result = store.verifyStaffLogin(username, password)
        result.onSuccess { staff ->
            _activeStaffAccount.value = staff
            _staffAccounts.update { list ->
                list.map { if (it.id == staff.id) staff else it }
            }
            _staffActivityLogs.update { logs ->
                listOf(
                    StaffActivityEntry(
                        id = "act_${System.currentTimeMillis()}",
                        username = staff.username,
                        role = staff.role,
                        action = "Signed in (${staff.shiftLabel})",
                    )
                ) + logs.take(49)
            }
            _isAdminLoggedIn.value = true
            _adminLoginError.value = null
            _showAdminLogin.value = false
            _appMode.value = AppMode.OWNER
            _isUsingDefaultAdminPassword.value = store.isUsingDefaultDevPassword()
            _bannerMessage.value = "Signed in as ${staff.role.displayLabel} (${staff.username})."
        }.onFailure { err ->
            _adminLoginError.value = err.message ?: "Invalid credentials."
        }
    }

    fun logoutAdmin() {
        _activeStaffAccount.value?.let { staff ->
            _staffActivityLogs.update { logs ->
                listOf(
                    StaffActivityEntry(
                        id = "act_${System.currentTimeMillis()}",
                        username = staff.username,
                        role = staff.role,
                        action = "Signed out",
                    )
                ) + logs.take(49)
            }
        }
        _activeStaffAccount.value = null
        _isAdminLoggedIn.value = false
        _appMode.value = AppMode.STUDENT
        _showAdminLogin.value = false
        _bannerMessage.value = "Signed out of Staff Portal."
    }

    fun changeAdminPassword(currentPassword: String, newPassword: String, confirmPassword: String) {
        if (newPassword != confirmPassword) {
            _bannerMessage.value = "New passwords do not match."
            return
        }
        store.changeAdminPassword(currentPassword, newPassword)
            .onSuccess {
                _isUsingDefaultAdminPassword.value = store.isUsingDefaultDevPassword()
                _bannerMessage.value = "Admin password updated securely."
            }
            .onFailure { err ->
                _bannerMessage.value = err.message ?: "Could not update password."
            }
    }

    fun switchToCustomerMode() {
        _appMode.value = AppMode.STUDENT
        _showAdminLogin.value = false
    }

    // --- Customer Ordering Actions (Zero Login) ---

    fun selectDepartment(dept: String) {
        _selectedDepartment.value = dept
        _selectedSlotId.value = null
    }

    fun selectCategory(category: String) { _selectedCategory.value = category }
    fun updateSearchQuery(q: String) { _searchQuery.value = q }
    fun toggleJainOnly() { _jainOnlyFilter.update { !it } }
    fun selectPaymentApp(app: PaymentApp) { _selectedPaymentApp.value = app }
    fun selectSlot(slotId: String) {
        store.reserveSlotAtomic(slotId)
            .onSuccess {
                _selectedSlotId.value = slotId
            }
            .onFailure { err ->
                _bannerMessage.value = err.message ?: "Selected break slot is unavailable."
            }
    }
    fun releaseExpiredSlotHolds() {
        store.releaseExpiredReservations()
    }
    fun updateUtrInput(value: String) { _utrInput.value = value.filter { it.isLetterOrDigit() }.uppercase().take(24) }
    fun setReceiptUri(uri: Uri?) {
        _receiptUri.value = uri
        _verificationState.value = VerificationUiState.Idle
    }
    fun dismissBanner() { _bannerMessage.value = null }

    fun saveCustomerIdentity(identity: CustomerIdentity, showToast: Boolean = true) {
        store.saveCustomerIdentity(identity)
        if (identity.course.isNotBlank() && identity.course in CampusDepartments.ALL) {
            _selectedDepartment.value = identity.course
        }
        if (showToast) {
            _bannerMessage.value = "Saved details for ${identity.fullName.ifBlank { identity.customerType.displayLabel }}."
        }
    }

    fun toggleSavedDish(dishId: String) {
        store.toggleSavedDish(dishId)
    }

    fun setLanguage(language: AppLanguage) {
        store.setLanguage(language)
    }

    fun addToCart(
        item: MenuItem,
        variantLabel: String = item.parsedVariants().firstOrNull()?.label ?: "Regular",
        variantDeltaInr: Int = item.parsedVariants().firstOrNull()?.priceDeltaInr ?: 0,
        addCheese: Boolean = false,
        jainPrep: Boolean = false,
        extraChutney: Boolean = false,
        spiceLevel: String = "Medium",
        quantity: Int = 1,
    ) {
        val safeQty = quantity.coerceIn(1, 20)
        val key = "${item.id}|$variantLabel|$addCheese|$jainPrep|$extraChutney|$spiceLevel"
        _cart.update { list ->
            val existing = list.find { it.key == key }
            if (existing != null) {
                list.map { if (it.key == key) it.copy(quantity = (it.quantity + safeQty).coerceAtMost(20)) else it }
            } else {
                list + CartEntry(
                    key = key,
                    item = item,
                    variantLabel = variantLabel,
                    variantDeltaInr = variantDeltaInr,
                    addCheese = addCheese,
                    jainPrep = jainPrep,
                    extraChutney = extraChutney,
                    spiceLevel = spiceLevel,
                    quantity = safeQty,
                )
            }
        }
        _bannerMessage.value = "Added ${if (safeQty > 1) "${safeQty}× " else ""}${item.name} to cart"
    }

    fun reorderFromOrder(order: CanteenOrder) {
        val dishes = store.menuItems.value
        var added = 0
        dishes.forEach { dish ->
            if (order.itemsSummary.contains(dish.name, ignoreCase = true) && dish.available) {
                addToCart(dish)
                added++
            }
        }
        _bannerMessage.value = if (added > 0) "Added $added dishes from ${order.tokenCode} to cart"
        else "Could not match dishes from that order."
    }

    fun incrementCartItem(key: String) {
        _cart.update { list -> list.map { if (it.key == key) it.copy(quantity = (it.quantity + 1).coerceAtMost(20)) else it } }
    }

    fun decrementCartItem(key: String) {
        _cart.update { list -> list.mapNotNull { if (it.key == key) (if (it.quantity <= 1) null else it.copy(quantity = it.quantity - 1)) else it } }
    }

    fun clearCart() {
        _cart.value = emptyList()
        _receiptUri.value = null
        _utrInput.value = ""
        _verificationState.value = VerificationUiState.Idle
    }

    fun cartTotalInr(): Int = _cart.value.sumOf { it.lineTotalInr }

    fun runReceiptAnalysis(context: Context) {
        val total = cartTotalInr()
        if (total <= 0) {
            _verificationState.value = VerificationUiState.Error("Add at least one dish before verifying payment.")
            return
        }
        val uri = _receiptUri.value
        val manualUtr = _utrInput.value
        if (uri == null && manualUtr.length < 10) {
            _verificationState.value = VerificationUiState.Error("Upload a UPI payment screenshot or enter your 12-digit UTR reference.")
            return
        }

        val settings = merchantSettings.value
        viewModelScope.launch {
            _verificationState.value = VerificationUiState.Analyzing
            try {
                val inspection = uri?.let { paymentEngine.inspectImageBytes(context, it) }
                val report = paymentEngine.analyzeReceipt(
                    inspection = inspection,
                    expectedAmountInr = total,
                    expectedUpiVpa = settings.upiVpa,
                    expectedMerchantName = settings.canteenName,
                    manualUtr = manualUtr,
                    checkDuplicate = { utr, hash -> store.checkReceiptDuplicates(utr, hash) },
                    checkSimilarImage = { dHash -> store.checkSimilarPerceptualHash(dHash) },
                )
                if (_utrInput.value.isBlank() && report.extractedUtr.isNotBlank()) {
                    _utrInput.value = report.extractedUtr.take(24)
                }
                _verificationState.value = VerificationUiState.Verified(report)
            } catch (e: TimeoutCancellationException) {
                _verificationState.value = VerificationUiState.Error("Receipt analysis timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _verificationState.value = VerificationUiState.Error(e.localizedMessage ?: "Receipt analysis failed.")
            }
        }
    }

    fun placePrepaidOrder(identity: CustomerIdentity, onSuccess: (CanteenOrder) -> Unit) {
        val currentCart = _cart.value
        val total = cartTotalInr()
        val slots = breakSlots.value
        val chosenSlot = slots.find { it.id == _selectedSlotId.value } ?: slots.firstOrNull { it.bookable() }
        val report = (_verificationState.value as? VerificationUiState.Verified)?.report

        if (currentCart.isEmpty() || total <= 0) {
            _bannerMessage.value = "Your cart is empty."
            return
        }
        val idError = identity.validationError()
        if (idError != null) {
            _bannerMessage.value = idError
            return
        }
        if (chosenSlot == null || !chosenSlot.bookable()) {
            _bannerMessage.value = "Please select an open break-time pickup slot."
            return
        }
        if (report == null) {
            _bannerMessage.value = "Please complete 7-layer payment evidence analysis first."
            return
        }

        _isSubmittingOrder.value = true
        store.saveCustomerIdentity(identity)
        val result = store.submitPrepaidOrder(
            identity = identity,
            department = _selectedDepartment.value,
            slot = chosenSlot,
            cart = currentCart,
            totalAmountInr = total,
            utrReference = _utrInput.value,
            report = report,
            paymentApp = _selectedPaymentApp.value,
        )
        _isSubmittingOrder.value = false
        result.onSuccess { order ->
            clearCart()
            _trackedOrder.value = order
            _bannerMessage.value = "Order placed! Token ${order.tokenCode} · PIN ${order.pickupPin}"
            onSuccess(order)
        }.onFailure { err ->
            _bannerMessage.value = err.message ?: "Failed to submit order."
        }
    }

    fun lookupOrderByToken(token: String, pin: String) {
        val match = store.findOrderByTokenAndPin(token, pin)
        _trackedOrder.value = match
        _bannerMessage.value = if (match != null) "Loaded tracking for ${match.tokenCode}."
        else "No order matched that token and 4-digit PIN."
    }

    fun clearTrackedOrder() {
        _trackedOrder.value = null
    }

    fun requestRefund(orderId: String, reason: String) {
        store.requestRefund(orderId, reason)
        _bannerMessage.value = "Refund request submitted."
    }

    fun rateOrder(orderId: String, rating: Int, note: String) {
        store.rateOrder(orderId, rating, note)
        _bannerMessage.value = "Thanks for rating your meal!"
    }

    // --- Admin & Kitchen Actions ---

    fun resetCatalogToDefault() {
        val count = store.resetCatalogToDefault()
        _bannerMessage.value = "Synced $count dishes (84 options) and break slots."
    }

    fun confirmMerchantPayment(orderId: String, refId: String, slotExpired: Boolean = false) {
        store.confirmMerchantPayment(orderId, refId, slotExpired)
            .onSuccess { updated ->
                _bannerMessage.value = if (slotExpired) {
                    "Late payment confirmed for ${updated.tokenCode}. Reschedule or refund review required."
                } else {
                    "Merchant settlement confirmed for ${updated.tokenCode}."
                }
            }
            .onFailure { err ->
                _bannerMessage.value = err.message ?: "Could not confirm settlement."
            }
    }

    fun requestEvidenceClarification(orderId: String, note: String) {
        store.requestEvidenceClarification(orderId, note)
        _bannerMessage.value = "Clarification requested from customer."
    }

    fun markEvidenceSuperseded(orderId: String, note: String) {
        store.markEvidenceSuperseded(orderId, note)
        _bannerMessage.value = "Previous payment evidence marked superseded."
    }

    fun rescheduleOrder(orderId: String, newSlot: BreakSlot) {
        store.rescheduleOrder(orderId, newSlot)
        _bannerMessage.value = "Order rescheduled to ${newSlot.windowText}."
    }

    fun updateOrderStatus(orderId: String, status: OrderStatus, reason: String = "") {
        store.updateOrderStatus(orderId, status, reason)
            .onSuccess {
                _bannerMessage.value = "Order updated to ${status.name}."
            }
            .onFailure { err ->
                _bannerMessage.value = err.message ?: "Order status change blocked."
            }
    }

    fun updateRefundState(orderId: String, state: RefundState, refundRef: String = "") {
        store.updateRefundState(orderId, state, refundRef)
        _bannerMessage.value = "Refund status updated to ${state.name}."
    }

    fun toggleDishAvailability(itemId: String, available: Boolean) {
        store.toggleDishAvailability(itemId, available)
    }

    fun deleteMenuItem(itemId: String) {
        store.deleteMenuItem(itemId)
        _bannerMessage.value = "Dish removed from menu."
    }

    fun saveMenuItem(
        id: String?,
        name: String,
        category: String,
        description: String,
        priceInr: Int,
        prepMinutes: Int,
        imageGroup: ImageGroup,
        jainAvailable: Boolean,
        bestseller: Boolean,
        available: Boolean,
    ) {
        store.saveMenuItem(id, name, category, description, priceInr, prepMinutes, imageGroup, jainAvailable, bestseller, available)
        _bannerMessage.value = if (id.isNullOrBlank()) "Added $name." else "Updated $name."
    }

    fun recordBatchPrepared(batchKey: String, addQty: Int, maxRequiredQty: Int) {
        store.recordBatchPrepared(batchKey, addQty, maxRequiredQty)
            .onSuccess { updated ->
                _bannerMessage.value = "Batch updated: $updated/$maxRequiredQty prepared."
            }
            .onFailure { err ->
                _bannerMessage.value = err.message ?: "Could not update batch."
            }
    }

    fun toggleSlotStatus(slotId: String, open: Boolean) {
        store.toggleSlotStatus(slotId, open)
    }

    fun setSlotStatus(slotId: String, status: SlotStatus) {
        store.setSlotStatus(slotId, status)
        _bannerMessage.value = "Pickup slot set to ${status.displayLabel}."
    }

    fun saveInventoryItem(id: String?, name: String, unit: String, currentStock: Double, lowStockThreshold: Double, supplier: String) {
        store.saveInventoryItem(id, name, unit, currentStock, lowStockThreshold, supplier)
        _bannerMessage.value = "Saved ingredient $name."
    }

    fun deleteInventoryItem(id: String) {
        store.deleteInventoryItem(id)
        _bannerMessage.value = "Ingredient removed."
    }

    fun addExpense(category: String, description: String, amountInr: Double) {
        store.addExpense(category, description, amountInr)
        _bannerMessage.value = "Expense recorded."
    }

    fun deleteExpense(id: String) {
        store.deleteExpense(id)
        _bannerMessage.value = "Expense removed."
    }

    fun saveMerchantSettings(
        canteenName: String,
        upiVpa: String,
        canteenOpen: Boolean,
        announcement: String,
        openingHours: String,
        slotDurationMinutes: Long = merchantSettings.value.slotDurationMinutes,
        configuredStations: Int = merchantSettings.value.configuredStations,
        activeStaffCount: Int = merchantSettings.value.activeStaffCount,
        prepThroughputPerHour: Int = merchantSettings.value.prepThroughputPerHour,
        morningAdvanceOrderingEnabled: Boolean = merchantSettings.value.morningAdvanceOrderingEnabled,
    ) {
        store.updateMerchantSettings(
            canteenName = canteenName,
            upiVpa = upiVpa,
            canteenOpen = canteenOpen,
            announcement = announcement,
            openingHours = openingHours,
            slotDurationMinutes = slotDurationMinutes,
            configuredStations = configuredStations,
            activeStaffCount = activeStaffCount,
            prepThroughputPerHour = prepThroughputPerHour,
            morningAdvanceOrderingEnabled = morningAdvanceOrderingEnabled,
        )
        _bannerMessage.value = "Canteen settings saved (Unlimited pre-orders active)."
    }

    // --- Centralized Backend Sync & Connectivity ---

    fun startConnectivityObserver(context: Context): () -> Unit =
        syncClient.observeNetworkConnectivity(context) { connected ->
            onConnectivityChanged(connected)
        }

    fun onConnectivityChanged(connected: Boolean) {
        _syncState.update { current ->
            val nextStatus = CentralSyncConfig.resolveStatus(
                apiBaseUrl = current.apiBaseUrl,
                isNetworkConnected = connected,
                lastSyncedAtMs = current.lastSyncedAtMs,
                nowMs = System.currentTimeMillis(),
            )
            val detail = when (nextStatus) {
                SyncStatus.NOT_CONFIGURED ->
                    "No production API URL configured. Data stays on this device only (Local Mode)."
                SyncStatus.OFFLINE ->
                    "Internet connection interrupted. Showing last local snapshot — reconnect before confirming payments or collections."
                SyncStatus.STALE ->
                    "Network online. Tap Check Backend Health to verify live PostgreSQL API sync."
                SyncStatus.SYNCED ->
                    "Last verified against centralized HTTPS backend."
                else -> current.detailMessage
            }
            current.copy(
                isNetworkConnected = connected,
                status = nextStatus,
                detailMessage = detail,
            )
        }
    }

    fun updateRemoteEndpoints(apiUrl: String, websiteUrl: String) {
        store.saveRemoteEndpoints(apiUrl, websiteUrl)
            .onSuccess { (cleanApi, cleanWeb) ->
                _syncState.update { current ->
                    val status = CentralSyncConfig.resolveStatus(
                        apiBaseUrl = cleanApi,
                        isNetworkConnected = current.isNetworkConnected,
                        lastSyncedAtMs = 0L,
                        nowMs = System.currentTimeMillis(),
                    )
                    current.copy(
                        apiBaseUrl = cleanApi,
                        publicWebsiteUrl = cleanWeb,
                        lastSyncedAtMs = 0L,
                        status = status,
                        detailMessage = if (cleanApi.isBlank()) {
                            "Cleared API URL. Running in Local Mode."
                        } else {
                            "Saved HTTPS endpoint. Tap Check Backend Health to verify live connection."
                        },
                    )
                }
                _bannerMessage.value = "Remote endpoint settings saved."
            }
            .onFailure { err ->
                _bannerMessage.value = err.message ?: "Invalid endpoint URL."
            }
    }

    fun checkBackendHealth() {
        val url = _syncState.value.apiBaseUrl
        if (url.isBlank()) {
            _syncState.update {
                it.copy(
                    status = SyncStatus.NOT_CONFIGURED,
                    detailMessage = "No production API URL configured. Running in Local Mode.",
                )
            }
            _bannerMessage.value = "Enter your deployed HTTPS API URL first."
            return
        }
        if (!_syncState.value.isNetworkConnected) {
            _syncState.update {
                it.copy(
                    status = SyncStatus.OFFLINE,
                    detailMessage = "Offline — cannot reach $url. Last local view preserved.",
                )
            }
            _bannerMessage.value = "Device offline. Reconnect to check backend."
            return
        }
        viewModelScope.launch {
            _syncState.update {
                it.copy(
                    status = SyncStatus.CONNECTING,
                    lastSyncError = "",
                    detailMessage = "Checking $url/api/health…",
                )
            }
            val result = syncClient.checkHealthDetails(url)
            result.onSuccess { report ->
                if (report.ok) {
                    _syncState.update {
                        it.copy(
                            status = SyncStatus.SYNCED,
                            lastSyncedAtMs = System.currentTimeMillis(),
                            apiStatus = report.apiStatus,
                            dbStatus = report.dbStatus,
                            authStatus = report.authStatus,
                            lastSyncError = "",
                            detailMessage = report.message,
                        )
                    }
                    _bannerMessage.value = "Live backend connected (DB: ${report.dbStatus})."
                } else {
                    _syncState.update {
                        it.copy(
                            status = if (report.dbStatus == "not_configured") SyncStatus.NOT_CONFIGURED else SyncStatus.ERROR,
                            apiStatus = report.apiStatus,
                            dbStatus = report.dbStatus,
                            authStatus = report.authStatus,
                            lastSyncError = report.message,
                            detailMessage = report.message,
                        )
                    }
                    _bannerMessage.value = report.message
                }
            }.onFailure { err ->
                val msg = err.message ?: "Backend unreachable. Changes remain local only."
                _syncState.update {
                    it.copy(
                        status = SyncStatus.ERROR,
                        apiStatus = "unreachable",
                        dbStatus = "unreachable",
                        lastSyncError = msg,
                        detailMessage = msg,
                    )
                }
                _bannerMessage.value = msg
            }
        }
    }
}
