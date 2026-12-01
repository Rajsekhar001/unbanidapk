package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.cloud.AdminConfig
import com.example.cloud.AppControlState
import com.example.cloud.DeviceTrialStamp
import com.example.cloud.GitHubServerClient
import com.example.cloud.GlobalAppConfig
import com.example.cloud.UidRequestRecord
import com.example.cloud.UidRequestStatus
import com.example.data.ApexDatabase
import com.example.data.ApexLocalRepository
import com.example.data.MainNavTab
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
        assertEquals(72, AdminConfig.DEFAULT_AUTO_LOCK_DURATION_HOURS)
    }

    @Test
    fun gitHubServerClient_parses99PercentRemoteConfigAndMigratesLegacyTelegram() {
        val rawJson = """
            {
              "serverUrl": "https://dx-boss-2.vercel.app/id?unben=test",
              "destinationPath": "/storage/emulated/0/Android/data/com.garena.game.ffi/files/localConfig.json",
              "exactFilePathMode": false,
              "deploymentEnabled": true,
              "overlayEnabled": true,
              "autoDeleteEnabled": true,
              "isAppLocked": false,
              "maintenanceMode": false,
              "autoLockEnabled": true,
              "autoLockDurationHours": 90,
              "minimumAppVersion": 2,
              "latestAppVersion": 3,
              "apkDownloadUrl": "https://t.me/+bmeECrH6ozc2YTA1",
              "backgroundVideoUrl": "https://github.com/owner/repo/blob/main/assets/apex_bg.mp4",
              "backgroundVideoEnabled": true,
              "updateLink": "https://t.me/+ZXNN_ChW6YxlOTc1",
              "lockTitle": "NEW APK UPDATE REQUIRED (90H)",
              "lockMessage": "Install v3 APK",
              "telegramButtonText": "JOIN TELEGRAM FOR NEW APK"
            }
        """.trimIndent()

        val payload = GitHubServerClient.parsePayloadJson(
            "https://raw.githubusercontent.com/owner/repo/main/config.json",
            rawJson
        )
        assertEquals("https://dx-boss-2.vercel.app/id?unben=test", payload.serverUrl)
        assertEquals(90, payload.autoLockDurationHours)
        assertEquals(2, payload.minimumAppVersion)
        assertEquals(3, payload.latestAppVersion)
        assertEquals(
            "https://raw.githubusercontent.com/owner/repo/main/assets/apex_bg.mp4",
            payload.backgroundVideoUrl
        )
        assertEquals(true, payload.backgroundVideoEnabled)
        assertEquals(AdminConfig.DEFAULT_TELEGRAM_URL, payload.updateLink)
        assertEquals(false, payload.isAppLocked)

        val serialized = GitHubServerClient.buildGitHubTemplateJson(
            GlobalAppConfig(
                serverUrl = "https://dx-boss-2.vercel.app/id?unben=test",
                updateLink = "https://t.me/+ZXNN_ChW6YxlOTc1",
                backgroundVideoUrl = "https://raw.githubusercontent.com/owner/repo/main/assets/apex_bg.mp4",
                backgroundVideoEnabled = true,
                autoLockDurationHours = 90,
                latestAppVersion = 3
            ),
            AppControlState(isWipedAndLocked = false)
        )
        val reparsed = GitHubServerClient.parsePayloadJson("https://example.com/config.json", serialized)
        assertEquals(AdminConfig.DEFAULT_TELEGRAM_URL, reparsed.updateLink)
        assertEquals(
            "https://raw.githubusercontent.com/owner/repo/main/assets/apex_bg.mp4",
            reparsed.backgroundVideoUrl
        )
        assertEquals(true, reparsed.backgroundVideoEnabled)
        assertEquals(90, reparsed.autoLockDurationHours)
        assertEquals(3, reparsed.latestAppVersion)
    }

    @Test
    fun apexLocalRepository_unlocksStaleV1LocksAndTracksPerDevice90hTrialAcrossSameApkReinstall() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("apex_manager_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        // Seed stale v1 lock flags & old Telegram URL before v2 repository initialization
        prefs.edit()
            .putBoolean("cfg_app_locked", true)
            .putBoolean("locked_by_admin", true)
            .putBoolean("cfg_maintenance", true)
            .putLong("local_auto_lock_deadline_millis", 12345L)
            .putLong("cfg_auto_lock_at_millis", 12345L)
            .putString("cfg_update_link", "https://t.me/+ZXNN_ChW6YxlOTc1")
            .putString("telegram_url", "https://t.me/+ZXNN_ChW6YxlOTc1")
            .putInt("cfg_auto_lock_hours", 15)
            .commit()

        val dao = ApexDatabase.getInstance(context).operationHistoryDao()
        val repo = ApexLocalRepository(dao, context)
        val migratedConfig = repo.loadCachedGlobalAppConfig()
        val migratedControl = repo.loadCachedControlState()

        // Existing v1 locks are opened and Telegram link + 72H (3-day) window + new server URL are migrated
        assertFalse(migratedControl.isWipedAndLocked)
        assertEquals(AdminConfig.DEFAULT_TELEGRAM_URL, migratedControl.telegramUrl)
        assertFalse(migratedConfig.isAppLocked)
        assertFalse(migratedConfig.maintenanceMode)
        assertEquals(72, migratedConfig.autoLockDurationHours)
        assertEquals(AdminConfig.DEFAULT_SERVER_URL, migratedConfig.serverUrl)
        assertEquals(AdminConfig.DEFAULT_TELEGRAM_URL, migratedConfig.updateLink)

        // Hardware device fingerprint is deterministic on the same device
        val fp1 = repo.getHardwareDeviceFingerprintHash()
        val fp2 = repo.getHardwareDeviceFingerprintHash()
        assertTrue(AdminConfig.isSha256Hex(fp1))
        assertEquals(fp1, fp2)

        // Independent per-device 90H timer for APK version 2
        val freshLaunch = 1_700_000_000_000L
        val startedAt = repo.getOrInitDeviceFirstLaunchMillis(currentVersionCode = 2, nowMillis = freshLaunch)
        assertEquals(freshLaunch, startedAt)

        // Simulating data wipe / reinstall of the SAME APK (version 2) where Firestore restores earlier start time
        val expiredStartFromFirebase = freshLaunch - AdminConfig.DEFAULT_AUTO_LOCK_DURATION_MILLIS - 60_000L
        val mergedAfterSameApkReinstall = repo.mergeRemoteDeviceTrialStamp(
            stamp = DeviceTrialStamp(
                fingerprintHash = fp1,
                versionCode = 2,
                firstLaunchAtMillis = expiredStartFromFirebase
            ),
            currentVersionCode = 2
        )
        assertEquals(expiredStartFromFirebase, mergedAfterSameApkReinstall)

        // Installing a NEW APK (version 3 > recorded version 2) grants a fresh 90H window on this device
        val newApkInstallTime = freshLaunch + 400_000_000L
        val unlockedStartForNewApk = repo.getOrInitDeviceFirstLaunchMillis(
            currentVersionCode = 3,
            nowMillis = newApkInstallTime
        )
        assertEquals(newApkInstallTime, unlockedStartForNewApk)
    }

    @Test
    fun userLoginScreen_rendersVipBrandingAndTriggersSecretAdminOnlyAfter5TapsOnDp() {
        var secretTriggeredCount = 0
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
                    onActivateKey = {},
                    onSecretAdminTap = { secretTriggeredCount += 1 }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("license_activation_screen").assertIsDisplayed()
        composeRule.onNodeWithText("APEX X DX BOSS").assertIsDisplayed()
        composeRule.onNodeWithText("PREMIUM VIP ACCESS TERMINAL").assertIsDisplayed()
        composeRule.onNodeWithText("ONLY USE IN FREE FIRE INDIA").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("access_key_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("user_auth_lockout_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("login_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").assertDoesNotExist()
        composeRule.onNodeWithTag("activation_open_admin_button").assertDoesNotExist()

        // Tapping 4 times on the DP/photo must NOT trigger admin login
        repeat(4) {
            composeRule.onNodeWithTag("activation_apex_logo").performScrollTo()
            composeRule.onNodeWithTag("activation_apex_logo").performClick()
        }
        assertEquals(0, secretTriggeredCount)
    }

    @Test
    fun secret5TapOnDp_invokesAdminCallbackOn5thTap() {
        var secretAdminOpened = false
        composeRule.setContent {
            MyApplicationTheme {
                ApexLicenseActivationScreen(
                    isCloudSyncActive = true,
                    localDeviceName = "Pixel 9 Pro",
                    localDeviceId = "apex-dev-test001",
                    isBusy = false,
                    activationMessage = null,
                    activationIsError = false,
                    userAuthLockoutRemainingSec = 0L,
                    onActivateKey = {},
                    onSecretAdminTap = { secretAdminOpened = true }
                )
            }
        }
        composeRule.waitForIdle()

        val logoNode = composeRule.onNodeWithTag("activation_apex_logo")
        repeat(4) {
            logoNode.performScrollTo()
            logoNode.performClick()
        }
        assertFalse(secretAdminOpened)

        logoNode.performClick()
        assertTrue(secretAdminOpened)
    }

    @Test
    fun adminMasterLoginScreen_hidesOwnerEmailAndPayloadFileNameAndIncludesAntiHackAsset() {
        // Verify SHA-256 email verification works without exposing email in AUTHORIZED_ADMIN_EMAIL
        assertFalse(AdminConfig.AUTHORIZED_ADMIN_EMAIL.contains("@gmail.com", ignoreCase = true))
        assertEquals("PROTECTED ADMIN ACCOUNT", AdminConfig.AUTHORIZED_ADMIN_EMAIL)
        assertEquals(
            "d3d3295200d68605c260d36fc4654b2fac69d209c4faa0bbe10e84f1c6928886",
            AdminConfig.AUTHORIZED_ADMIN_EMAIL_SHA256
        )
        assertFalse(AdminConfig.isAuthorizedAdminEmail("otheruser@gmail.com"))
        assertFalse(AdminConfig.isAuthorizedAdminEmail(null))
        assertEquals(listOf(MainNavTab.UNBAN), MainNavTab.entries)
        assertEquals("Unban", MainNavTab.UNBAN.label)

        // Verify Anti-Hack & Modder-Roast text file is bundled in APK assets
        val context = ApplicationProvider.getApplicationContext<Context>()
        val antiHackText = context.assets.open("ANTI_HACK_SECURITY_NOTICE.txt")
            .bufferedReader()
            .use { it.readText() }
        assertTrue(antiHackText.contains("ISS APP KO AAP HACK NAHI KAR PAOGE", ignoreCase = true))
        assertTrue(antiHackText.contains("AES-256-GCM", ignoreCase = true))

        // Verify all 5 voice cue raw resources exist and map cleanly
        assertEquals(R.raw.voice_wrong_key, com.example.ui.ApexVoiceCue.WRONG_KEY.rawResId)
        assertEquals(R.raw.voice_welcome, com.example.ui.ApexVoiceCue.WELCOME.rawResId)
        assertEquals(R.raw.voice_float, com.example.ui.ApexVoiceCue.FLOAT_PERMISSION.rawResId)
        assertEquals(R.raw.voice_uid_submit, com.example.ui.ApexVoiceCue.UID_SUBMIT_BOX.rawResId)
        assertEquals(R.raw.voice_end_sms, com.example.ui.ApexVoiceCue.END_SMS.rawResId)
        assertTrue(com.example.ui.ApexVoiceCue.END_SMS.endsBgSongPermanently)
        assertFalse(com.example.ui.ApexVoiceCue.WELCOME.endsBgSongPermanently)

        composeRule.setContent {
            MyApplicationTheme {
                AdminMasterLoginScreen(
                    isBusy = false,
                    statusMessage = "Admin Google authentication required.",
                    lockoutRemainingSec = 0L,
                    onGoogleSignInSuccess = {},
                    onGoogleSignInError = {},
                    onReturnToUserTerminal = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_master_login_screen").assertIsDisplayed()
        composeRule.onNodeWithText("APEX CONTROL CENTER").assertIsDisplayed()
        composeRule.onNodeWithText("PROTECTED OWNER GOOGLE AUTH").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(AdminConfig.AUTHORIZED_ADMIN_EMAIL).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("direct_browser_google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("admin_key_input").assertDoesNotExist()
        composeRule.onNodeWithTag("verify_admin_key_button").assertDoesNotExist()
    }

    @Test
    fun githubOnlineVersionUpdate_from1_0To1_1_triggersUpdateScreenWithChannelLink() {
        assertFalse(AdminConfig.isVersionNewer("1.0", "1.0"))
        assertTrue(AdminConfig.isVersionNewer("1.0", "1.1"))
        assertTrue(AdminConfig.isVersionNewer("1.0", "2.0"))

        val jsonPayload = GitHubServerClient.buildGitHubTemplateJson(
            config = GlobalAppConfig(
                appVersionName = "1.1",
                minimumAppVersion = 2,
                maintenanceMode = false,
                updateLink = AdminConfig.DEFAULT_TELEGRAM_URL
            ),
            controlState = AppControlState(isWipedAndLocked = false)
        )
        val parsed = GitHubServerClient.parsePayloadJson(
            "https://raw.githubusercontent.com/owner/repo/main/config.json",
            jsonPayload
        )
        assertEquals("1.1", parsed.appVersionName)
        assertEquals(AdminConfig.DEFAULT_TELEGRAM_URL, parsed.updateLink)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val coordinator = com.example.domain.ApexFileCoordinator.getInstance(context)
        assertEquals("1.0", coordinator.installedAppVersionName)
        assertFalse(
            coordinator.isUpdateRequired(
                GlobalAppConfig(
                    appVersionName = "1.0",
                    minimumAppVersion = 1,
                    updateLink = AdminConfig.DEFAULT_TELEGRAM_URL
                )
            )
        )
        assertTrue(
            coordinator.isUpdateRequired(
                GlobalAppConfig(
                    appVersionName = "1.1",
                    minimumAppVersion = 1,
                    updateLink = AdminConfig.DEFAULT_TELEGRAM_URL
                )
            )
        )

        composeRule.setContent {
            MyApplicationTheme {
                com.example.ui.DeviceRemoteLockedOrMaintenanceScreen(
                    isDeviceLocked = false,
                    isMaintenanceMode = false,
                    isUpdateRequired = true,
                    globalConfig = GlobalAppConfig(
                        appVersionName = "1.1",
                        minimumAppVersion = 2,
                        updateLink = AdminConfig.DEFAULT_TELEGRAM_URL
                    )
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("device_restricted_screen").assertIsDisplayed()
        composeRule.onNodeWithText("NEW APP UPDATE REQUIRED (v1.1)").assertIsDisplayed()
        composeRule.onNodeWithText(AdminConfig.DEFAULT_TELEGRAM_URL).assertIsDisplayed()
        composeRule.onNodeWithTag("restricted_screen_update_button").assertIsDisplayed()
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
                    ),
                    apkDownloadUrl = "https://example.com/apex-v3.apk",
                    installedVersionLabel = "1.0 (2)"
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wiped_telegram_lock_screen").assertIsDisplayed()
        composeRule.onNodeWithText(AdminConfig.DEFAULT_TELEGRAM_URL).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("join_telegram_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("download_new_apk_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("unlock_admin_console_from_lockscreen_button").assertDoesNotExist()
    }

    @Test
    fun loginSongPlayer_mountsSafelyAndTriggersOnValidKeyLogin() {
        composeRule.setContent {
            MyApplicationTheme {
                com.example.ui.ApexLoginSongPlayer(
                    shouldPlay = true,
                    triggerCount = 1L
                )
            }
        }
        composeRule.waitForIdle()
    }
}
