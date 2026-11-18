package com.kkc.sheettracker.sync

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.net.HttpURLConnection
import java.net.URL
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

interface SyncController {
    suspend fun isServiceRunning(): Boolean
    fun startService()
    fun stopService()
    suspend fun pauseSync(): Boolean
    suspend fun resumeSync(): Boolean

    /**
     * Visible fallback when the silent START broadcast did not bring Syncthing up: clears any
     * stuck background process and opens the Syncthing app so it starts its own service from the
     * foreground. Returns false when nothing could be launched.
     */
    fun launchApp(): Boolean = false

    /** Brings this app back to the front after [launchApp]. */
    fun returnToForeground() = Unit
}

data class SyncthingIntentConfig(
    val packageName: String = "com.nutomic.syncthingandroid",
    val startAction: String = "com.nutomic.syncthingandroid.action.START",
    val stopAction: String = "com.nutomic.syncthingandroid.action.STOP",
    val includeStoppedPackages: Boolean = true
)

data class SyncthingEndpointConfig(
    val baseUrl: String = "http://127.0.0.1:8384",
    val pingPath: String = "/rest/system/ping",
    val pausePath: String = "/rest/system/pause",
    val resumePath: String = "/rest/system/resume"
)

data class SyncthingNetworkConfig(
    val timeoutMs: Int = 2_000,
    val allowInsecureLocalTls: Boolean = true
)

data class SyncthingWatchdogConfig(
    val intervalMs: Long = 300_000L,
    val autoStartOnFailure: Boolean = true,
    val restartVerificationDelayMs: Long = 2_000L,
    val failureConfirmationWindowMs: Long = 30_000L,
    /** Open the Syncthing app when the silent broadcast fails. Needs "Appear on top" to work from the background. */
    val visibleLaunchOnFailure: Boolean = true,
    /** Minimum gap between visible launches so a wrong API key cannot make Syncthing flash up every check. */
    val visibleLaunchCooldownMs: Long = 900_000L,
    /** How long to wait for the API to answer after a visible launch before giving up. */
    val visibleLaunchTimeoutMs: Long = 10_000L,
    val visibleLaunchPollIntervalMs: Long = 1_000L
)

data class SyncthingRuntimeConfig(
    val intents: SyncthingIntentConfig = SyncthingIntentConfig(),
    val endpoint: SyncthingEndpointConfig = SyncthingEndpointConfig(),
    val network: SyncthingNetworkConfig = SyncthingNetworkConfig(),
    val watchdog: SyncthingWatchdogConfig = SyncthingWatchdogConfig(),
    val apiKey: String = ""
)

fun interface SyncthingConnectionFactory {
    fun open(url: URL): HttpURLConnection
}

object DefaultSyncthingConnectionFactory : SyncthingConnectionFactory {
    override fun open(url: URL): HttpURLConnection {
        return url.openConnection() as HttpURLConnection
    }
}

interface SyncthingCommandSender {
    fun sendCommand(action: String, config: SyncthingIntentConfig)
}

class AndroidBroadcastSyncthingCommandSender(
    private val context: Context
) : SyncthingCommandSender {
    override fun sendCommand(action: String, config: SyncthingIntentConfig) {
        val intent = Intent(action).apply {
            setPackage(config.packageName)
            if (config.includeStoppedPackages) {
                addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
            }
        }
        context.sendBroadcast(intent)
    }
}

interface SyncthingAppLauncher {
    /** Kills the package's cached/background processes. Cannot touch a process holding a foreground service. */
    fun killBackgroundProcesses(packageName: String)

    /** Opens the package's launcher activity. Returns false when it is not installed or the start was refused. */
    fun launch(packageName: String): Boolean

    /** Reopens this app's task at the front without recreating it. */
    fun bringSelfToFront()
}

object NoOpSyncthingAppLauncher : SyncthingAppLauncher {
    override fun killBackgroundProcesses(packageName: String) = Unit
    override fun launch(packageName: String): Boolean = false
    override fun bringSelfToFront() = Unit
}

class AndroidSyncthingAppLauncher(
    private val context: Context
) : SyncthingAppLauncher {
    override fun killBackgroundProcesses(packageName: String) {
        try {
            val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            manager?.killBackgroundProcesses(packageName)
        } catch (_: Exception) {
            // Missing permission or OEM restriction: the launch below still runs.
        }
    }

    override fun launch(packageName: String): Boolean {
        return try {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    override fun bringSelfToFront() {
        try {
            val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            context.startActivity(intent)
        } catch (_: Exception) {
            // Background-start refused; the user can return with Recents.
        }
    }
}

class SyncthingManager(
    context: Context?,
    private val config: SyncthingRuntimeConfig,
    private val connectionFactory: SyncthingConnectionFactory = DefaultSyncthingConnectionFactory,
    private val commandSender: SyncthingCommandSender = AndroidBroadcastSyncthingCommandSender(
        requireNotNull(context) { "Context is required when using default Syncthing command sender." }
    ),
    private val appLauncher: SyncthingAppLauncher =
        context?.let { AndroidSyncthingAppLauncher(it) } ?: NoOpSyncthingAppLauncher
) : SyncController {

    override suspend fun isServiceRunning(): Boolean = withContext(Dispatchers.IO) {
        try {
            val pingUrl = buildPingUrl()
            val connection = connectionFactory.open(pingUrl)
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = config.network.timeoutMs
                connection.readTimeout = config.network.timeoutMs
                val apiKey = config.apiKey.trim()
                if (apiKey.isNotEmpty()) {
                    connection.setRequestProperty("X-API-Key", apiKey)
                }
                val responseCode = connection.responseCode
                when {
                    responseCode == HttpURLConnection.HTTP_OK -> true
                    isLocalTlsRedirect(responseCode, connection) -> {
                        pingViaLocalTls(
                            location = connection.getHeaderField("Location"),
                            apiKey = apiKey
                        )
                    }
                    else -> false
                }
            } finally {
                connection.disconnect()
            }
        } catch (_: Exception) {
            false
        }
    }

    override fun startService() {
        commandSender.sendCommand(config.intents.startAction, config.intents)
    }

    override fun stopService() {
        commandSender.sendCommand(config.intents.stopAction, config.intents)
    }

    override fun launchApp(): Boolean {
        appLauncher.killBackgroundProcesses(config.intents.packageName)
        return appLauncher.launch(config.intents.packageName)
    }

    override fun returnToForeground() {
        appLauncher.bringSelfToFront()
    }

    override suspend fun pauseSync(): Boolean = postCommand(config.endpoint.pausePath)

    override suspend fun resumeSync(): Boolean = postCommand(config.endpoint.resumePath)

    private suspend fun postCommand(path: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val connection = connectionFactory.open(buildCommandUrl(path))
            try {
                connection.requestMethod = "POST"
                connection.instanceFollowRedirects = false
                connection.connectTimeout = config.network.timeoutMs
                connection.readTimeout = config.network.timeoutMs
                val apiKey = config.apiKey.trim()
                if (apiKey.isNotEmpty()) {
                    connection.setRequestProperty("X-API-Key", apiKey)
                }
                val responseCode = connection.responseCode
                when {
                    responseCode == HttpURLConnection.HTTP_OK -> true
                    isLocalTlsRedirect(responseCode, connection) -> {
                        postViaLocalTls(
                            location = connection.getHeaderField("Location"),
                            apiKey = apiKey
                        )
                    }
                    else -> false
                }
            } finally {
                connection.disconnect()
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun postViaLocalTls(location: String?, apiKey: String): Boolean {
        if (!config.network.allowInsecureLocalTls || location.isNullOrBlank()) return false
        val httpsUrl = URL(location)
        val connection = connectionFactory.open(httpsUrl)
        return try {
            if (connection is HttpsURLConnection) {
                configureInsecureLoopbackTls(connection)
            }
            connection.requestMethod = "POST"
            connection.connectTimeout = config.network.timeoutMs
            connection.readTimeout = config.network.timeoutMs
            if (apiKey.isNotEmpty()) {
                connection.setRequestProperty("X-API-Key", apiKey)
            }
            connection.responseCode == HttpURLConnection.HTTP_OK
        } finally {
            connection.disconnect()
        }
    }

    private fun buildPingUrl(): URL = buildCommandUrl(config.endpoint.pingPath)

    private fun buildCommandUrl(path: String): URL {
        val base = config.endpoint.baseUrl.trimEnd('/')
        val trimmedPath = path.trimStart('/')
        return URL("$base/$trimmedPath")
    }

    private fun isLocalTlsRedirect(
        responseCode: Int,
        connection: HttpURLConnection
    ): Boolean {
        if (responseCode != 307) return false
        val location = connection.getHeaderField("Location") ?: return false
        return location.startsWith("https://127.0.0.1:8384/")
    }

    private fun pingViaLocalTls(
        location: String?,
        apiKey: String
    ): Boolean {
        if (!config.network.allowInsecureLocalTls || location.isNullOrBlank()) return false
        val httpsUrl = URL(location)
        val connection = connectionFactory.open(httpsUrl)
        return try {
            if (connection is HttpsURLConnection) {
                configureInsecureLoopbackTls(connection)
            }
            connection.connectTimeout = config.network.timeoutMs
            connection.readTimeout = config.network.timeoutMs
            if (apiKey.isNotEmpty()) {
                connection.setRequestProperty("X-API-Key", apiKey)
            }
            connection.responseCode == HttpURLConnection.HTTP_OK
        } finally {
            connection.disconnect()
        }
    }

    // Trust-all is scoped to 127.0.0.1 loopback only (hostnameVerifier below pins the host),
    // gated behind config.network.allowInsecureLocalTls, and used solely to reach a local
    // daemon's self-signed cert on the same device. Not a general network trust bypass.
    @Suppress("CustomX509TrustManager")
    private fun configureInsecureLoopbackTls(connection: HttpsURLConnection) {
        val trustAll = arrayOf<TrustManager>(object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = Unit
            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        })
        val sslContext = SSLContext.getInstance("TLS")
        sslContext.init(null, trustAll, SecureRandom())
        connection.sslSocketFactory = sslContext.socketFactory
        connection.hostnameVerifier = HostnameVerifier { host, _ -> host == "127.0.0.1" }
    }
}
