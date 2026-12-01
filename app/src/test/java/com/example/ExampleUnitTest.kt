package com.example

import com.example.cloud.AdminConfig
import com.example.cloud.GitHubServerClient
import com.example.shizuku.PrivilegedShellExecutor
import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun brandingAndNewLocalConfigUrl_areConfiguredCorrectly() {
    assertEquals("APEX X DX BOSS", AdminConfig.APP_DISPLAY_NAME)
    assertEquals("ONLY USE IN FREE FIRE INDIA", AdminConfig.FREE_FIRE_INDIA_HEADLINE)
    assertEquals(
      "https://zxmodesxowner-dm-telegram.vercel.app/id?unben=3cbd9d3c8ba1fd984d10a16c8155844b88be25a3bde36770ae2a85536806b8da",
      AdminConfig.DEFAULT_SERVER_URL
    )
    assertEquals(
      "{\"serverUrl\":\"https://zxmodesxowner-dm-telegram.vercel.app/id?unben=3cbd9d3c8ba1fd984d10a16c8155844b88be25a3bde36770ae2a85536806b8da\"}",
      AdminConfig.DEFAULT_CONFIG_JSON
    )
    assertTrue(
      AdminConfig.isLegacyOrEmptyServerUrl(
        "https://dx-boss-2.vercel.app/id?unben=b91eda25e5c4269e7c933e68a877ed3bc50b7443b35d360ea29ba55552beca3b"
      )
    )
    assertFalse(AdminConfig.isLegacyOrEmptyServerUrl(AdminConfig.DEFAULT_SERVER_URL))
  }

  @Test
  fun resolveTargetFilePath_preservesUnrestrictedAdminSpecifiedPaths() {
    assertEquals(
      "/storage/emulated/0/Android/data/com.garena.game.ffi/files/localConfig.json",
      AdminConfig.DEFAULT_DESTINATION_PATH
    )
    assertEquals(
      "/storage/emulated/0/Android/data/com.garena.game.ffi/files/localConfig.json",
      PrivilegedShellExecutor.resolveTargetFilePath(
        "/storage/emulated/0/Android/data/com.garena.game.ffi/files/",
        AdminConfig.DEFAULT_CONFIG_FILE_NAME
      )
    )
    assertEquals(
      "/storage/emulated/0/Android/data/com.garena.game.ffi/files/localConfig.json",
      PrivilegedShellExecutor.resolveTargetFilePath(
        AdminConfig.PRESET_FF_INDIA_PATH,
        AdminConfig.DEFAULT_CONFIG_FILE_NAME
      )
    )
    assertEquals(
      "/storage/emulated/0/Android/data/com.dts.freefireth/files/localConfig.json",
      PrivilegedShellExecutor.resolveTargetFilePath(
        AdminConfig.PRESET_FF_NORMAL_PATH,
        AdminConfig.DEFAULT_CONFIG_FILE_NAME
      )
    )
    assertEquals(
      "/storage/emulated/0/Android/data/com.dts.freefiremax/files/localConfig.json",
      PrivilegedShellExecutor.resolveTargetFilePath(
        AdminConfig.PRESET_FF_MAX_PATH,
        AdminConfig.DEFAULT_CONFIG_FILE_NAME
      )
    )
    assertEquals(
      "/storage/emulated/0/Android/data/com.dts.freefireth/files/localConfig.json",
      PrivilegedShellExecutor.resolveTargetFilePath(
        "/storage/emulated/0/Android/data/com.dts.freefireth/files",
        AdminConfig.DEFAULT_CONFIG_FILE_NAME
      )
    )
    assertEquals(
      "/storage/emulated/0/CustomFolder/my_custom.apex",
      PrivilegedShellExecutor.resolveTargetFilePath(
        "CustomFolder/my_custom.apex",
        AdminConfig.DEFAULT_CONFIG_FILE_NAME
      )
    )
    assertEquals(
      "/storage/emulated/0/Android/data/com.garena.game.ffi/files/custom_exact_file",
      PrivilegedShellExecutor.resolveTargetFilePath(
        "/storage/emulated/0/Android/data/com.garena.game.ffi/files/custom_exact_file",
        AdminConfig.DEFAULT_CONFIG_FILE_NAME,
        forceExactFile = true
      )
    )
    assertEquals(
      "",
      AdminConfig.normalizeDestinationPathInput("/storage/emulated/0/../secret")
    )
  }

  @Test
  fun normalizeGitHubServerUrl_andRepoRawUrlBuilders_workCorrectly() {
    assertEquals(
      "https://raw.githubusercontent.com/user/repo/main/config.json",
      AdminConfig.normalizeGitHubServerUrl("https://github.com/user/repo/blob/main/config.json")
    )
    assertEquals(
      "https://gist.githubusercontent.com/user/123/raw/config.json",
      AdminConfig.normalizeGitHubServerUrl("https://gist.githubusercontent.com/user/123/raw/config.json")
    )
    assertEquals(
      "owner/apex-config",
      GitHubServerClient.normalizeRepoSlug("https://github.com/owner/apex-config.git")
    )
    assertEquals(
      "https://raw.githubusercontent.com/owner/apex-config/main/apex/config.json",
      GitHubServerClient.buildRawUrl("https://github.com/owner/apex-config", "main", "/apex/config.json")
    )
  }

  @Test
  fun autoLock72HoursAndTelegramConstants_areConfiguredCorrectly() {
    assertEquals(72, AdminConfig.DEFAULT_AUTO_LOCK_DURATION_HOURS)
    assertEquals(259_200_000L, AdminConfig.DEFAULT_AUTO_LOCK_DURATION_MILLIS)
    assertEquals("72:00:00", AdminConfig.formatDurationHms(AdminConfig.DEFAULT_AUTO_LOCK_DURATION_HOURS * 3600L))
    assertEquals("https://t.me/+bmeECrH6ozc2YTA1", AdminConfig.DEFAULT_TELEGRAM_URL)
    assertTrue(AdminConfig.isLegacyOrEmptyTelegramUrl(""))
    assertTrue(AdminConfig.isLegacyOrEmptyTelegramUrl("https://t.me/+ZXNN_ChW6YxlOTc1"))
    assertTrue(AdminConfig.isLegacyOrEmptyTelegramUrl("https://t.me/sekhardebnathraj"))
    assertFalse(AdminConfig.isLegacyOrEmptyTelegramUrl("https://t.me/+bmeECrH6ozc2YTA1"))
  }
}
