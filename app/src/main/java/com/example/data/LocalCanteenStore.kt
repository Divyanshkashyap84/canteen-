package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Date
import java.util.UUID
import kotlin.random.Random

/**
 * Durable local-first persistence store for Smart Canteen enabling zero-login
 * customer ordering (Student / Faculty & Staff / Visitor) and salted SHA-256
 * username/password Admin Portal authentication with rate limiting.
 */
class LocalCanteenStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _customerIdentity = MutableStateFlow(loadCustomerIdentity())
    val customerIdentity: StateFlow<CustomerIdentity> = _customerIdentity.asStateFlow()

    private val _savedDishIds = MutableStateFlow(loadSavedDishIds())
    val savedDishIds: StateFlow<Set<String>> = _savedDishIds.asStateFlow()

    private val _selectedLanguage = MutableStateFlow(
        AppLanguage.fromCode(prefs.getString(KEY_LANGUAGE, AppLanguage.ENGLISH.code))
    )
    val selectedLanguage: StateFlow<AppLanguage> = _selectedLanguage.asStateFlow()

    private val _settings = MutableStateFlow(loadMerchantSettings())
    val settings: StateFlow<MerchantSettings> = _settings.asStateFlow()

    private val _menuItems = MutableStateFlow(loadMenuItems())
    val menuItems: StateFlow<List<MenuItem>> = _menuItems.asStateFlow()

    private val _breakSlots = MutableStateFlow(loadBreakSlots())
    val breakSlots: StateFlow<List<BreakSlot>> = _breakSlots.asStateFlow()

    private val _orders = MutableStateFlow(loadOrders())
    val orders: StateFlow<List<CanteenOrder>> = _orders.asStateFlow()

    private val slotLock = Any()

    private val _activeReservation = MutableStateFlow<SlotReservation?>(null)
    val activeReservation: StateFlow<SlotReservation?> = _activeReservation.asStateFlow()

    private val reservationList = mutableListOf<SlotReservation>()

    private val _auditLogs = MutableStateFlow(loadAuditLogs())
    val auditLogs: StateFlow<List<VerificationAudit>> = _auditLogs.asStateFlow()

    private val _batchPreparedCounts = MutableStateFlow(loadBatchPreparedCounts())
    val batchPreparedCounts: StateFlow<Map<String, Int>> = _batchPreparedCounts.asStateFlow()

    private val _inventory = MutableStateFlow(loadInventory())
    val inventory: StateFlow<List<InventoryIngredient>> = _inventory.asStateFlow()

    private val _expenses = MutableStateFlow(loadExpenses())
    val expenses: StateFlow<List<ExpenseEntry>> = _expenses.asStateFlow()

    init {
        ensureAdminCredentialsInitialized()
    }

    // --- Admin Credentials (Salted SHA-256 + Rate Limiting) ---

    private fun ensureAdminCredentialsInitialized() {
        if (!prefs.contains(KEY_ADMIN_PASS_HASH)) {
            val salt = generateSaltHex()
            val hash = sha256Hex("$salt:$DEFAULT_DEV_PASSWORD")
            prefs.edit()
                .putString(KEY_ADMIN_USERNAME, DEFAULT_ADMIN_USERNAME)
                .putString(KEY_ADMIN_PASS_SALT, salt)
                .putString(KEY_ADMIN_PASS_HASH, hash)
                .apply()
        }
    }

    fun getAdminUsername(): String =
        prefs.getString(KEY_ADMIN_USERNAME, DEFAULT_ADMIN_USERNAME) ?: DEFAULT_ADMIN_USERNAME

    fun isUsingDefaultDevPassword(): Boolean {
        val salt = prefs.getString(KEY_ADMIN_PASS_SALT, "").orEmpty()
        val storedHash = prefs.getString(KEY_ADMIN_PASS_HASH, "").orEmpty()
        if (salt.isEmpty() || storedHash.isEmpty()) return false
        return constantTimeEquals(storedHash, sha256Hex("$salt:$DEFAULT_DEV_PASSWORD"))
    }

    fun remainingLockoutSeconds(): Long {
        val until = prefs.getLong(KEY_ADMIN_LOCKOUT_UNTIL_MS, 0L)
        val remainingMs = until - System.currentTimeMillis()
        return if (remainingMs > 0L) ((remainingMs + 999L) / 1000L) else 0L
    }

    fun verifyStaffLogin(username: String, password: String): Result<StaffAccount> {
        val lockSeconds = remainingLockoutSeconds()
        if (lockSeconds > 0L) {
            return Result.failure(IllegalStateException("Too many failed attempts. Try again in ${lockSeconds}s."))
        }
        val expectedUser = getAdminUsername()
        val matchedStaff = StaffDirectory.resolveByUsername(username)
            ?: if (username.trim().equals(expectedUser, ignoreCase = false)) {
                StaffDirectory.defaultAccounts().first { it.role == CanteenRole.CANTEEN_OWNER }
            } else null

        val salt = prefs.getString(KEY_ADMIN_PASS_SALT, "").orEmpty()
        val storedHash = prefs.getString(KEY_ADMIN_PASS_HASH, "").orEmpty()
        val computedHash = sha256Hex("$salt:$password")

        val ok = matchedStaff != null &&
            salt.isNotEmpty() &&
            constantTimeEquals(storedHash, computedHash)

        if (ok) {
            prefs.edit()
                .putInt(KEY_ADMIN_FAIL_COUNT, 0)
                .putLong(KEY_ADMIN_LOCKOUT_UNTIL_MS, 0L)
                .apply()
            return Result.success(matchedStaff!!.copy(lastLoginAtMs = System.currentTimeMillis()))
        }
        return recordFailedLogin()
    }

    private fun recordFailedLogin(): Result<StaffAccount> {
        val next = prefs.getInt(KEY_ADMIN_FAIL_COUNT, 0) + 1
        return if (next >= MAX_FAILED_ATTEMPTS) {
            prefs.edit()
                .putInt(KEY_ADMIN_FAIL_COUNT, 0)
                .putLong(KEY_ADMIN_LOCKOUT_UNTIL_MS, System.currentTimeMillis() + LOCKOUT_DURATION_MS)
                .apply()
            Result.failure(IllegalStateException("Account locked for 60 seconds due to multiple failed attempts."))
        } else {
            prefs.edit().putInt(KEY_ADMIN_FAIL_COUNT, next).apply()
            val left = MAX_FAILED_ATTEMPTS - next
            Result.failure(IllegalArgumentException("Invalid staff username or password. $left attempts remaining."))
        }
    }

    fun verifyAdminLogin(username: String, password: String): Result<Unit> {
        val lockSeconds = remainingLockoutSeconds()
        if (lockSeconds > 0L) {
            return Result.failure(IllegalStateException("Too many failed attempts. Try again in ${lockSeconds}s."))
        }
        val expectedUser = getAdminUsername()
        val salt = prefs.getString(KEY_ADMIN_PASS_SALT, "").orEmpty()
        val storedHash = prefs.getString(KEY_ADMIN_PASS_HASH, "").orEmpty()
        val computedHash = sha256Hex("$salt:$password")

        val ok = username.trim().equals(expectedUser, ignoreCase = false) &&
            salt.isNotEmpty() &&
            constantTimeEquals(storedHash, computedHash)

        if (ok) {
            prefs.edit()
                .putInt(KEY_ADMIN_FAIL_COUNT, 0)
                .putLong(KEY_ADMIN_LOCKOUT_UNTIL_MS, 0L)
                .apply()
            return Result.success(Unit)
        }

        val fails = prefs.getInt(KEY_ADMIN_FAIL_COUNT, 0) + 1
        val editor = prefs.edit()
        if (fails >= MAX_FAILED_ATTEMPTS) {
            editor.putInt(KEY_ADMIN_FAIL_COUNT, 0)
            editor.putLong(KEY_ADMIN_LOCKOUT_UNTIL_MS, System.currentTimeMillis() + LOCKOUT_DURATION_MS)
            editor.apply()
            return Result.failure(IllegalStateException("Account locked for 60 seconds due to multiple failed attempts."))
        } else {
            editor.putInt(KEY_ADMIN_FAIL_COUNT, fails).apply()
            val left = MAX_FAILED_ATTEMPTS - fails
            return Result.failure(IllegalArgumentException("Invalid username or password. $left attempts remaining."))
        }
    }

    fun changeAdminPassword(currentPassword: String, newPassword: String): Result<Unit> {
        val salt = prefs.getString(KEY_ADMIN_PASS_SALT, "").orEmpty()
        val storedHash = prefs.getString(KEY_ADMIN_PASS_HASH, "").orEmpty()
        if (!constantTimeEquals(storedHash, sha256Hex("$salt:$currentPassword"))) {
            return Result.failure(IllegalArgumentException("Current password is incorrect."))
        }
        if (newPassword.length < 6) {
            return Result.failure(IllegalArgumentException("New password must be at least 6 characters."))
        }
        val newSalt = generateSaltHex()
        val newHash = sha256Hex("$newSalt:$newPassword")
        prefs.edit()
            .putString(KEY_ADMIN_PASS_SALT, newSalt)
            .putString(KEY_ADMIN_PASS_HASH, newHash)
            .apply()
        return Result.success(Unit)
    }

    // --- Customer Identity & Favorites ---

    fun saveCustomerIdentity(identity: CustomerIdentity) {
        val json = JSONObject().apply {
            put("customerType", identity.customerType.name)
            put("fullName", identity.fullName.trim().take(80))
            put("mobileNumber", identity.mobileNumber.filter(Char::isDigit).take(12))
            put("email", identity.email.trim().take(160))
            put("enrollmentNo", identity.enrollmentNo.trim().take(40))
            put("studentIdNo", identity.studentIdNo.trim().take(40))
            put("course", identity.course.trim().take(60))
            put("semester", identity.semester.trim().take(10))
        }
        prefs.edit().putString(KEY_CUSTOMER_IDENTITY, json.toString()).apply()
        _customerIdentity.value = identity.copy(
            fullName = identity.fullName.trim().take(80),
            mobileNumber = identity.mobileNumber.filter(Char::isDigit).take(12),
            email = identity.email.trim().take(160),
            enrollmentNo = identity.enrollmentNo.trim().take(40),
            studentIdNo = identity.studentIdNo.trim().take(40),
            course = identity.course.trim().take(60),
            semester = identity.semester.trim().take(10),
        )
    }

    fun toggleSavedDish(dishId: String) {
        val updated = _savedDishIds.value.toMutableSet().apply {
            if (dishId in this) remove(dishId) else add(dishId)
        }
        val arr = JSONArray()
        updated.take(84).forEach { arr.put(it) }
        prefs.edit().putString(KEY_SAVED_DISHES, arr.toString()).apply()
        _savedDishIds.value = updated
    }

    fun setLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE, language.code).apply()
        _selectedLanguage.value = language
    }

    // --- Duplicate Protection (UTR & Receipt Image SHA-256) ---

    fun checkReceiptDuplicates(normalizedUtr: String, imageSha256: String): Pair<Boolean, Boolean> {
        val utrSet = loadStringSet(KEY_USED_UTRS)
        val hashSet = loadStringSet(KEY_USED_HASHES)
        val cleanUtr = normalizedUtr.trim().uppercase()
        val dupUtr = cleanUtr.isNotBlank() && cleanUtr in utrSet
        val dupHash = imageSha256.isNotBlank() && imageSha256 in hashSet
        return dupUtr to dupHash
    }

    fun checkSimilarPerceptualHash(candidateDHash: String, maxHamming: Int = 6): Boolean {
        if (candidateDHash.length != 16) return false
        return loadStringSet(KEY_USED_PHASHES).any { existing ->
            PaymentDecisionEngine.perceptualHammingDistance(existing, candidateDHash) <= maxHamming
        }
    }

    fun getOrCreateGuestSessionId(): String {
        val existing = prefs.getString(KEY_GUEST_SESSION_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val created = "gs_${UUID.randomUUID().toString().replace("-", "")}"
        prefs.edit().putString(KEY_GUEST_SESSION_ID, created).apply()
        return created
    }

    /**
     * Unlimited Pre-Order Checkout Session Hold:
     * NEVER rejects based on order count — accepts unlimited orders on any OPEN slot.
     * Tracks checkout session expiration for incomplete payment attempts only.
     */
    fun reserveSlotAtomic(
        slotId: String,
        sessionId: String = getOrCreateGuestSessionId(),
        nowMs: Long = System.currentTimeMillis(),
    ): Result<SlotReservation> = synchronized(slotLock) {
        releaseExpiredReservationsLocked(nowMs)

        val existingSame = reservationList.firstOrNull {
            it.active && it.sessionId == sessionId && it.slotId == slotId && !it.isExpired(nowMs)
        }
        if (existingSame != null) {
            _activeReservation.value = existingSame
            return Result.success(existingSame)
        }

        val previous = reservationList.firstOrNull { it.active && it.sessionId == sessionId }
        if (previous != null) {
            releaseSingleReservationLocked(previous)
        }

        val target = _breakSlots.value.firstOrNull { it.id == slotId }
            ?: return Result.failure(IllegalArgumentException("Pickup slot not found."))
        if (!target.bookable()) {
            return Result.failure(IllegalStateException("Selected pickup slot is ${target.parsedStatus().displayLabel.lowercase()}."))
        }

        val holdMinutes = _settings.value.reservationExpiryMinutes.coerceIn(1L, 60L)
        val reservation = SlotReservation(
            reservationId = "cs_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            slotId = slotId,
            sessionId = sessionId,
            createdAtMs = nowMs,
            expiresAtMs = nowMs + (holdMinutes * 60_000L),
            active = true,
        )
        reservationList.add(reservation)
        _activeReservation.value = reservation
        return Result.success(reservation)
    }

    fun releaseExpiredReservations(nowMs: Long = System.currentTimeMillis()): Int = synchronized(slotLock) {
        releaseExpiredReservationsLocked(nowMs)
    }

    private fun releaseExpiredReservationsLocked(nowMs: Long): Int {
        val expired = reservationList.filter { it.active && it.isExpired(nowMs) }
        if (expired.isEmpty()) return 0
        expired.forEach { releaseSingleReservationLocked(it) }
        if (_activeReservation.value?.let { it.isExpired(nowMs) } == true) {
            _activeReservation.value = null
        }
        return expired.size
    }

    private fun releaseSingleReservationLocked(res: SlotReservation) {
        val idx = reservationList.indexOfFirst { it.reservationId == res.reservationId }
        if (idx >= 0) reservationList[idx] = reservationList[idx].copy(active = false)
    }

    private fun recordFingerprint(key: String, value: String) {
        if (value.isBlank()) return
        val updated = loadStringSet(key).toMutableSet()
        updated.add(value)
        prefs.edit().putStringSet(key, updated).apply()
    }

    // --- Orders ---

    fun submitPrepaidOrder(
        identity: CustomerIdentity,
        department: String,
        slot: BreakSlot,
        cart: List<CartEntry>,
        totalAmountInr: Int,
        utrReference: String,
        report: PaymentVerificationReport,
        paymentApp: PaymentApp = PaymentApp.GPAY,
        sessionId: String = getOrCreateGuestSessionId(),
        nowMs: Long = System.currentTimeMillis(),
    ): Result<CanteenOrder> = synchronized(slotLock) {
        if (cart.isEmpty()) return Result.failure(IllegalArgumentException("Cart is empty."))

        // Authoritative integer-paise price validation against canonical catalog
        val priceCheck = PaymentDecisionEngine.validateAndCalculateCartPaise(
            cart = cart,
            canonicalCatalog = _menuItems.value,
            claimedTotalPaise = totalAmountInr.toLong() * 100L,
        )
        if (!priceCheck.isValid) {
            return Result.failure(
                IllegalArgumentException("Price or item validation failed: ${priceCheck.mismatches.joinToString(", ")}")
            )
        }

        releaseExpiredReservationsLocked(nowMs)

        // Unlimited Pre-Order Edition: close checkout session if present; NEVER cap by order count.
        val activeRes = reservationList.firstOrNull {
            it.active && it.sessionId == sessionId && it.slotId == slot.id && !it.isExpired(nowMs)
        }
        if (activeRes != null) {
            val idx = reservationList.indexOfFirst { it.reservationId == activeRes.reservationId }
            if (idx >= 0) reservationList[idx] = reservationList[idx].copy(active = false)
            _activeReservation.value = null
        }
        val freshSlot = _breakSlots.value.firstOrNull { it.id == slot.id }
            ?: return Result.failure(IllegalArgumentException("Pickup slot not found."))
        if (!freshSlot.bookable()) {
            return Result.failure(IllegalStateException("Selected pickup slot is ${freshSlot.parsedStatus().displayLabel.lowercase()}."))
        }
        val slotExpired = false

        val orderId = UUID.randomUUID().toString()
        val tokenCode = "SC-${Random.nextInt(1000, 9999)}"
        val pickupPin = Random.nextInt(1000, 9999).toString()
        val trackingSecret = UUID.randomUUID().toString().replace("-", "").take(16)
        val trackingLink = "https://smartcanteen.app/track/$tokenCode?key=$trackingSecret"

        val safePaymentState = if (report.overallState == PaymentState.SUSPICIOUS) {
            PaymentState.SUSPICIOUS.name
        } else {
            // Non-negotiable rule: NEVER auto-confirm solely from a screenshot or score
            PaymentState.UNVERIFIED.name
        }

        val cleanUtr = utrReference.trim().uppercase().replace(" ", "")
            .ifEmpty { report.extractedUtr }

        val reasonJson = org.json.JSONArray(report.reasonCodes).toString()
        val now = Timestamp(Date(nowMs))
        val order = CanteenOrder(
            id = orderId,
            userId = "guest_${identity.customerType.name.lowercase()}",
            sessionId = sessionId,
            studentName = identity.fullName.trim().take(80),
            customerType = identity.customerType.name,
            mobileNumber = identity.mobileNumber.filter(Char::isDigit).take(12),
            emailAddress = identity.email.trim().take(160),
            enrollmentNo = if (identity.customerType == CustomerType.STUDENT) identity.enrollmentNo.trim().take(40) else "",
            studentIdNo = if (identity.customerType == CustomerType.STUDENT) identity.studentIdNo.trim().take(40) else "",
            course = if (identity.customerType == CustomerType.STUDENT) identity.course.trim().take(60) else "",
            semester = if (identity.customerType == CustomerType.STUDENT) identity.semester.trim().take(10) else "",
            department = department.trim().ifEmpty { identity.course.ifBlank { "General" } }.take(60),
            slotId = slot.id,
            slotLabel = "${slot.label} (${slot.windowText})".take(80),
            itemsSummary = cart.joinToString(", ") { it.compactOrderLabel() }.take(1200),
            itemCount = cart.sumOf { it.quantity }.toLong().coerceIn(1L, 100L),
            totalAmountInr = priceCheck.authoritativeTotalInr.toLong(),
            totalAmountPaise = priceCheck.authoritativeTotalPaise,
            paymentMethod = PaymentMethod.PAYTM_UPI.name,
            paymentApp = paymentApp.name,
            utrReference = cleanUtr.take(64),
            receiptHash = report.imageSha256.take(128),
            perceptualHash = report.perceptualHash.take(32),
            receiptMetaSummary = report.imageMetaSummary.take(300),
            metadataStatus = report.metadataStatus,
            aiExtractedAmount = report.extractedAmountInr.toLong().coerceIn(0L, 100000L),
            aiExtractedUtr = report.extractedUtr.take(64),
            aiExtractedRecipient = report.extractedRecipient.take(120),
            aiExtractedTime = report.extractedTime.take(80),
            aiExtractedStatus = report.extractedStatus.take(60),
            layerReceiptScore = report.receiptScore.toLong().coerceIn(0L, 100L),
            evidenceConsistencyScore = report.evidenceConsistencyScore.toLong().coerceIn(0L, 100L),
            layerImageRisk = report.imageRiskLevel.take(40),
            layerDuplicateFlag = report.duplicateDetected,
            similarImageDetected = report.similarImageDetected,
            layerReconciled = report.fullyReconciled,
            merchantConfirmed = false,
            merchantRefId = "",
            checkoutState = CheckoutState.COMPLETED.name,
            evidenceState = report.evidenceState.name,
            paymentState = safePaymentState,
            decisionCode = report.decision.name,
            reasonCodesJson = reasonJson,
            verificationNotes = report.notes.take(600),
            analysisVersion = report.analysisVersion,
            slotExpiredAtConfirmation = slotExpired,
            orderStatus = OrderStatus.SUBMITTED.name,
            tokenCode = tokenCode,
            pickupPin = pickupPin,
            trackingLink = trackingLink,
            refundState = RefundState.NONE.name,
            createdAt = now,
            updatedAt = now,
        )

        val updatedOrders = listOf(order) + _orders.value
        persistOrders(updatedOrders)

        if (cleanUtr.isNotBlank() && !report.duplicateUtrFound) {
            recordFingerprint(KEY_USED_UTRS, cleanUtr)
        }
        if (report.imageSha256.isNotBlank() && !report.duplicateHashFound) {
            recordFingerprint(KEY_USED_HASHES, report.imageSha256)
        }
        if (report.perceptualHash.length == 16 && !report.similarImageDetected) {
            recordFingerprint(KEY_USED_PHASHES, report.perceptualHash)
        }

        appendAudit(
            orderId = orderId,
            submittedBy = identity.customerType.displayLabel,
            paymentState = safePaymentState,
            summary = "7-layer evidence $tokenCode (₹${priceCheck.authoritativeTotalInr}, score=${report.evidenceConsistencyScore}/100, decision=${report.decision.name})",
        )

        return Result.success(order)
    }

    fun findOrderByTokenAndPin(token: String, pin: String): CanteenOrder? {
        val cleanToken = token.trim().uppercase()
        val cleanPin = pin.trim()
        return _orders.value.firstOrNull {
            it.tokenCode.equals(cleanToken, ignoreCase = true) && it.pickupPin == cleanPin
        }
    }

    fun requestRefund(orderId: String, reason: String) {
        updateOrder(orderId) { order ->
            order.copy(
                refundState = RefundState.REQUESTED.name,
                refundReason = reason.trim().ifEmpty { "Requested by customer" }.take(240),
                updatedAt = Timestamp(Date()),
            )
        }
        appendAudit(orderId, "Customer", PaymentState.UNVERIFIED.name, "Refund requested: ${reason.take(100)}")
    }

    fun rateOrder(orderId: String, rating: Int, note: String) {
        updateOrder(orderId) { order ->
            order.copy(
                rating = rating.coerceIn(1, 5).toLong(),
                ratingNote = note.trim().take(240),
                updatedAt = Timestamp(Date()),
            )
        }
    }

    /**
     * Layer 7 confirmation — ONLY authorized path to mark PaymentState.CONFIRMED.
     * If reservation/slot expired before confirmation, routes to RESCHEDULE_REQUIRED.
     */
    fun confirmMerchantPayment(orderId: String, merchantRefId: String, slotExpired: Boolean = false): Result<CanteenOrder> {
        val target = _orders.value.firstOrNull { it.id == orderId }
            ?: return Result.failure(IllegalArgumentException("Order not found."))
        val cleanRef = merchantRefId.trim().ifEmpty { "MERCHANT-RECON-OK" }.take(80)
        val decision = if (slotExpired) PaymentDecision.RESCHEDULE_OR_REFUND_REVIEW else PaymentDecision.VERIFIED_PAYMENT
        val nextStatus = if (slotExpired) OrderStatus.RESCHEDULE_REQUIRED else target.parsedOrderStatus()
        val updated = target.copy(
            merchantConfirmed = true,
            merchantRefId = cleanRef,
            paymentState = PaymentState.CONFIRMED.name,
            decisionCode = decision.name,
            slotExpiredAtConfirmation = slotExpired,
            orderStatus = nextStatus.name,
            verificationNotes = if (slotExpired) {
                "Confirmed after slot expiry ($cleanRef). Reschedule or refund review required."
            } else {
                "Independently confirmed via authorized merchant reconciliation ($cleanRef)."
            },
            updatedAt = Timestamp(Date()),
        )
        persistOrders(_orders.value.map { if (it.id == orderId) updated else it })
        appendAudit(orderId, "Admin", PaymentState.CONFIRMED.name, "Layer-7 reconciliation: $cleanRef (late=$slotExpired)")
        return Result.success(updated)
    }

    fun requestEvidenceClarification(orderId: String, note: String) {
        updateOrder(orderId) { order ->
            order.copy(
                evidenceState = EvidenceState.MANUAL_REVIEW_REQUIRED.name,
                decisionCode = PaymentDecision.CLARIFICATION_REQUIRED.name,
                reviewNotes = note.trim().ifEmpty { "Please submit a clearer UPI screenshot with visible reference ID." }.take(300),
                updatedAt = Timestamp(Date()),
            )
        }
        appendAudit(orderId, "Admin", PaymentState.UNVERIFIED.name, "Clarification requested: ${note.take(120)}")
    }

    fun markEvidenceSuperseded(orderId: String, note: String) {
        updateOrder(orderId) { order ->
            order.copy(
                evidenceState = EvidenceState.SUPERSEDED.name,
                reviewNotes = note.trim().ifEmpty { "Previous evidence marked superseded by admin." }.take(300),
                updatedAt = Timestamp(Date()),
            )
        }
        appendAudit(orderId, "Admin", PaymentState.UNVERIFIED.name, "Evidence marked superseded: ${note.take(120)}")
    }

    fun rescheduleOrder(orderId: String, newSlot: BreakSlot) {
        updateOrder(orderId) { order ->
            order.copy(
                slotId = newSlot.id,
                slotLabel = "${newSlot.label} (${newSlot.windowText})",
                slotExpiredAtConfirmation = false,
                orderStatus = OrderStatus.ACCEPTED.name,
                decisionCode = PaymentDecision.VERIFIED_PAYMENT.name,
                reviewNotes = "Rescheduled to ${newSlot.windowText}.",
                updatedAt = Timestamp(Date()),
            )
        }
        appendAudit(orderId, "Admin", PaymentState.CONFIRMED.name, "Rescheduled to ${newSlot.label}")
    }

    /**
     * Strict Kitchen Queue Gate & Token Reuse Prevention:
     * - Unverified orders CANNOT transition to ACCEPTED/PREPARING/READY/COLLECTED.
     * - COLLECTED orders CANNOT be collected/reused again.
     */
    fun updateOrderStatus(orderId: String, status: OrderStatus, reason: String = ""): Result<Unit> {
        val target = _orders.value.firstOrNull { it.id == orderId }
            ?: return Result.failure(IllegalArgumentException("Order not found."))
        val current = target.parsedOrderStatus()
        if (current == OrderStatus.COLLECTED) {
            return Result.failure(IllegalStateException("Pickup token ${target.tokenCode} was already collected and cannot be reused."))
        }
        val requiresConfirmedPayment = status in listOf(
            OrderStatus.ACCEPTED,
            OrderStatus.PREPARING,
            OrderStatus.PARTIALLY_PREPARED,
            OrderStatus.READY,
            OrderStatus.DELAYED,
            OrderStatus.COLLECTED,
        )
        if (requiresConfirmedPayment && (!target.merchantConfirmed || target.parsedPaymentState() != PaymentState.CONFIRMED)) {
            return Result.failure(
                IllegalStateException("Order ${target.tokenCode} cannot enter kitchen prep before independent payment confirmation.")
            )
        }
        val nowMs = System.currentTimeMillis()
        updateOrder(orderId) { order ->
            order.copy(
                orderStatus = status.name,
                rejectionReason = if (status == OrderStatus.REJECTED) reason.trim().ifEmpty { "Item unavailable" }.take(240) else order.rejectionReason,
                collectedAtMs = if (status == OrderStatus.COLLECTED) nowMs else order.collectedAtMs,
                collectedByStaff = if (status == OrderStatus.COLLECTED) getAdminUsername() else order.collectedByStaff,
                updatedAt = Timestamp(Date(nowMs)),
            )
        }
        appendAudit(orderId, getAdminUsername(), target.paymentState, "Order status updated to ${status.name}")
        return Result.success(Unit)
    }

    /**
     * Records partial or complete bulk batch preparation without double-counting beyond total required quantity.
     */
    fun recordBatchPrepared(batchKey: String, addQty: Int, maxRequiredQty: Int): Result<Int> {
        if (addQty <= 0) return Result.failure(IllegalArgumentException("Prepared quantity must be positive."))
        val current = _batchPreparedCounts.value[batchKey] ?: 0
        if (current >= maxRequiredQty) {
            return Result.failure(IllegalStateException("Batch is already fully prepared."))
        }
        val updatedQty = (current + addQty).coerceAtMost(maxRequiredQty)
        val next = _batchPreparedCounts.value.toMutableMap()
        next[batchKey] = updatedQty
        persistBatchPreparedCounts(next)
        return Result.success(updatedQty)
    }

    fun updateRefundState(orderId: String, state: RefundState, ref: String = "") {
        updateOrder(orderId) { order ->
            order.copy(
                refundState = state.name,
                refundReference = ref.trim().take(80),
                updatedAt = Timestamp(Date()),
            )
        }
        appendAudit(orderId, "Admin", PaymentState.CONFIRMED.name, "Refund updated to ${state.name} ($ref)")
    }

    // --- Menu, Break Slots & Settings ---

    fun toggleDishAvailability(itemId: String, available: Boolean) {
        val targetName = _menuItems.value.firstOrNull { it.id == itemId }?.name ?: itemId
        val list = _menuItems.value.map { if (it.id == itemId) it.copy(available = available) else it }
        persistMenuItems(list)
        appendAudit(
            orderId = itemId,
            submittedBy = getAdminUsername(),
            paymentState = "MENU_UPDATE",
            summary = "Dish \"$targetName\" marked ${if (available) "Available" else "Sold Out"}.",
        )
    }

    fun deleteMenuItem(itemId: String) {
        val targetName = _menuItems.value.firstOrNull { it.id == itemId }?.name ?: itemId
        val list = _menuItems.value.filterNot { it.id == itemId }
        persistMenuItems(list)
        appendAudit(
            orderId = itemId,
            submittedBy = getAdminUsername(),
            paymentState = "MENU_DELETE",
            summary = "Removed dish \"$targetName\" from catalog.",
        )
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
        val current = _menuItems.value.toMutableList()
        val item = MenuItem(
            id = id?.takeIf { it.isNotBlank() } ?: "dish_${UUID.randomUUID().toString().take(8)}",
            name = name.trim().take(80),
            category = category.trim().take(40),
            description = description.trim().take(240),
            priceInr = priceInr.coerceIn(1, 5000).toLong(),
            prepMinutes = prepMinutes.coerceIn(1, 120).toLong(),
            imageGroup = imageGroup.name,
            variantsJson = "",
            vegetarian = true,
            jainAvailable = jainAvailable,
            bestseller = bestseller,
            available = available,
        )
        val idx = current.indexOfFirst { it.id == item.id }
        val prevPrice = if (idx >= 0) current[idx].priceInr else null
        if (idx >= 0) current[idx] = item.copy(variantsJson = current[idx].variantsJson) else current.add(0, item)
        persistMenuItems(current)
        val summary = if (prevPrice != null) {
            "Updated \"${item.name}\" (₹$prevPrice → ₹${item.priceInr}, ${if (item.available) "Available" else "Sold Out"})."
        } else {
            "Added new dish \"${item.name}\" at ₹${item.priceInr}."
        }
        appendAudit(item.id, getAdminUsername(), "MENU_UPDATE", summary)
    }

    fun resetCatalogToDefault(): Int {
        val defaults = defaultSeedDishes()
        persistMenuItems(defaults)
        persistBreakSlots(defaultSeedSlots())
        return defaults.size
    }

    fun toggleSlotStatus(slotId: String, open: Boolean) {
        setSlotStatus(slotId, if (open) SlotStatus.OPEN else SlotStatus.MANUALLY_PAUSED)
    }

    fun setSlotStatus(slotId: String, status: SlotStatus) {
        val slotLabel = _breakSlots.value.firstOrNull { it.id == slotId }?.label ?: slotId
        val updated = _breakSlots.value.map {
            if (it.id == slotId) it.copy(slotStatus = status.name) else it
        }
        persistBreakSlots(updated)
        appendAudit(
            orderId = slotId,
            submittedBy = getAdminUsername(),
            paymentState = "SLOT_UPDATE",
            summary = "Pickup slot \"$slotLabel\" set to ${status.displayLabel}.",
        )
    }

    fun getRemoteApiBaseUrl(): String = prefs.getString(KEY_REMOTE_API_URL, "").orEmpty()

    fun getPublicWebsiteUrl(): String = prefs.getString(KEY_PUBLIC_WEBSITE_URL, "").orEmpty()

    fun saveRemoteEndpoints(apiUrl: String, websiteUrl: String): Result<Pair<String, String>> {
        val cleanApi = if (apiUrl.isBlank()) "" else CentralSyncConfig.validateProductionApiUrl(apiUrl)
            .getOrElse { return Result.failure(it) }
        val cleanWeb = if (websiteUrl.isBlank()) "" else CentralSyncConfig.validatePublicWebsiteUrl(websiteUrl)
            .getOrElse { return Result.failure(it) }
        prefs.edit()
            .putString(KEY_REMOTE_API_URL, cleanApi)
            .putString(KEY_PUBLIC_WEBSITE_URL, cleanWeb)
            .apply()
        appendAudit(
            orderId = "settings",
            submittedBy = getAdminUsername(),
            paymentState = "SYNC_CONFIG",
            summary = "Updated remote endpoints (API=${cleanApi.ifBlank { "not set" }}, Web=${cleanWeb.ifBlank { "not set" }}).",
        )
        return Result.success(cleanApi to cleanWeb)
    }

    fun saveInventoryItem(id: String?, name: String, unit: String, currentStock: Double, lowStockThreshold: Double, supplier: String) {
        val item = InventoryIngredient(
            id = id?.takeIf { it.isNotBlank() } ?: "ing_${UUID.randomUUID().toString().take(8)}",
            name = name.trim().take(80),
            unit = unit.trim().ifEmpty { "kg" }.take(20),
            currentStock = currentStock.coerceAtLeast(0.0),
            lowStockThreshold = lowStockThreshold.coerceAtLeast(0.0),
            supplier = supplier.trim().take(80),
        )
        val current = _inventory.value.toMutableList()
        val idx = current.indexOfFirst { it.id == item.id }
        if (idx >= 0) current[idx] = item else current.add(0, item)
        persistInventory(current)
    }

    fun deleteInventoryItem(id: String) {
        persistInventory(_inventory.value.filterNot { it.id == id })
    }

    fun addExpense(category: String, description: String, amountInr: Double) {
        val paise = Math.round(amountInr.coerceAtLeast(0.0) * 100.0)
        val entry = ExpenseEntry(
            id = "exp_${UUID.randomUUID().toString().take(8)}",
            category = category.trim().ifEmpty { "Operational" }.take(40),
            description = description.trim().take(160),
            amountPaise = paise,
            recordedAtMs = System.currentTimeMillis(),
        )
        persistExpenses(listOf(entry) + _expenses.value)
    }

    fun deleteExpense(id: String) {
        persistExpenses(_expenses.value.filterNot { it.id == id })
    }

    fun updateMerchantSettings(
        canteenName: String,
        upiVpa: String,
        canteenOpen: Boolean,
        announcement: String,
        openingHours: String,
        slotDurationMinutes: Long = _settings.value.slotDurationMinutes,
        configuredStations: Int = _settings.value.configuredStations,
        activeStaffCount: Int = _settings.value.activeStaffCount,
        prepThroughputPerHour: Int = _settings.value.prepThroughputPerHour,
        morningAdvanceOrderingEnabled: Boolean = _settings.value.morningAdvanceOrderingEnabled,
    ) {
        val next = MerchantSettings(
            id = "default",
            canteenName = canteenName.trim().ifEmpty { "Smart Canteen" }.take(80),
            upiVpa = upiVpa.trim().ifEmpty { "susmartcanteen@paytm" }.take(100),
            canteenOpen = canteenOpen,
            announcement = announcement.trim().take(240),
            openingHours = openingHours.trim().ifEmpty { "08:00 AM – 05:00 PM" }.take(80),
            slotDurationMinutes = slotDurationMinutes.coerceIn(5L, 120L),
            reservationExpiryMinutes = _settings.value.reservationExpiryMinutes,
            morningAdvanceOrderingEnabled = morningAdvanceOrderingEnabled,
            configuredStations = configuredStations.coerceIn(1, 20),
            activeStaffCount = activeStaffCount.coerceIn(1, 50),
            prepThroughputPerHour = prepThroughputPerHour.coerceIn(0, 5000),
            updatedAt = Timestamp(Date()),
        )
        val json = JSONObject().apply {
            put("canteenName", next.canteenName)
            put("upiVpa", next.upiVpa)
            put("canteenOpen", next.canteenOpen)
            put("announcement", next.announcement)
            put("openingHours", next.openingHours)
            put("slotDurationMinutes", next.slotDurationMinutes)
            put("reservationExpiryMinutes", next.reservationExpiryMinutes)
            put("morningAdvanceOrderingEnabled", next.morningAdvanceOrderingEnabled)
            put("configuredStations", next.configuredStations)
            put("activeStaffCount", next.activeStaffCount)
            put("prepThroughputPerHour", next.prepThroughputPerHour)
        }
        prefs.edit().putString(KEY_SETTINGS, json.toString()).apply()
        _settings.value = next
    }

    // --- Internal JSON Persistence Helpers ---

    private fun updateOrder(orderId: String, transform: (CanteenOrder) -> CanteenOrder) {
        val updated = _orders.value.map { if (it.id == orderId) transform(it) else it }
        persistOrders(updated)
    }

    private fun appendAudit(orderId: String, submittedBy: String, paymentState: String, summary: String) {
        val entry = VerificationAudit(
            id = UUID.randomUUID().toString(),
            orderId = orderId,
            submittedBy = submittedBy,
            paymentState = paymentState,
            summary = summary.take(500),
            createdAt = Timestamp(Date()),
        )
        val list = (listOf(entry) + _auditLogs.value).take(50)
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject().apply {
                    put("id", it.id)
                    put("orderId", it.orderId)
                    put("submittedBy", it.submittedBy)
                    put("paymentState", it.paymentState)
                    put("summary", it.summary)
                    put("createdAtSec", it.createdAt?.seconds ?: 0L)
                }
            )
        }
        prefs.edit().putString(KEY_AUDIT_LOGS, arr.toString()).apply()
        _auditLogs.value = list
    }

    private fun loadStringSet(key: String): Set<String> =
        prefs.getStringSet(key, emptySet())?.toSet().orEmpty()

    private fun loadCustomerIdentity(): CustomerIdentity {
        val raw = prefs.getString(KEY_CUSTOMER_IDENTITY, null) ?: return CustomerIdentity()
        return runCatching {
            val o = JSONObject(raw)
            CustomerIdentity(
                customerType = enumValues<CustomerType>().firstOrNull { it.name == o.optString("customerType") } ?: CustomerType.STUDENT,
                fullName = o.optString("fullName"),
                mobileNumber = o.optString("mobileNumber"),
                email = o.optString("email"),
                enrollmentNo = o.optString("enrollmentNo"),
                studentIdNo = o.optString("studentIdNo"),
                course = o.optString("course", "Computer Engineering"),
                semester = o.optString("semester"),
            )
        }.getOrDefault(CustomerIdentity())
    }

    private fun loadSavedDishIds(): Set<String> {
        val raw = prefs.getString(KEY_SAVED_DISHES, null) ?: return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) add(arr.getString(i))
            }
        }.getOrDefault(emptySet())
    }

    private fun loadMerchantSettings(): MerchantSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return MerchantSettings()
        return runCatching {
            val o = JSONObject(raw)
            MerchantSettings(
                id = "default",
                canteenName = o.optString("canteenName", "Smart Canteen"),
                upiVpa = o.optString("upiVpa", "susmartcanteen@paytm"),
                canteenOpen = o.optBoolean("canteenOpen", true),
                announcement = o.optString("announcement", "Order before your lecture ends. Unlimited advance pre-orders open."),
                openingHours = o.optString("openingHours", "08:00 AM – 05:00 PM"),
                slotDurationMinutes = o.optLong("slotDurationMinutes", 15L),
                reservationExpiryMinutes = o.optLong("reservationExpiryMinutes", 10L),
                morningAdvanceOrderingEnabled = o.optBoolean("morningAdvanceOrderingEnabled", true),
                configuredStations = o.optInt("configuredStations", 2),
                activeStaffCount = o.optInt("activeStaffCount", 3),
                prepThroughputPerHour = o.optInt("prepThroughputPerHour", 0),
            )
        }.getOrDefault(MerchantSettings())
    }

    private fun defaultSeedDishes(): List<MenuItem> = MenuSeedCatalog.DISHES.map { d ->
        MenuItem(
            id = d.id,
            name = d.name,
            category = d.category,
            description = d.description,
            priceInr = d.priceInr.toLong(),
            prepMinutes = d.prepMinutes.toLong(),
            imageGroup = d.imageGroup.name,
            variantsJson = d.variantsJson,
            vegetarian = true,
            jainAvailable = d.jainAvailable,
            bestseller = d.bestseller,
            available = true,
        )
    }

    private fun defaultSeedSlots(): List<BreakSlot> = MenuSeedCatalog.DEFAULT_SLOTS.map { s ->
        BreakSlot(
            id = s.id,
            department = s.department,
            label = s.label,
            windowText = s.windowText,
            slotStatus = SlotStatus.OPEN.name,
            sortOrder = s.sortOrder.toLong(),
        )
    }

    private fun loadMenuItems(): List<MenuItem> {
        val raw = prefs.getString(KEY_MENU_ITEMS, null) ?: return defaultSeedDishes()
        return runCatching {
            val arr = JSONArray(raw)
            val items = mutableListOf<MenuItem>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                items.add(
                    MenuItem(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        category = o.optString("category"),
                        description = o.optString("description"),
                        priceInr = o.optLong("priceInr", 50L),
                        prepMinutes = o.optLong("prepMinutes", 6L),
                        imageGroup = o.optString("imageGroup", ImageGroup.SNACKS.name),
                        variantsJson = o.optString("variantsJson"),
                        vegetarian = o.optBoolean("vegetarian", true),
                        jainAvailable = o.optBoolean("jainAvailable", false),
                        bestseller = o.optBoolean("bestseller", false),
                        available = o.optBoolean("available", true),
                    )
                )
            }
            if (items.isEmpty()) defaultSeedDishes() else items
        }.getOrDefault(defaultSeedDishes())
    }

    private fun persistMenuItems(list: List<MenuItem>) {
        val arr = JSONArray()
        list.forEach { d ->
            arr.put(
                JSONObject().apply {
                    put("id", d.id)
                    put("name", d.name)
                    put("category", d.category)
                    put("description", d.description)
                    put("priceInr", d.priceInr)
                    put("prepMinutes", d.prepMinutes)
                    put("imageGroup", d.imageGroup)
                    put("variantsJson", d.variantsJson)
                    put("vegetarian", d.vegetarian)
                    put("jainAvailable", d.jainAvailable)
                    put("bestseller", d.bestseller)
                    put("available", d.available)
                }
            )
        }
        prefs.edit().putString(KEY_MENU_ITEMS, arr.toString()).apply()
        _menuItems.value = list
    }

    private fun loadBreakSlots(): List<BreakSlot> {
        val raw = prefs.getString(KEY_BREAK_SLOTS, null) ?: return defaultSeedSlots()
        return runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<BreakSlot>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    BreakSlot(
                        id = o.optString("id"),
                        department = o.optString("department"),
                        label = o.optString("label"),
                        windowText = o.optString("windowText"),
                        slotStatus = o.optString("slotStatus", SlotStatus.OPEN.name),
                        sortOrder = o.optLong("sortOrder", i.toLong()),
                        leadTimeMinutes = o.optLong("leadTimeMinutes", 10L),
                        isAdvanceEnabled = o.optBoolean("isAdvanceEnabled", true),
                    )
                )
            }
            if (list.isEmpty()) defaultSeedSlots() else list.sortedBy { it.sortOrder }
        }.getOrDefault(defaultSeedSlots())
    }

    private fun persistBreakSlots(list: List<BreakSlot>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("department", s.department)
                    put("label", s.label)
                    put("windowText", s.windowText)
                    put("slotStatus", s.slotStatus)
                    put("sortOrder", s.sortOrder)
                    put("leadTimeMinutes", s.leadTimeMinutes)
                    put("isAdvanceEnabled", s.isAdvanceEnabled)
                }
            )
        }
        prefs.edit().putString(KEY_BREAK_SLOTS, arr.toString()).apply()
        _breakSlots.value = list
    }

    private fun loadOrders(): List<CanteenOrder> {
        val raw = prefs.getString(KEY_ORDERS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<CanteenOrder>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val sec = o.optLong("createdAtSec", 0L)
                list.add(
                    CanteenOrder(
                        id = o.optString("id"),
                        userId = o.optString("userId"),
                        sessionId = o.optString("sessionId"),
                        studentName = o.optString("studentName"),
                        customerType = o.optString("customerType", CustomerType.STUDENT.name),
                        mobileNumber = o.optString("mobileNumber"),
                        emailAddress = o.optString("emailAddress"),
                        enrollmentNo = o.optString("enrollmentNo"),
                        studentIdNo = o.optString("studentIdNo"),
                        course = o.optString("course"),
                        semester = o.optString("semester"),
                        department = o.optString("department"),
                        slotId = o.optString("slotId"),
                        slotLabel = o.optString("slotLabel"),
                        itemsSummary = o.optString("itemsSummary"),
                        itemCount = o.optLong("itemCount", 1L),
                        totalAmountInr = o.optLong("totalAmountInr", 0L),
                        totalAmountPaise = o.optLong("totalAmountPaise", o.optLong("totalAmountInr", 0L) * 100L),
                        paymentMethod = PaymentMethod.PAYTM_UPI.name,
                        paymentApp = o.optString("paymentApp", PaymentApp.GPAY.name),
                        utrReference = o.optString("utrReference"),
                        receiptHash = o.optString("receiptHash"),
                        perceptualHash = o.optString("perceptualHash"),
                        receiptMetaSummary = o.optString("receiptMetaSummary"),
                        metadataStatus = o.optString("metadataStatus", "UNAVAILABLE"),
                        aiExtractedAmount = o.optLong("aiExtractedAmount", 0L),
                        aiExtractedUtr = o.optString("aiExtractedUtr"),
                        aiExtractedRecipient = o.optString("aiExtractedRecipient"),
                        aiExtractedTime = o.optString("aiExtractedTime"),
                        aiExtractedStatus = o.optString("aiExtractedStatus"),
                        layerReceiptScore = o.optLong("layerReceiptScore", 0L),
                        evidenceConsistencyScore = o.optLong("evidenceConsistencyScore", 0L),
                        layerImageRisk = o.optString("layerImageRisk", "LOW"),
                        layerDuplicateFlag = o.optBoolean("layerDuplicateFlag", false),
                        similarImageDetected = o.optBoolean("similarImageDetected", false),
                        layerReconciled = o.optBoolean("layerReconciled", false),
                        merchantConfirmed = o.optBoolean("merchantConfirmed", false),
                        merchantRefId = o.optString("merchantRefId"),
                        checkoutState = o.optString("checkoutState", CheckoutState.COMPLETED.name),
                        evidenceState = o.optString("evidenceState", EvidenceState.ANALYSIS_COMPLETED.name),
                        paymentState = o.optString("paymentState", PaymentState.UNVERIFIED.name),
                        decisionCode = o.optString("decisionCode", PaymentDecision.AWAITING_RECONCILIATION.name),
                        reasonCodesJson = o.optString("reasonCodesJson", "[]"),
                        verificationNotes = o.optString("verificationNotes"),
                        reviewNotes = o.optString("reviewNotes"),
                        analysisVersion = o.optString("analysisVersion", "1.0"),
                        slotExpiredAtConfirmation = o.optBoolean("slotExpiredAtConfirmation", false),
                        orderStatus = o.optString("orderStatus", OrderStatus.SUBMITTED.name),
                        rejectionReason = o.optString("rejectionReason"),
                        tokenCode = o.optString("tokenCode"),
                        pickupPin = o.optString("pickupPin"),
                        trackingLink = o.optString("trackingLink"),
                        refundState = o.optString("refundState", RefundState.NONE.name),
                        refundReason = o.optString("refundReason"),
                        refundReference = o.optString("refundReference"),
                        rating = o.optLong("rating", 0L),
                        ratingNote = o.optString("ratingNote"),
                        preparedItemCount = o.optLong("preparedItemCount", 0L),
                        isAdvanceOrder = o.optBoolean("isAdvanceOrder", false),
                        collectedAtMs = o.optLong("collectedAtMs", 0L),
                        collectedByStaff = o.optString("collectedByStaff"),
                        createdAt = if (sec > 0L) Timestamp(sec, 0) else Timestamp(Date()),
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    private fun persistOrders(list: List<CanteenOrder>) {
        val arr = JSONArray()
        list.forEach { o ->
            arr.put(
                JSONObject().apply {
                    put("id", o.id)
                    put("userId", o.userId)
                    put("sessionId", o.sessionId)
                    put("studentName", o.studentName)
                    put("customerType", o.customerType)
                    put("mobileNumber", o.mobileNumber)
                    put("emailAddress", o.emailAddress)
                    put("enrollmentNo", o.enrollmentNo)
                    put("studentIdNo", o.studentIdNo)
                    put("course", o.course)
                    put("semester", o.semester)
                    put("department", o.department)
                    put("slotId", o.slotId)
                    put("slotLabel", o.slotLabel)
                    put("itemsSummary", o.itemsSummary)
                    put("itemCount", o.itemCount)
                    put("totalAmountInr", o.totalAmountInr)
                    put("totalAmountPaise", o.totalAmountPaise)
                    put("paymentMethod", o.paymentMethod)
                    put("paymentApp", o.paymentApp)
                    put("utrReference", o.utrReference)
                    put("receiptHash", o.receiptHash)
                    put("perceptualHash", o.perceptualHash)
                    put("receiptMetaSummary", o.receiptMetaSummary)
                    put("metadataStatus", o.metadataStatus)
                    put("aiExtractedAmount", o.aiExtractedAmount)
                    put("aiExtractedUtr", o.aiExtractedUtr)
                    put("aiExtractedRecipient", o.aiExtractedRecipient)
                    put("aiExtractedTime", o.aiExtractedTime)
                    put("aiExtractedStatus", o.aiExtractedStatus)
                    put("layerReceiptScore", o.layerReceiptScore)
                    put("evidenceConsistencyScore", o.evidenceConsistencyScore)
                    put("layerImageRisk", o.layerImageRisk)
                    put("layerDuplicateFlag", o.layerDuplicateFlag)
                    put("similarImageDetected", o.similarImageDetected)
                    put("layerReconciled", o.layerReconciled)
                    put("merchantConfirmed", o.merchantConfirmed)
                    put("merchantRefId", o.merchantRefId)
                    put("checkoutState", o.checkoutState)
                    put("evidenceState", o.evidenceState)
                    put("paymentState", o.paymentState)
                    put("decisionCode", o.decisionCode)
                    put("reasonCodesJson", o.reasonCodesJson)
                    put("verificationNotes", o.verificationNotes)
                    put("reviewNotes", o.reviewNotes)
                    put("analysisVersion", o.analysisVersion)
                    put("slotExpiredAtConfirmation", o.slotExpiredAtConfirmation)
                    put("orderStatus", o.orderStatus)
                    put("rejectionReason", o.rejectionReason)
                    put("tokenCode", o.tokenCode)
                    put("pickupPin", o.pickupPin)
                    put("trackingLink", o.trackingLink)
                    put("refundState", o.refundState)
                    put("refundReason", o.refundReason)
                    put("refundReference", o.refundReference)
                    put("rating", o.rating)
                    put("ratingNote", o.ratingNote)
                    put("preparedItemCount", o.preparedItemCount)
                    put("isAdvanceOrder", o.isAdvanceOrder)
                    put("collectedAtMs", o.collectedAtMs)
                    put("collectedByStaff", o.collectedByStaff)
                    put("createdAtSec", o.createdAt?.seconds ?: (System.currentTimeMillis() / 1000L))
                }
            )
        }
        prefs.edit().putString(KEY_ORDERS, arr.toString()).apply()
        _orders.value = list
    }

    private fun loadBatchPreparedCounts(): Map<String, Int> {
        val raw = prefs.getString(KEY_BATCH_PREPARED, null) ?: return emptyMap()
        return runCatching {
            val o = JSONObject(raw)
            buildMap {
                o.keys().forEach { k -> put(k, o.optInt(k, 0)) }
            }
        }.getOrDefault(emptyMap())
    }

    private fun persistBatchPreparedCounts(map: Map<String, Int>) {
        val o = JSONObject()
        map.forEach { (k, v) -> o.put(k, v) }
        prefs.edit().putString(KEY_BATCH_PREPARED, o.toString()).apply()
        _batchPreparedCounts.value = map
    }

    private fun loadInventory(): List<InventoryIngredient> {
        val raw = prefs.getString(KEY_INVENTORY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                InventoryIngredient(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    unit = o.optString("unit", "kg"),
                    currentStock = o.optDouble("currentStock", 0.0),
                    lowStockThreshold = o.optDouble("lowStockThreshold", 0.0),
                    supplier = o.optString("supplier"),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun persistInventory(list: List<InventoryIngredient>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name)
                    put("unit", item.unit)
                    put("currentStock", item.currentStock)
                    put("lowStockThreshold", item.lowStockThreshold)
                    put("supplier", item.supplier)
                }
            )
        }
        prefs.edit().putString(KEY_INVENTORY, arr.toString()).apply()
        _inventory.value = list
    }

    private fun loadExpenses(): List<ExpenseEntry> {
        val raw = prefs.getString(KEY_EXPENSES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ExpenseEntry(
                    id = o.optString("id"),
                    category = o.optString("category", "Operational"),
                    description = o.optString("description"),
                    amountPaise = o.optLong("amountPaise", 0L),
                    recordedAtMs = o.optLong("recordedAtMs", 0L),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun persistExpenses(list: List<ExpenseEntry>) {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("category", e.category)
                    put("description", e.description)
                    put("amountPaise", e.amountPaise)
                    put("recordedAtMs", e.recordedAtMs)
                }
            )
        }
        prefs.edit().putString(KEY_EXPENSES, arr.toString()).apply()
        _expenses.value = list
    }

    private fun loadAuditLogs(): List<VerificationAudit> {
        val raw = prefs.getString(KEY_AUDIT_LOGS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<VerificationAudit>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    VerificationAudit(
                        id = o.optString("id"),
                        orderId = o.optString("orderId"),
                        submittedBy = o.optString("submittedBy"),
                        paymentState = o.optString("paymentState"),
                        summary = o.optString("summary"),
                        createdAt = Timestamp(o.optLong("createdAtSec", 0L), 0),
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    private fun generateSaltHex(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].code xor b[i].code)
        return diff == 0
    }

    private companion object {
        const val PREFS_NAME = "smart_canteen_store_v2"
        const val KEY_ADMIN_USERNAME = "admin_username"
        const val KEY_ADMIN_PASS_SALT = "admin_pass_salt"
        const val KEY_ADMIN_PASS_HASH = "admin_pass_hash"
        const val KEY_ADMIN_FAIL_COUNT = "admin_fail_count"
        const val KEY_ADMIN_LOCKOUT_UNTIL_MS = "admin_lockout_until_ms"
        const val KEY_CUSTOMER_IDENTITY = "customer_identity"
        const val KEY_SAVED_DISHES = "saved_dishes"
        const val KEY_LANGUAGE = "selected_language"
        const val KEY_SETTINGS = "merchant_settings"
        const val KEY_MENU_ITEMS = "menu_items"
        const val KEY_BREAK_SLOTS = "break_slots"
        const val KEY_ORDERS = "orders"
        const val KEY_AUDIT_LOGS = "audit_logs"
        const val KEY_USED_UTRS = "used_utrs"
        const val KEY_USED_HASHES = "used_hashes"
        const val KEY_USED_PHASHES = "used_phashes"
        const val KEY_GUEST_SESSION_ID = "guest_session_id"
        const val KEY_BATCH_PREPARED = "batch_prepared_counts"
        const val KEY_INVENTORY = "inventory_ingredients"
        const val KEY_EXPENSES = "expense_entries"
        const val KEY_REMOTE_API_URL = "remote_api_base_url"
        const val KEY_PUBLIC_WEBSITE_URL = "public_website_url"

        const val DEFAULT_ADMIN_USERNAME = "Admin"
        const val DEFAULT_DEV_PASSWORD = "admin123"
        const val MAX_FAILED_ATTEMPTS = 5
        const val LOCKOUT_DURATION_MS = 60_000L
    }
}
