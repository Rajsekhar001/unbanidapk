# APEX File Manager — Shizuku Privileged File Deployment & Overlay Utility

**APEX File Manager** is a modern Android application built with Kotlin, Jetpack Compose, Room, and the official **Shizuku SDK** (`dev.rikka.shizuku:api` & `dev.rikka.shizuku:provider`). Featuring a dark neon-green cyber-terminal aesthetic inspired by Termux, it allows users to select any file via Android's native Storage Access Framework (SAF), configure and validate a destination path (including Android 11+ restricted `/storage/emulated/0/Android/data/<package>/files/` directories), and deploy or clean up that file from either the main dashboard or a persistent draggable floating overlay switch.

---

## Key Features

1. **Native SAF File Selection & SHA-256 Staging**:
   - Supports TXT, JSON, XML, PNG, JPG, ZIP, and arbitrary files via `ActivityResultContracts.OpenDocument`.
   - Displays the selected file's name, formatted size, MIME type, original storage location, and computed SHA-256 fingerprint.
   - Allows replacing the source file at any time.

2. **Destination Path Editor & Installed App Path Picker**:
   - Includes a monospace destination path editor with one-tap presets and an **Installed App Path Picker** (`Pick Installed App Path`) that queries installed packages and populates `/storage/emulated/0/Android/data/<package>/files/` or `/storage/emulated/0/Android/obb/<package>/`.
   - Validates paths via Shizuku before copying, reporting syntax errors, missing directories, permission errors, and insufficient storage.
   - Prompts for user confirmation before overwriting any existing destination file.

3. **Official Shizuku UserService Integration**:
   - Checks whether the official Shizuku manager (`moe.shizuku.privileged.api`) is installed, running, and authorized.
   - Binds a dedicated AIDL `Shizuku.UserService` (`ApexPrivilegedUserService` / `IApexPrivilegedService.aidl`) running under Shizuku's privileged UID (`2000` ADB shell or `0` root).
   - Transfers file contents across Binder IPC via `ParcelFileDescriptor` and verifies the written file's byte length and SHA-256 digest before reporting success.

4. **Draggable Floating Overlay Switch (Foreground Service)**:
   - Uses `Settings.ACTION_MANAGE_OVERLAY_PERMISSION` and a `specialUse` foreground service (`ApexOverlayService`) to display an always-visible compact card over other apps.
   - **Switch ON**: Verifies source file, destination path, and Shizuku authorization; prevents accidental repeated copies; copies the file via Shizuku; and verifies the written SHA-256 checksum.
   - **Switch OFF**: Cancels any pending operation. If **Auto-remove copied file on OFF** is enabled, verifies that the destination file on disk matches the exact file path, byte size, and SHA-256 created by APEX, asks for confirmation (unless disabled in preferences), and deletes only the managed copy—never touching the user's original source file.

5. **Device-Local Persistence (Room + SharedPreferences)**:
   - Stores all configuration, managed deployment state, and operation history (`COPY`, `AUTO_DELETE`, `MANUAL_DELETE`) locally on-device with zero network uploads.

---

## How to Install & Start Shizuku

### 1. Install Shizuku Manager
Install the official **Shizuku** app (`moe.shizuku.privileged.api`) from Google Play or the official GitHub Releases page (`https://github.com/RikkaApps/Shizuku/releases`).

### 2. Start the Shizuku Service
Choose one of the three supported methods inside the Shizuku app:

- **Option A — Wireless Debugging (Android 11+ / No PC required)**:
  1. Enable **Developer options** and **Wireless debugging** in Android Settings.
  2. Open **Shizuku** and tap **Pairing**.
  3. In Wireless Debugging settings, tap **Pair device with pairing code** and enter the 6-digit code into the Shizuku notification.
  4. Return to Shizuku and tap **Start**.

- **Option B — Connect to a PC via ADB (Android 7.0+)**:
  Run the following command from a computer with `adb` connected:
  ```bash
  adb shell sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh
  ```

- **Option C — Rooted Device**:
  Open Shizuku, choose **Start (for rooted devices)**, and grant superuser permission.

### 3. Grant Authorization to APEX File Manager
1. Launch **APEX File Manager**.
2. In Section `01 SHIZUKU PRIVILEGED ENGINE`, tap **Connect Shizuku**.
3. When the Shizuku permission dialog appears, tap **Allow all the time**.
4. The status badge will turn neon green (`AUTHORIZED • SHIZUKU UID 2000/0`).

---

## Testing File Operations & Floating Overlay

1. **Select a Source File**:
   - Tap **Select File** in Section `02 SOURCE FILE SELECTION` and pick any test file (e.g., `config.json` or `sample.txt`).
   - Verify that the file name, byte size, origin path, and SHA-256 checksum are displayed.

2. **Configure & Validate Destination Path**:
   - In Section `03 DESTINATION PATH & DEPLOYMENT`, enter a path such as `/storage/emulated/0/Download/` or tap **Pick Installed App Path** to select an installed app's `/storage/emulated/0/Android/data/<package>/files/` directory.
   - Tap **Validate Path** to verify write access and available storage via Shizuku.

3. **Test Dashboard Copy & Overwrite Protection**:
   - Tap **Copy Now**. Once completed, the `ACTIVE MANAGED COPY VERIFIED` banner and `06 COPY & DELETION HISTORY LOG` will show the verified SHA-256 checksum.
   - Tap **Copy Now** a second time to verify that the **Confirm File Overwrite** dialog appears before replacing the existing file.

4. **Test the Floating Overlay Switch**:
   - In Section `04 FLOATING OVERLAY SWITCH`, tap **Grant Overlay Permission** and enable "Display over other apps" for APEX File Manager.
   - Return to APEX and tap **Launch Floating Overlay**.
   - Drag the compact floating card anywhere on screen using its top handle.
   - Toggle the switch **ON** to deploy the file, and toggle it **OFF** (with **Auto-remove copied file on Switch OFF** enabled in Section `05`) to test verified cleanup of the managed destination copy.
