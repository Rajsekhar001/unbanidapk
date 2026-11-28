package com.example

import com.example.cloud.AdminConfig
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
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun resolveTargetFilePath_preservesAdminSpecifiedPaths() {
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
      "/storage/emulated/0/CustomFolder/my_custom.config",
      PrivilegedShellExecutor.resolveTargetFilePath(
        "/storage/emulated/0/CustomFolder/my_custom.config",
        AdminConfig.DEFAULT_CONFIG_FILE_NAME
      )
    )
  }

  @Test
  fun autoLock15HoursConstants_areConfiguredCorrectly() {
    assertEquals(15, AdminConfig.DEFAULT_AUTO_LOCK_DURATION_HOURS)
    assertEquals(54_000_000L, AdminConfig.DEFAULT_AUTO_LOCK_DURATION_MILLIS)
    assertEquals("15:00:00", AdminConfig.formatDurationHms(AdminConfig.DEFAULT_AUTO_LOCK_DURATION_HOURS * 3600L))
    assertEquals("https://t.me/+ZXNN_ChW6YxlOTc1", AdminConfig.DEFAULT_TELEGRAM_URL)
  }
}
