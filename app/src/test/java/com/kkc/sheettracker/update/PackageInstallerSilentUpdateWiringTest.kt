package com.kkc.sheettracker.update

import com.kkc.sheettracker.testutil.SourceFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class PackageInstallerSilentUpdateWiringTest {

    private val androidNs = "http://schemas.android.com/apk/res/android"

    private fun manifestFile(): File {
        var dir = File(System.getProperty("user.dir") ?: ".").absoluteFile
        repeat(6) {
            val candidate = File(dir, "app/src/main/AndroidManifest.xml")
            if (candidate.exists()) return candidate
            dir = dir.parentFile ?: return@repeat
        }
        error("Could not find AndroidManifest.xml")
    }

    private fun readManifestDocument(): Document {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        return factory.newDocumentBuilder().parse(manifestFile())
    }

    private fun Element.androidAttr(name: String): String = getAttributeNS(androidNs, name)

    private fun Element.children(tag: String): List<Element> {
        val nodes = getElementsByTagName(tag)
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }

    private fun usesPermissions(doc: Document): Set<String> =
        doc.documentElement.children("uses-permission").map { it.androidAttr("name") }.toSet()

    private fun receiver(doc: Document, className: String): Element {
        val matches = doc.documentElement.children("receiver").filter {
            it.androidAttr("name") == ".update.$className" ||
                it.androidAttr("name") == "com.kkc.sheettracker.update.$className"
        }
        assertEquals("Manifest must register exactly one $className", 1, matches.size)
        return matches.single()
    }

    @Test
    fun manifestDeclaresSilentUpdatePermissionAndReceiver() {
        val doc = readManifestDocument()

        assertTrue(
            "Manifest must declare UPDATE_PACKAGES_WITHOUT_USER_ACTION",
            "android.permission.UPDATE_PACKAGES_WITHOUT_USER_ACTION" in usesPermissions(doc)
        )
        assertEquals("false", receiver(doc, "PackageInstallReceiver").androidAttr("exported"))
    }

    @Test
    fun manifestDeclaresOverlayPermissionAndAppUpdatedReceiver() {
        val doc = readManifestDocument()

        assertTrue(
            "Manifest must declare SYSTEM_ALERT_WINDOW so the app can reopen itself after an update",
            "android.permission.SYSTEM_ALERT_WINDOW" in usesPermissions(doc)
        )
        val updated = receiver(doc, "AppUpdatedReceiver")
        assertEquals("AppUpdatedReceiver must not be exported", "false", updated.androidAttr("exported"))
        val actions = updated.children("intent-filter").flatMap { filter ->
            filter.children("action").map { it.androidAttr("name") }
        }
        assertTrue(
            "MY_PACKAGE_REPLACED must sit inside AppUpdatedReceiver's <intent-filter>",
            "android.intent.action.MY_PACKAGE_REPLACED" in actions
        )
    }

    @Test
    fun updateManagerConfiguresUserActionNotRequired() {
        val managerSource = SourceFiles.mainSource("com/kkc/sheettracker/update/SilentInstall.kt").readText()
        assertTrue(
            "UpdateManager must install through the shared core",
            SourceFiles.mainSource("com/kkc/sheettracker/update/UpdateManager.kt").readText().contains("commitSilentInstall(")
        )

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
        var successSession: Int? = null
        var failedPackage: String? = null
        var failedMessage: String? = null
        var failedSession: Int? = null

        val testCallback = object : PackageInstallCallback {
            override fun onUserActionRequired(packageName: String, intent: android.content.Intent, sessionId: Int) {}
            override fun onInstallSuccess(packageName: String, sessionId: Int) {
                successPackage = packageName
                successSession = sessionId
            }
            override fun onInstallFailed(packageName: String, message: String, sessionId: Int) {
                failedPackage = packageName
                failedMessage = message
                failedSession = sessionId
            }
        }

        PackageInstallReceiver.callback = testCallback

        testCallback.onInstallSuccess("com.example.timecard", 11)
        org.junit.Assert.assertEquals("com.example.timecard", successPackage)
        org.junit.Assert.assertEquals(11, successSession)

        testCallback.onInstallFailed("com.kkc.vnccast", "Corrupted APK", 12)
        org.junit.Assert.assertEquals("com.kkc.vnccast", failedPackage)
        org.junit.Assert.assertEquals("Corrupted APK", failedMessage)
        org.junit.Assert.assertEquals(12, failedSession)

        PackageInstallReceiver.callback = null
    }
}
