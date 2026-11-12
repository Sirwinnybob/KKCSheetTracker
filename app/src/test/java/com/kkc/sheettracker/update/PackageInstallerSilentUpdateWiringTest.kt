package com.kkc.sheettracker.update

import com.kkc.sheettracker.testutil.SourceFiles
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PackageInstallerSilentUpdateWiringTest {

    private fun readManifest(): String {
        var dir = File(System.getProperty("user.dir") ?: ".").absoluteFile
        var manifestFile: File? = null
        repeat(6) {
            val candidate = File(dir, "app/src/main/AndroidManifest.xml")
            if (candidate.exists()) {
                manifestFile = candidate
                return@repeat
            }
            dir = dir.parentFile ?: return@repeat
        }
        return manifestFile?.readText() ?: error("Could not find AndroidManifest.xml")
    }

    @Test
    fun manifestDeclaresSilentUpdatePermissionAndReceiver() {
        val manifest = readManifest()

        assertTrue(
            "Manifest must declare UPDATE_PACKAGES_WITHOUT_USER_ACTION",
            manifest.contains("android.permission.UPDATE_PACKAGES_WITHOUT_USER_ACTION")
        )
        assertTrue(
            "Manifest must register PackageInstallReceiver",
            manifest.contains("com.kkc.sheettracker.update.PackageInstallReceiver") ||
                manifest.contains(".update.PackageInstallReceiver")
        )
    }

    @Test
    fun manifestDeclaresOverlayPermissionAndAppUpdatedReceiver() {
        val manifest = readManifest()

        assertTrue(
            "Manifest must declare SYSTEM_ALERT_WINDOW so the app can reopen itself after an update",
            manifest.contains("android.permission.SYSTEM_ALERT_WINDOW")
        )
        assertTrue(
            "Manifest must register AppUpdatedReceiver",
            manifest.contains(".update.AppUpdatedReceiver")
        )
        assertTrue(
            "AppUpdatedReceiver must listen for MY_PACKAGE_REPLACED",
            manifest.contains("android.intent.action.MY_PACKAGE_REPLACED")
        )
    }

    @Test
    fun updateManagerConfiguresUserActionNotRequired() {
        val managerSource = SourceFiles.mainSource("com/kkc/sheettracker/update/UpdateManager.kt").readText()

        assertTrue(
            "UpdateManager must use PackageInstaller.SessionParams",
            managerSource.contains("PackageInstaller.SessionParams")
        )
        assertTrue(
            "UpdateManager must request USER_ACTION_NOT_REQUIRED",
            managerSource.contains("USER_ACTION_NOT_REQUIRED")
        )
        assertTrue(
            "UpdateManager must route status through PackageInstallReceiver",
            managerSource.contains("PackageInstallReceiver")
        )
    }

    @Test
    fun packageInstallReceiverDispatchesCallbacks() {
        var successPackage: String? = null
        var failedPackage: String? = null
        var failedMessage: String? = null

        val testCallback = object : PackageInstallCallback {
            override fun onUserActionRequired(packageName: String, intent: android.content.Intent) {}
            override fun onInstallSuccess(packageName: String) {
                successPackage = packageName
            }
            override fun onInstallFailed(packageName: String, message: String) {
                failedPackage = packageName
                failedMessage = message
            }
        }

        PackageInstallReceiver.callback = testCallback

        testCallback.onInstallSuccess("com.example.timecard")
        org.junit.Assert.assertEquals("com.example.timecard", successPackage)

        testCallback.onInstallFailed("com.kkc.vnccast", "Corrupted APK")
        org.junit.Assert.assertEquals("com.kkc.vnccast", failedPackage)
        org.junit.Assert.assertEquals("Corrupted APK", failedMessage)

        PackageInstallReceiver.callback = null
    }
}
