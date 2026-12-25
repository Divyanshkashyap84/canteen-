package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.CentralSyncConfig
import com.example.data.ImageGroup
import com.example.data.LocalCanteenStore
import com.example.data.SlotStatus
import com.example.data.SyncStatus
import com.example.notifications.CanteenNotificationHelper
import com.example.notifications.OpsAlertType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmartCanteenSyncAndSecurityTest {

    private lateinit var context: Context
    private lateinit var store: LocalCanteenStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("smart_canteen_store_v2", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        store = LocalCanteenStore(context)
    }

    @Test
    fun remoteApiValidation_rejectsLocalhostAndHttpAndAcceptsHttps() {
        assertTrue(CentralSyncConfig.validateProductionApiUrl("http://api.smartcanteen.edu").isFailure)
        assertTrue(CentralSyncConfig.validateProductionApiUrl("https://localhost:3000").isFailure)
        assertTrue(CentralSyncConfig.validateProductionApiUrl("https://127.0.0.1:8080").isFailure)
        assertTrue(CentralSyncConfig.validateProductionApiUrl("https://10.0.2.2:8000").isFailure)

        val valid = CentralSyncConfig.validateProductionApiUrl("https://smart-canteen-api.vercel.app/")
        assertTrue(valid.isSuccess)
        assertEquals("https://smart-canteen-api.vercel.app", valid.getOrThrow())
    }

    @Test
    fun syncStatusResolution_neverClaimsSyncedWhenUnconfiguredOfflineOrStale() {
        val now = 1_000_000L
        assertEquals(
            SyncStatus.NOT_CONFIGURED,
            CentralSyncConfig.resolveStatus("", isNetworkConnected = true, lastSyncedAtMs = now, nowMs = now),
        )
        assertEquals(
            SyncStatus.OFFLINE,
            CentralSyncConfig.resolveStatus("https://api.example.com", isNetworkConnected = false, lastSyncedAtMs = now, nowMs = now),
        )
        assertEquals(
            SyncStatus.STALE,
            CentralSyncConfig.resolveStatus("https://api.example.com", isNetworkConnected = true, lastSyncedAtMs = 0L, nowMs = now),
        )
        assertEquals(
            SyncStatus.STALE,
            CentralSyncConfig.resolveStatus("https://api.example.com", isNetworkConnected = true, lastSyncedAtMs = now - 300_000L, nowMs = now),
        )
        assertEquals(
            SyncStatus.SYNCED,
            CentralSyncConfig.resolveStatus("https://api.example.com", isNetworkConnected = true, lastSyncedAtMs = now - 10_000L, nowMs = now),
        )
    }

    @Test
    fun idempotencyKeys_areUniqueAndActionPrefixed() {
        val k1 = CentralSyncConfig.generateIdempotencyKey("Confirm Order")
        val k2 = CentralSyncConfig.generateIdempotencyKey("Confirm Order")
        assertTrue(k1.startsWith("confirm_order_"))
        assertNotEquals(k1, k2)
    }

    @Test
    fun lockScreenNotificationPayload_neverExposesPiiOrPaymentDetails() {
        val payload = CanteenNotificationHelper.buildPrivateAlertPayload(
            type = OpsAlertType.NEW_PAYMENT_EVIDENCE,
            privateTitle = "New Screenshot · Aarav Patel",
            privateBody = "UTR 412345678901 · ₹180 · 9876543210",
        )
        assertFalse(payload.publicTitle.contains("Aarav"))
        assertFalse(payload.publicBody.contains("Aarav"))
        assertFalse(payload.publicBody.contains("412345678901"))
        assertFalse(payload.publicBody.contains("180"))
        assertFalse(payload.publicBody.contains("9876543210"))
        assertTrue(payload.privateBody.contains("412345678901"))
    }

    @Test
    fun adminOperations_recordAuditLogsAndEnforceHttpsEndpointPersistence() {
        val dish = store.menuItems.value.first()
        store.toggleDishAvailability(dish.id, available = false)
        assertTrue(store.auditLogs.value.any { it.paymentState == "MENU_UPDATE" && it.summary.contains("Sold Out") })

        store.saveMenuItem(
            id = dish.id,
            name = dish.name,
            category = dish.category,
            description = dish.description,
            priceInr = dish.priceInr.toInt() + 10,
            prepMinutes = dish.prepMinutes.toInt(),
            imageGroup = ImageGroup.SNACKS,
            jainAvailable = dish.jainAvailable,
            bestseller = dish.bestseller,
            available = true,
        )
        assertTrue(store.auditLogs.value.any { it.summary.contains("₹${dish.priceInr} → ₹${dish.priceInr + 10}") })

        val slot = store.breakSlots.value.first()
        store.setSlotStatus(slot.id, SlotStatus.HOLIDAY)
        assertTrue(store.auditLogs.value.any { it.paymentState == "SLOT_UPDATE" && it.summary.contains("Holiday") })

        // Reject localhost/http endpoints
        assertTrue(store.saveRemoteEndpoints("http://localhost:3000", "").isFailure)
        val saved = store.saveRemoteEndpoints("https://api.example.org/", "https://web.example.org/")
        assertTrue(saved.isSuccess)
        assertEquals("https://api.example.org", store.getRemoteApiBaseUrl())
        assertEquals("https://web.example.org", store.getPublicWebsiteUrl())
        assertTrue(store.auditLogs.value.any { it.paymentState == "SYNC_CONFIG" })
    }
}
