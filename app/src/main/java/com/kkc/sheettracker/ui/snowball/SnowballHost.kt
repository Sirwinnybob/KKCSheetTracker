package com.kkc.sheettracker.ui.snowball

import android.util.Log
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.kkc.sheettracker.data.EmployeeDirectory
import com.kkc.sheettracker.data.IdlePhase
import com.kkc.sheettracker.data.snowball.FileSnowballStore
import com.kkc.sheettracker.data.snowball.Snowball
import com.kkc.sheettracker.data.snowball.SnowballDecision
import com.kkc.sheettracker.data.snowball.SnowballInbox
import com.kkc.sheettracker.data.snowball.SnowballRules
import com.kkc.sheettracker.data.snowball.availableSnowballCoins
import com.kkc.sheettracker.data.snowball.snowballPinFor
import com.kkc.sheettracker.data.snowball.snowballSenderNameFor
import com.kkc.sheettracker.data.snowball.throwSnowballBackFromSheetTracker
import com.kkc.sheettracker.ui.components.LocalIdlePhase
import com.kkc.sheettracker.ui.components.LocalLowEndMode
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val CHECK_EVERY_MS = 30_000L
/** On open, let the screen settle before the snowball arrives. */
private const val ON_OPEN_DELAY_MS = 1_500L

/**
 * Lands snowballs thrown (from Hours Tracker) at whoever this tablet belongs to, on top of
 * [content]. It only looks while the app is in front and the tablet isn't dimmed. Snowballs found
 * when the app opens land right away; ones that arrive while it's in use land on the next touch,
 * so they never cut into a tap or a scroll already under way. No name set means nothing is shown.
 */
@Composable
fun SnowballHost(basePath: String, employeeName: String, content: @Composable () -> Unit) {
    val baseDir = remember(basePath) { File(basePath) }
    val identity by produceState<Pair<String, String>?>(null, baseDir, employeeName) {
        value = withContext(Dispatchers.IO) {
            val people = runCatching { EmployeeDirectory.loadFromDisk(baseDir) }.getOrNull()
                ?: EmployeeDirectory.records
            val resolvedPin = snowballPinFor(employeeName, people) ?: return@withContext null
            resolvedPin to snowballSenderNameFor(resolvedPin, people, employeeName.trim())
        }
    }
    val pin = identity?.first
    val myName = identity?.second.orEmpty()
    val inbox = remember(baseDir) { SnowballInbox(FileSnowballStore(baseDir)) }
    val reduceMotion = LocalLowEndMode.current.animationsDisabled
    val idlePhase by LocalIdlePhase.current.collectAsState()
    val scope = rememberCoroutineScope()
    val lock = remember { Mutex() }
    var waiting by remember(pin) { mutableStateOf<List<Snowball>?>(null) }
    var showing by remember(pin) { mutableStateOf<SnowballHitUi?>(null) }
    var returnPrompt by remember(pin) { mutableStateOf<SnowballReturnPromptUi?>(null) }

    fun land(volley: List<Snowball>) {
        val who = pin ?: return
        if (showing != null) return
        waiting = null
        returnPrompt = null
        val target = SnowballRules.returnTarget(volley, who)
        showing = SnowballHitUi(
            key = volley.first().id,
            seeds = volley.take(SnowballRules.MAX_SPLATS).map { it.seed },
            whoGotYou = SnowballRules.whoGotYou(volley),
            returnTargetPin = target?.pin,
            returnTargetName = target?.name
        )
        // Recorded as it lands, so neither app shows these again (and the 5 minute gap starts now).
        scope.launch {
            lock.withLock {
                val ok = withContext(Dispatchers.IO) {
                    runCatching { inbox.markLanded(who, volley, System.currentTimeMillis()) }.getOrDefault(false)
                }
                if (!ok) Log.w("Snowball", "Couldn't record the hit for ${volley.size} snowball(s)")
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val active = idlePhase == IdlePhase.ACTIVE
    LaunchedEffect(pin, active) {
        val who = pin ?: return@LaunchedEffect
        // A dimmed tablet is nobody's screen right now; look again once someone wakes it.
        if (!active) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var justOpened = true
            delay(ON_OPEN_DELAY_MS)
            while (true) {
                val decision = lock.withLock {
                    withContext(Dispatchers.IO) {
                        runCatching { inbox.check(who, System.currentTimeMillis()) }.getOrDefault(SnowballDecision.Nothing)
                    }
                }
                var next = CHECK_EVERY_MS
                when (decision) {
                    is SnowballDecision.Land -> if (showing == null) waiting = decision.volley
                    is SnowballDecision.WaitUntil -> {
                        waiting = null
                        next = (decision.atMs - System.currentTimeMillis()).coerceIn(1_000L, CHECK_EVERY_MS)
                    }
                    // Another device may have shown them already.
                    SnowballDecision.Nothing -> waiting = null
                }
                // Found on open, or on waking from dim: lands now. Found later: lands on the next touch.
                if (justOpened) waiting?.let { land(it) }
                justOpened = false
                delay(next)
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            // Watches for the next touch without taking it, so the tap still reaches the app.
            .pointerInput(pin) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    waiting?.let { land(it) }
                }
            }
    ) {
        SnowballLayer(
            hit = showing,
            reduceMotion = reduceMotion,
            onCleared = { cleared, wipedOrShaken ->
                showing = null
                val who = pin
                val targetPin = cleared.returnTargetPin
                if (wipedOrShaken && who != null && targetPin != null) {
                    val targetName = cleared.returnTargetName ?: "them"
                    scope.launch {
                        val coins = withContext(Dispatchers.IO) { availableSnowballCoins(baseDir, who) }
                        if (showing == null) {
                            returnPrompt = SnowballReturnPromptUi(
                                key = cleared.key,
                                targetPin = targetPin,
                                targetName = targetName,
                                canAfford = coins >= SnowballRules.RETURN_PRICE
                            )
                        }
                    }
                }
            },
            returnPrompt = returnPrompt,
            onThrowBack = {
                val prompt = returnPrompt ?: return@SnowballLayer
                val who = pin ?: return@SnowballLayer
                if (!prompt.canAfford || prompt.status != SnowballReturnStatus.Ready) return@SnowballLayer
                returnPrompt = prompt.copy(status = SnowballReturnStatus.Throwing)
                scope.launch {
                    val ok = lock.withLock {
                        withContext(Dispatchers.IO) {
                            throwSnowballBackFromSheetTracker(
                                baseDir = baseDir,
                                fromPin = who,
                                fromName = myName,
                                toPin = prompt.targetPin,
                                toName = prompt.targetName
                            )
                        }
                    }
                    returnPrompt = returnPrompt?.takeIf { it.key == prompt.key }?.copy(
                        status = if (ok) SnowballReturnStatus.Sent else SnowballReturnStatus.Failed
                    )
                }
            },
            onDismissReturn = { returnPrompt = null },
            content = content
        )
    }
}
