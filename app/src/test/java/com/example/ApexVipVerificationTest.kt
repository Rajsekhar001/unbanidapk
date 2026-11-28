package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.example.cloud.AdminConfig
import com.example.cloud.AppControlState
import com.example.cloud.UidRequestRecord
import com.example.cloud.UidRequestStatus
import com.example.ui.AdminMasterLoginScreen
import com.example.ui.ApexLicenseActivationScreen
import com.example.ui.WipedTelegramLockScreen
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ApexVipVerificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun userAndAdminCredentials_areStrictlyIsolatedAndSha256Hashed() {
        val userKey = "APEX-D2C7E640694A"
        val adminKey = "APEX-X9K7-M4Q2-V8NP"

        assertTrue(AdminConfig.isDefaultUserAccessKey(userKey))
        assertFalse(AdminConfig.isDefaultUserAccessKey(adminKey))

        assertTrue(AdminConfig.isMasterAdminKey(adminKey))
        assertFalse(AdminConfig.isMasterAdminKey(userKey))

        assertEquals(
            "b96f14a040038f17955f49cc9fe1c7da1ee4f9c24630d5054922027118f1cca3",
            AdminConfig.resolveKeyHash(userKey)
        )
        assertEquals(
            "7206044bcb98b26d9c2f58604b0bae7f0f9722b94859c72a388c587344208935",
            AdminConfig.resolveKeyHash(adminKey)
        )
    }

    @Test
    fun sensitiveTokens_areRedactedFromTerminalLogs() {
        val raw = "Login failed for APEX-D2C7E640694A token=secret123 hash=${AdminConfig.ADMIN_MASTER_KEY_HASH}"
        val sanitized = AdminConfig.redactSensitiveTokens(raw)

        assertFalse(sanitized.contains("APEX-D2C7E640694A"))
        assertFalse(sanitized.contains("secret123"))
        assertFalse(sanitized.contains(AdminConfig.ADMIN_MASTER_KEY_HASH))
        assertTrue(sanitized.contains("APEX-[REDACTED]"))
        assertTrue(sanitized.contains("[HASH_REDACTED]"))
    }

    @Test
    fun uidRequestRecord_tracksStatusAndActiveQueueState() {
        val pending = UidRequestRecord(
            requestId = "req-1",
            uid = "1234567890",
            deviceId = "dev-1",
            status = "PENDING"
        )
        val completed = pending.copy(status = "COMPLETED")

        assertEquals(UidRequestStatus.PENDING, pending.statusEnum)
        assertTrue(pending.isActiveQueueItem)
        assertEquals(UidRequestStatus.COMPLETED, completed.statusEnum)
        assertFalse(completed.isActiveQueueItem)
        assertEquals(3600L, AdminConfig.AUTO_LOCK_WARNING_THRESHOLD_SECONDS)
        assertEquals(15, AdminConfig.DEFAULT_AUTO_LOCK_DURATION_HOURS)
    }

    @Test
    fun userLoginScreen_rendersVipBrandingLockoutAndNoAdminEntry() {
        composeRule.setContent {
            MyApplicationTheme {
                ApexLicenseActivationScreen(
                    isCloudSyncActive = true,
                    localDeviceName = "Pixel 9 Pro",
                    localDeviceId = "apex-dev-test001",
                    isBusy = false,
                    activationMessage = "Invalid access key.",
                    activationIsError = true,
                    userAuthLockoutRemainingSec = 25L,
                    onActivateKey = {}
                )
            }
        }

        composeRule.onNodeWithTag("license_activation_screen").assertIsDisplayed()
        composeRule.onNodeWithText("APEX UNBAN").assertIsDisplayed()
        composeRule.onNodeWithText("PREMIUM VIP ACCESS TERMINAL").assertIsDisplayed()
        composeRule.onNodeWithText("ONLY USE IN FREE FIRE INDIA").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("access_key_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("user_auth_lockout_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("login_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("activation_open_admin_button").assertDoesNotExist()
    }

    @Test
    fun adminMasterLoginScreen_displaysIsolatedPromptAndLockout() {
        composeRule.setContent {
            MyApplicationTheme {
                AdminMasterLoginScreen(
                    isBusy = false,
                    statusMessage = "Admin verification required.",
                    lockoutRemainingSec = 30L,
                    onVerifyMasterKey = {},
                    onReturnToUserTerminal = {}
                )
            }
        }

        composeRule.onNodeWithTag("admin_master_login_screen").assertIsDisplayed()
        composeRule.onNodeWithText("APEX CONTROL CENTER").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_key_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("admin_auth_lockout_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("verify_admin_key_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun wipedTelegramLockScreen_displaysTelegramRedirectWithoutAdminButton() {
        composeRule.setContent {
            MyApplicationTheme {
                WipedTelegramLockScreen(
                    controlState = AppControlState(
                        isWipedAndLocked = true,
                        lockTitle = AdminConfig.AUTO_LOCK_EXPIRED_TITLE,
                        lockMessage = AdminConfig.AUTO_LOCK_EXPIRED_MESSAGE,
                        telegramUrl = AdminConfig.DEFAULT_TELEGRAM_URL,
                        telegramButtonText = AdminConfig.AUTO_LOCK_BUTTON_TEXT
                    )
                )
            }
        }

        composeRule.onNodeWithTag("wiped_telegram_lock_screen").assertIsDisplayed()
        composeRule.onNodeWithText(AdminConfig.DEFAULT_TELEGRAM_URL).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("join_telegram_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("unlock_admin_console_from_lockscreen_button").assertDoesNotExist()
    }
}
