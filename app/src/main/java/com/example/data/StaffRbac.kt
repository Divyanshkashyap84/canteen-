package com.example.data

/**
 * Eight authenticated individual staff roles for the Smart Canteen Android App.
 * Students and customers NEVER require login.
 */
enum class CanteenRole(
    val displayLabel: String,
    val responsibility: String,
    val defaultUsername: String,
    val defaultShift: String,
) {
    INSTITUTION_ADMIN(
        displayLabel = "Institution Admin",
        responsibility = "Institution management, audits and reports",
        defaultUsername = "institution",
        defaultShift = "Admin Office · 09:00–17:00",
    ),
    CANTEEN_OWNER(
        displayLabel = "Canteen Owner",
        responsibility = "Complete canteen management",
        defaultUsername = "Admin",
        defaultShift = "Full Day · 08:00–17:00",
    ),
    MANAGER(
        displayLabel = "Manager",
        responsibility = "Staff, menu, inventory and operations",
        defaultUsername = "manager",
        defaultShift = "Operations · 07:30–16:30",
    ),
    HEAD_CHEF(
        displayLabel = "Head Chef",
        responsibility = "Kitchen management and preparation",
        defaultUsername = "headchef",
        defaultShift = "Kitchen Lead · 07:00–15:30",
    ),
    KITCHEN_STAFF(
        displayLabel = "Kitchen Staff",
        responsibility = "Assigned food preparation",
        defaultUsername = "kitchen",
        defaultShift = "Prep Line · 08:00–16:00",
    ),
    CASHIER(
        displayLabel = "Cashier",
        responsibility = "Payment verification and billing",
        defaultUsername = "cashier",
        defaultShift = "Billing Desk · 08:00–16:30",
    ),
    ACCOUNTANT(
        displayLabel = "Accountant",
        responsibility = "GST, expenses and financial reports",
        defaultUsername = "accountant",
        defaultShift = "Accounts · 09:30–17:30",
    ),
    COLLECTION_STAFF(
        displayLabel = "Collection Staff",
        responsibility = "Token verification and food handover",
        defaultUsername = "collection",
        defaultShift = "Pickup Counter · 08:30–17:00",
    ),
}

enum class StaffPermission {
    DASHBOARD,
    ORDERS,
    POS_BILLING,
    KITCHEN_KDS,
    MENU_AND_SLOTS,
    INVENTORY,
    COLLECTION_COUNTER,
    PAYMENT_LEDGER,
    GST_COMPLIANCE,
    ACCOUNTING_FINANCE,
    REPORTS_AND_AUDITS,
    INSTITUTION_DASHBOARD,
    STAFF_MANAGEMENT,
    ANALYTICS,
    SYNC_SETTINGS,
}

fun CanteenRole.allowedPermissions(): Set<StaffPermission> = when (this) {
    CanteenRole.INSTITUTION_ADMIN -> setOf(
        StaffPermission.DASHBOARD,
        StaffPermission.INSTITUTION_DASHBOARD,
        StaffPermission.REPORTS_AND_AUDITS,
        StaffPermission.ACCOUNTING_FINANCE,
        StaffPermission.GST_COMPLIANCE,
        StaffPermission.PAYMENT_LEDGER,
        StaffPermission.ANALYTICS,
        StaffPermission.STAFF_MANAGEMENT,
    )
    CanteenRole.CANTEEN_OWNER -> StaffPermission.entries.toSet()
    CanteenRole.MANAGER -> setOf(
        StaffPermission.DASHBOARD,
        StaffPermission.ORDERS,
        StaffPermission.POS_BILLING,
        StaffPermission.KITCHEN_KDS,
        StaffPermission.MENU_AND_SLOTS,
        StaffPermission.INVENTORY,
        StaffPermission.COLLECTION_COUNTER,
        StaffPermission.PAYMENT_LEDGER,
        StaffPermission.STAFF_MANAGEMENT,
        StaffPermission.REPORTS_AND_AUDITS,
        StaffPermission.ANALYTICS,
        StaffPermission.SYNC_SETTINGS,
    )
    CanteenRole.HEAD_CHEF -> setOf(
        StaffPermission.DASHBOARD,
        StaffPermission.KITCHEN_KDS,
        StaffPermission.INVENTORY,
        StaffPermission.MENU_AND_SLOTS,
        StaffPermission.ANALYTICS,
    )
    CanteenRole.KITCHEN_STAFF -> setOf(
        StaffPermission.KITCHEN_KDS,
        StaffPermission.COLLECTION_COUNTER,
    )
    CanteenRole.CASHIER -> setOf(
        StaffPermission.DASHBOARD,
        StaffPermission.ORDERS,
        StaffPermission.POS_BILLING,
        StaffPermission.PAYMENT_LEDGER,
        StaffPermission.COLLECTION_COUNTER,
    )
    CanteenRole.ACCOUNTANT -> setOf(
        StaffPermission.DASHBOARD,
        StaffPermission.ACCOUNTING_FINANCE,
        StaffPermission.GST_COMPLIANCE,
        StaffPermission.PAYMENT_LEDGER,
        StaffPermission.REPORTS_AND_AUDITS,
        StaffPermission.ANALYTICS,
    )
    CanteenRole.COLLECTION_STAFF -> setOf(
        StaffPermission.ORDERS,
        StaffPermission.COLLECTION_COUNTER,
        StaffPermission.KITCHEN_KDS,
    )
}

fun CanteenRole.hasPermission(permission: StaffPermission): Boolean =
    permission in allowedPermissions()

fun CanteenRole.initialTabIndex(): Int = when (this) {
    CanteenRole.HEAD_CHEF, CanteenRole.KITCHEN_STAFF -> 3 // Kitchen
    CanteenRole.COLLECTION_STAFF -> 1 // Orders / Collection
    CanteenRole.CASHIER -> 2 // POS / Billing
    CanteenRole.ACCOUNTANT -> 4 // More -> Finance/GST
    else -> 0 // Dashboard
}

data class StaffAccount(
    val id: String,
    val username: String,
    val fullName: String,
    val role: CanteenRole,
    val shiftLabel: String,
    val active: Boolean = true,
    val lastLoginAtMs: Long = 0L,
)

data class StaffActivityEntry(
    val id: String,
    val username: String,
    val role: CanteenRole,
    val action: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

/**
 * Local evaluation staff roster mirroring all 8 backend RBAC roles.
 * In production, individual accounts authenticate via Supabase Auth / server-hashed credentials.
 */
object StaffDirectory {
    fun defaultAccounts(): List<StaffAccount> = CanteenRole.entries.mapIndexed { idx, role ->
        StaffAccount(
            id = "staff_${idx + 1}",
            username = role.defaultUsername,
            fullName = when (role) {
                CanteenRole.INSTITUTION_ADMIN -> "Institution Administrator"
                CanteenRole.CANTEEN_OWNER -> "Canteen Owner"
                CanteenRole.MANAGER -> "Operations Manager"
                CanteenRole.HEAD_CHEF -> "Head Chef"
                CanteenRole.KITCHEN_STAFF -> "Kitchen Line Staff"
                CanteenRole.CASHIER -> "Billing Cashier"
                CanteenRole.ACCOUNTANT -> "Canteen Accountant"
                CanteenRole.COLLECTION_STAFF -> "Counter Collection Staff"
            },
            role = role,
            shiftLabel = role.defaultShift,
            active = true,
        )
    }

    fun resolveByUsername(username: String, accounts: List<StaffAccount> = defaultAccounts()): StaffAccount? {
        val clean = username.trim()
        return accounts.firstOrNull { it.active && it.username.equals(clean, ignoreCase = true) }
    }
}
