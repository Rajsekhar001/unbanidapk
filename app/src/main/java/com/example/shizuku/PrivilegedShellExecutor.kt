package com.example.shizuku

import com.example.cloud.AdminConfig
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import rikka.shizuku.Shizuku

/**
 * Multi-Engine Privileged File Executor that executes real file inspect, copy (paste), and delete
 * operations using:
 * 1. Shizuku Remote Process (`Shizuku.newProcess(arrayOf("sh", "-c", script), null, null)`) — instant binary-safe stdin stream.
 * 2. Root Shell (`su -mm -c` / `su -c`) — master mount namespace Root execution for rooted devices.
 * 3. Shizuku AIDL `UserService` (`IApexPrivilegedService`) — Binder ParcelFileDescriptor IPC across all mount aliases.
 * 4. Standard Java File I/O fallback — for standard accessible directories.
 *
 * Automatically resolves Android 11–16 mount namespace aliases (`/storage/emulated/0`,
 * `/mnt/pass_through/0/emulated/0`, `/mnt/user/0/emulated/0`, `/data/media/0`, `/sdcard`).
 */
object PrivilegedShellExecutor {

    data class ShellExecutionResult(
        val exitCode: Int,
        val stdout: String,
        val stderr: String,
        val engineUsed: String
    ) {
        val isSuccess: Boolean
            get() = exitCode == 0
    }

    /**
     * Generates all candidate mount alias paths for an Android storage path so that
     * Android 11–16 FUSE / mount namespace restrictions on `/storage/emulated/0/Android/data/...`
     * are bypassed via `/mnt/pass_through/0/emulated/0/...`, `/mnt/user/0/emulated/0/...`,
     * or `/data/media/0/...`.
     */
    fun candidateMountPaths(originalFilePath: String): List<String> {
        val normalized = originalFilePath.trim().replace(Regex("/+"), "/")
        val prefixes = listOf(
            "/storage/emulated/0/",
            "/sdcard/",
            "/mnt/sdcard/",
            "/mnt/pass_through/0/emulated/0/",
            "/mnt/user/0/emulated/0/",
            "/data/media/0/"
        )

        var relativeSuffix: String? = null
        for (prefix in prefixes) {
            if (normalized.startsWith(prefix)) {
                relativeSuffix = normalized.removePrefix(prefix)
                break
            }
        }

        if (relativeSuffix == null) {
            return listOf(normalized)
        }

        val candidates = LinkedHashSet<String>()
        candidates.add("/storage/emulated/0/$relativeSuffix")
        candidates.add("/mnt/pass_through/0/emulated/0/$relativeSuffix")
        candidates.add("/mnt/user/0/emulated/0/$relativeSuffix")
        candidates.add("/data/media/0/$relativeSuffix")
        candidates.add("/sdcard/$relativeSuffix")
        return candidates.toList()
    }

    /**
     * Resolves an Admin-configured or user destination path (any folder or file path) + default file name
     * into the full target file path.
     */
    fun resolveTargetFilePath(
        rawDestinationPath: String,
        sourceFileName: String,
        forceExactFile: Boolean = false
    ): String {
        val safeName = sourceFileName.trim().ifBlank { "deployed_file.bin" }
        val normalized = AdminConfig.normalizeDestinationPathInput(rawDestinationPath)
        if (normalized.isEmpty()) return "/storage/emulated/0/Download/$safeName"

        if (normalized.endsWith("/")) {
            return normalized.trimEnd('/') + "/" + safeName
        }

        if (forceExactFile || sourceFileName == AdminConfig.EXACT_FILE_SERVICE_MARKER) {
            return normalized
        }

        val lastSegment = normalized.substringAfterLast('/')
        if (lastSegment.equals(safeName, ignoreCase = true)) {
            return normalized
        }

        val knownDirNames = setOf(
            "files", "cache", "shared_prefs", "databases", "download", "downloads",
            "documents", "android", "data", "obb", "media", "dcim", "pictures",
            "music", "movies", "0", "sdcard", "emulated", "tmp"
        )
        if (lastSegment.lowercase() in knownDirNames) {
            return "$normalized/$safeName"
        }

        val knownPackagePrefixes = listOf(
            "com.", "org.", "net.", "io.", "app.", "android.", "dts."
        )
        val dotCount = lastSegment.count { it == '.' }
        val ext = lastSegment.substringAfterLast('.', "").lowercase()
        val commonConfigDataExts = setOf(
            "txt", "json", "xml", "png", "jpg", "jpeg", "webp", "gif", "zip", "rar", "7z",
            "apk", "obb", "so", "cfg", "ini", "conf", "config", "yaml", "yml", "properties",
            "dat", "bin", "pak", "lua", "sh", "db", "pdf", "mp3", "mp4", "bytes", "asset",
            "sav", "bak", "enc", "log"
        )
        val looksLikePackageFolder = dotCount >= 2 &&
            knownPackagePrefixes.any { lastSegment.lowercase().startsWith(it) } &&
            ext !in commonConfigDataExts

        if (looksLikePackageFolder) {
            return "$normalized/$safeName"
        }

        val isExplicitFile = lastSegment.contains('.') &&
            !lastSegment.startsWith('.') &&
            ext.length in 1..15 &&
            ext.all { it.isLetterOrDigit() || it == '_' }

        return if (isExplicitFile) {
            normalized
        } else {
            "$normalized/$safeName"
        }
    }

    /**
     * Checks if Root (`su`) is available and granted on the device.
     */
    fun checkRootAccess(): Boolean {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
            val output = process.inputStream.bufferedReader().use { it.readText() }
            val code = process.waitFor()
            code == 0 && output.contains("uid=0")
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Opens a privileged shell process via Shizuku's `newProcess` API executing `sh -c <script>`.
     * Because the script is passed via `-c`, `stdin` is 100% dedicated to raw binary file streaming.
     */
    private fun startShizukuScriptProcess(script: String): Process? {
        return try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            method.isAccessible = true
            method.invoke(null, arrayOf("sh", "-c", script), null, null) as? Process
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Copies (pastes) `stagedSourceFile` to `targetFilePath` in a single binary-safe stream,
     * automatically trying all Android mount aliases and escalating to `su -mm` if needed.
     */
    fun copyFileWithPrivilegedShell(
        stagedSourceFile: File,
        targetFilePath: String,
        createMissingDirs: Boolean,
        preferRootSu: Boolean
    ): ShellExecutionResult {
        val bytes = try {
            FileInputStream(stagedSourceFile).use { it.readBytes() }
        } catch (t: Throwable) {
            return ShellExecutionResult(
                exitCode = -1,
                stdout = "",
                stderr = "Unable to read source data.",
                engineUsed = "NONE"
            )
        }
        return try {
            copyBytesWithPrivilegedShell(
                payloadBytes = bytes,
                targetFilePath = targetFilePath,
                createMissingDirs = createMissingDirs,
                preferRootSu = preferRootSu
            )
        } finally {
            java.util.Arrays.fill(bytes, 0.toByte())
        }
    }

    /**
     * Streams decrypted `payloadBytes` directly from memory into the privileged process `stdin`
     * to `targetFilePath` without writing plaintext staging files to external storage.
     */
    fun copyBytesWithPrivilegedShell(
        payloadBytes: ByteArray,
        targetFilePath: String,
        createMissingDirs: Boolean,
        preferRootSu: Boolean
    ): ShellExecutionResult {
        val candidates = candidateMountPaths(targetFilePath)
        val tmpBridgePath = "/data/local/tmp/.apex_stage_${System.currentTimeMillis()}_${(1000..9999).random()}"
        val qBridge = shellQuote(tmpBridgePath)

        val script = buildString {
            // 1. Read raw binary stdin into privileged /data/local/tmp buffer (never external storage)
            append("STAGE_FILE=$qBridge\n")
            append("cat > \"\$STAGE_FILE\" 2>/dev/null || true\n")
            append("chmod 600 \"\$STAGE_FILE\" 2>/dev/null || true\n")
            append("COPIED_PATH=\"\"\n")

            // 2. Try copying to each mount alias candidate
            for (candidate in candidates) {
                val parentDir = File(candidate).parent ?: "/"
                val qCandidate = shellQuote(candidate)
                val qParent = shellQuote(parentDir)
                append("if [ -z \"\$COPIED_PATH\" ] && [ -s \"\$STAGE_FILE\" ]; then\n")
                if (createMissingDirs) {
                    append("  mkdir -p $qParent 2>/dev/null || true\n")
                }
                append("  if cp -f \"\$STAGE_FILE\" $qCandidate 2>/dev/null || cat \"\$STAGE_FILE\" > $qCandidate 2>/dev/null; then\n")
                append("    chmod 664 $qCandidate 2>/dev/null || true\n")
                append("    if [ -f $qCandidate ]; then\n")
                append("      COPIED_PATH=$qCandidate\n")
                append("    fi\n")
                append("  fi\n")
                append("fi\n")
            }

            // 3. If still not copied and `su` exists inside the environment, escalate with `su -mm -c`
            val primaryParent = shellQuote(File(candidates.first()).parent ?: "/")
            append("if [ -z \"\$COPIED_PATH\" ] && [ -s \"\$STAGE_FILE\" ] && command -v su >/dev/null 2>&1; then\n")
            append("  for T_PATH in ")
            candidates.forEach { append("${shellQuote(it)} ") }
            append("; do\n")
            append("    T_DIR=\$(dirname \"\$T_PATH\")\n")
            append("    su -mm -c \"mkdir -p '\$T_DIR' && cp -f '\$STAGE_FILE' '\$T_PATH' && chmod 664 '\$T_PATH'\" 2>/dev/null || ")
            append("    su -c \"mkdir -p '\$T_DIR' && cp -f '\$STAGE_FILE' '\$T_PATH' && chmod 664 '\$T_PATH'\" 2>/dev/null || true\n")
            append("    if [ -f \"\$T_PATH\" ]; then COPIED_PATH=\"\$T_PATH\"; break; fi\n")
            append("  done\n")
            append("fi\n")

            append("rm -f \"\$STAGE_FILE\" 2>/dev/null || true\n")
            append("if [ -n \"\$COPIED_PATH\" ]; then\n")
            append("  echo \"APEX_OK:\$COPIED_PATH\"\n")
            append("  exit 0\n")
            append("else\n")
            append("  echo \"Cannot write to $primaryParent (check Shizuku / Root authorization or Android 14+ restricted mount).\" >&2\n")
            append("  exit 13\n")
            append("fi\n")
        }

        val shellRes = executeScriptWithStdinBytes(
            script = script,
            stdinBytes = payloadBytes,
            preferRootSu = preferRootSu
        )
        if (shellRes.isSuccess) return shellRes

        // 4. Final Java File I/O fallback for standard accessible storage paths
        for (candidate in candidates) {
            try {
                val destFile = File(candidate)
                val parent = destFile.parentFile
                if (parent != null && !parent.exists() && createMissingDirs) {
                    parent.mkdirs()
                }
                FileOutputStream(destFile).use { output ->
                    output.write(payloadBytes)
                    output.fd.sync()
                }
                if (destFile.exists() && destFile.length() == payloadBytes.size.toLong()) {
                    return ShellExecutionResult(
                        exitCode = 0,
                        stdout = "APEX_OK:${destFile.absolutePath}",
                        stderr = "",
                        engineUsed = "DIRECT_IO"
                    )
                }
            } catch (_: Throwable) {
            }
        }

        return shellRes
    }

    /**
     * Deletes a target file across all candidate mount paths using Shizuku shell, Root `su -mm`,
     * and direct File I/O fallback. Never deletes directories.
     */
    fun deleteFileWithPrivilegedShell(
        targetFilePath: String,
        preferRootSu: Boolean
    ): ShellExecutionResult {
        val candidates = candidateMountPaths(targetFilePath)

        // Also attempt direct Java delete first on standard paths
        var directDeleted = false
        for (candidate in candidates) {
            try {
                val f = File(candidate)
                if (f.exists() && f.isFile && f.delete()) {
                    directDeleted = true
                }
            } catch (_: Throwable) {
            }
        }

        val script = buildString {
            append("DELETED_ANY=${if (directDeleted) 1 else 0}\n")
            append("FOUND_ANY=${if (directDeleted) 1 else 0}\n")
            for (candidate in candidates) {
                val qCandidate = shellQuote(candidate)
                append("if [ -f $qCandidate ] || [ -L $qCandidate ]; then\n")
                append("  FOUND_ANY=1\n")
                append("  if rm -f $qCandidate 2>/dev/null && [ ! -e $qCandidate ]; then\n")
                append("    DELETED_ANY=1\n")
                append("  fi\n")
                append("fi\n")
            }

            append("if [ \"\$DELETED_ANY\" -eq 0 ] && command -v su >/dev/null 2>&1; then\n")
            append("  for T_PATH in ")
            candidates.forEach { append("${shellQuote(it)} ") }
            append("; do\n")
            append("    su -mm -c \"rm -f '\$T_PATH'\" 2>/dev/null || su -c \"rm -f '\$T_PATH'\" 2>/dev/null || true\n")
            append("    if [ ! -e \"\$T_PATH\" ]; then DELETED_ANY=1; fi\n")
            append("  done\n")
            append("fi\n")

            append("if [ \"\$DELETED_ANY\" -eq 1 ]; then\n")
            append("  echo \"APEX_DELETED\"\n")
            append("  exit 0\n")
            append("elif [ \"\$FOUND_ANY\" -eq 0 ]; then\n")
            append("  echo \"APEX_ALREADY_GONE\"\n")
            append("  exit 0\n")
            append("else\n")
            append("  echo \"Permission denied deleting target file.\" >&2\n")
            append("  exit 13\n")
            append("fi\n")
        }

        val res = executeScriptWithStdinBytes(
            script = script,
            stdinBytes = null,
            preferRootSu = preferRootSu
        )
        if (res.isSuccess || directDeleted) {
            return ShellExecutionResult(0, "APEX_DELETED", "", res.engineUsed.ifBlank { "DIRECT_IO" })
        }
        return res
    }

    /**
     * Inspects a target file path via Shizuku/Root shell without false Java File.canWrite() blocks.
     */
    fun inspectPathWithPrivilegedShell(
        targetFilePath: String,
        preferRootSu: Boolean
    ): ShellExecutionResult {
        val candidates = candidateMountPaths(targetFilePath)
        val script = buildString {
            append("FOUND_DIR=0\n")
            append("FOUND_FILE=0\n")
            append("FILE_SIZE=0\n")
            for (candidate in candidates) {
                val parentDir = File(candidate).parent ?: "/"
                val qCandidate = shellQuote(candidate)
                val qParent = shellQuote(parentDir)
                append("if [ -d $qParent ]; then FOUND_DIR=1; fi\n")
                append("if [ -f $qCandidate ]; then\n")
                append("  FOUND_FILE=1\n")
                append("  FILE_SIZE=\$(wc -c < $qCandidate 2>/dev/null || echo 0)\n")
                append("fi\n")
            }
            append("echo \"DIR=\$FOUND_DIR;FILE=\$FOUND_FILE;SIZE=\$FILE_SIZE\"\n")
            append("exit 0\n")
        }

        return executeScriptWithStdinBytes(
            script = script,
            stdinBytes = null,
            preferRootSu = preferRootSu
        )
    }

    private fun executeScriptWithStdinBytes(
        script: String,
        stdinBytes: ByteArray?,
        preferRootSu: Boolean
    ): ShellExecutionResult {
        if (preferRootSu) {
            runWithRootSuBytes(script, stdinBytes)?.let {
                if (it.isSuccess) return it
            }
        }

        runWithShizukuProcessBytes(script, stdinBytes)?.let { shizukuRes ->
            if (shizukuRes.isSuccess) return shizukuRes
            // Automatic fallback to Root `su` if Shizuku shell was denied by Android 14+ FUSE
            runWithRootSuBytes(script, stdinBytes)?.let { rootRes ->
                if (rootRes.isSuccess) return rootRes
            }
            return shizukuRes
        }

        runWithRootSuBytes(script, stdinBytes)?.let {
            return it
        }

        return ShellExecutionResult(
            exitCode = -1,
            stdout = "",
            stderr = "Neither Shizuku nor Root shell is currently active.",
            engineUsed = "NONE"
        )
    }

    private fun runWithShizukuProcessBytes(script: String, stdinBytes: ByteArray?): ShellExecutionResult? {
        val proc = startShizukuScriptProcess(script) ?: return null
        return try {
            streamStdinBytesAndWait(proc, stdinBytes, "SHIZUKU_SHELL")
        } catch (t: Throwable) {
            ShellExecutionResult(-1, "", t.message ?: "Shizuku shell error", "SHIZUKU_SHELL")
        }
    }

    private fun runWithRootSuBytes(script: String, stdinBytes: ByteArray?): ShellExecutionResult? {
        for (suArgs in listOf(
            arrayOf("su", "-mm", "-c", script),
            arrayOf("su", "-c", script)
        )) {
            try {
                val proc = Runtime.getRuntime().exec(suArgs)
                val res = streamStdinBytesAndWait(proc, stdinBytes, "ROOT_SU")
                if (res.isSuccess) return res
            } catch (_: Throwable) {
            }
        }
        return null
    }

    private fun streamStdinBytesAndWait(
        process: Process,
        stdinBytes: ByteArray?,
        engineName: String
    ): ShellExecutionResult {
        try {
            process.outputStream.use { os: OutputStream ->
                if (stdinBytes != null && stdinBytes.isNotEmpty()) {
                    os.write(stdinBytes)
                    os.flush()
                }
            }
        } catch (_: Throwable) {
            // Stream closed early if process exited
        }

        val stdout = try {
            process.inputStream.bufferedReader().use { it.readText().trim() }
        } catch (_: Throwable) {
            ""
        }
        val stderr = try {
            process.errorStream.bufferedReader().use { it.readText().trim() }
        } catch (_: Throwable) {
            ""
        }
        val exitCode = try {
            process.waitFor()
        } catch (_: Throwable) {
            -1
        }
        return ShellExecutionResult(
            exitCode = exitCode,
            stdout = stdout,
            stderr = stderr,
            engineUsed = engineName
        )
    }

    fun shellQuote(value: String): String {
        return "'" + value.replace("'", "'\"'\"'") + "'"
    }
}
