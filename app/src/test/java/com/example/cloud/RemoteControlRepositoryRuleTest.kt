package com.example.cloud

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class RemoteControlRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun onlyLockedKeyIsAcceptedByFirebaseAndNoNewKeyCanBeCreated() = runTest {
        val repo = RemoteControlRepository(firestore = firestore)
        val ownerKey = "APEX-X9K7-M4Q2-V8NP"

        // 1. Any other key cannot be saved or verified in Firebase
        val wrongAttempt = repo.verifyAdminKeyFromFirebase("SOME-OTHER-KEY-1234", "owner-device-001")
        assertTrue(wrongAttempt is FirebaseKeyVerificationResult.InvalidKey)

        // 2. Only APEX-X9K7-M4Q2-V8NP is accepted and bound to the first device in Firebase (/admin_config/master_key)
        val validAttempt = repo.verifyAdminKeyFromFirebase(ownerKey, "owner-device-001")
        assertTrue(validAttempt is FirebaseKeyVerificationResult.Verified)

        // 3. Once logged in on one device, a second device is rejected (DeviceAlreadyBound)
        val secondDeviceAttempt = repo.verifyAdminKeyFromFirebase(ownerKey, "other-user-device-002")
        assertTrue(secondDeviceAttempt is FirebaseKeyVerificationResult.DeviceAlreadyBound)

        // 4. Attempting to overwrite /admin_config/master_key with a new key or another device ID is strictly denied
        try {
            firestore.collection("admin_config").document("master_key")
                .update(
                    mapOf(
                        "adminKeyHash" to "NEW-HACKED-HASH",
                        "boundDeviceId" to "other-user-device-002",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            fail("Expected PERMISSION_DENIED when attempting to change the locked key hash or boundDeviceId")
        } catch (e: FirebaseFirestoreException) {
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, e.code)
        }

        // 5. Triggering global wipe with any other key is rejected
        try {
            repo.triggerGlobalWipeAndLock(
                adminKey = "WRONG-KEY-999",
                lockTitle = "HACKED",
                lockMessage = "Unauthorized",
                telegramUrl = "https://t.me/fake",
                telegramButtonText = "JOIN"
            )
            fail("Expected PERMISSION_DENIED when triggering wipe with wrong key")
        } catch (e: FirebaseFirestoreException) {
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, e.code)
        }

        // 6. Triggering global wipe and unlock with APEX-X9K7-M4Q2-V8NP succeeds
        repo.triggerGlobalWipeAndLock(
            adminKey = ownerKey,
            lockTitle = "SECURITY LOCK ACTIVE",
            lockMessage = "Join our Telegram channel for reactivation.",
            telegramUrl = AdminConfig.DEFAULT_TELEGRAM_URL,
            telegramButtonText = "JOIN TELEGRAM"
        )

        val state = repo.fetchGlobalControlStateOnce()
        assertNotNull(state)
        assertTrue(state!!.isWipedAndLocked)
        assertEquals(1L, state.wipeCommandVersion)

        repo.restoreAndUnlockApp(
            adminKey = ownerKey,
            telegramUrl = AdminConfig.DEFAULT_TELEGRAM_URL
        )
        val unlocked = repo.fetchGlobalControlStateOnce()
        assertNotNull(unlocked)
        assertFalse(unlocked!!.isWipedAndLocked)

        // 7. Device presence reporting tracks online and offline users for Admin analytics
        repo.reportDevicePresence(
            deviceId = "owner-device-001",
            deviceName = "Google Pixel 8 Pro",
            androidVersion = "Android 14",
            isOnline = true
        )
        // Repeated presence heartbeat on the same device (and from a fresh repository instance) succeeds
        repo.reportDevicePresence(
            deviceId = "owner-device-001",
            deviceName = "Google Pixel 8 Pro",
            androidVersion = "Android 14",
            isOnline = true
        )
        val restartedRepo = RemoteControlRepository(firestore = firestore)
        restartedRepo.reportDevicePresence(
            deviceId = "owner-device-001",
            deviceName = "Google Pixel 8 Pro",
            androidVersion = "Android 14",
            isOnline = true
        )
        repo.reportDevicePresence(
            deviceId = "user-device-002",
            deviceName = "Samsung SM-S918B",
            androidVersion = "Android 14",
            isOnline = true
        )
        repo.reportDevicePresence(
            deviceId = "user-device-003",
            deviceName = "Xiaomi 23049PCD8G",
            androidVersion = "Android 13",
            isOnline = false
        )

        val records = repo.fetchAllDevicesPresenceOnce()
        val summary = DevicePresenceSummary.fromRecords(
            records = records,
            localDeviceId = "owner-device-001"
        )
        assertEquals(3, summary.totalDevices)
        assertEquals(2, summary.activeOnlineCount)
        assertEquals(1, summary.offlineCount)
    }
}
