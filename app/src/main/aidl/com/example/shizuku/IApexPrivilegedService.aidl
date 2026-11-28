package com.example.shizuku;

import android.os.ParcelFileDescriptor;

interface IApexPrivilegedService {
    void destroy() = 16777114;

    int getPrivilegedUid() = 1;

    String inspectPathJson(String targetPath, String fileName, long requiredBytes) = 2;

    String copyFromDescriptorJson(
        in ParcelFileDescriptor sourceFd,
        String targetFilePath,
        String expectedSha256,
        boolean allowOverwrite,
        boolean createMissingDirs
    ) = 3;

    String deleteManagedFileJson(
        String targetFilePath,
        String expectedSha256,
        long expectedSizeBytes
    ) = 4;
}
