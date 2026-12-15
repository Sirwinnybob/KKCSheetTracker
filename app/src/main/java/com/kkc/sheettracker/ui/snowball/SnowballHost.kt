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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kkc.sheettracker.data.EmployeeDirectory
import com.kkc.sheettracker.data.IdlePhase
import com.kkc.sheettracker.data.snowball.FileSnowballStore
import com.kkc.sheettracker.data.snowball.Snowball
import com.kkc.sheettracker.data.snowball.SnowballDecision
import com.kkc.sheettracker.data.snowball.SnowballInbox
import com.kkc.sheettracker.data.snowball.SnowballRules
import com.kkc.sheettracker.data.snowball.SnowballIconCode
import com.kkc.sheettracker.data.snowball.availableSnowballCoins
import com.kkc.sheettracker.data.snowball.loadSnowballShopOffer
import com.kkc.sheettracker.data.snowball.snowballPinFor
import com.kkc.sheettracker.data.snowball.snowballSenderNameFor
import com.kkc.sheettracker.data.snowball.throwSnowballBackFromSheetTracker
import com.kkc.sheettracker.ui.components.LocalIdlePhase
import com.kkc.sheettracker.ui.components.LocalLowEndMode
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Snowballs wait for a touch and remain until the recipient wipes or shakes them away. */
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
    var showing by remember(pin) { mutableStateOf<SnowballHitUi?>(null) }
    var showingVolley by remember(pin) { mutableStateOf<List<Snowball>?>(null) }
    var returnPrompt by remember(pin) { mutableStateOf<SnowballReturnPromptUi?>(null) }
    val myLook = LocalSnowballIcon.current

    fun land(volley: List<Snowball>) {
        val who = pin ?: return
        if (showing != null) return
        returnPrompt = null
        showingVolley = volley
        val target = SnowballRules.returnTarget(volley, who)
        showing = SnowballHitUi(
            key = volley.first().id,
            seeds = volley.take(SnowballRules.MAX_SPLATS).map { it.seed },
            whoGotYou = SnowballRules.whoGotYou(volley),
            returnTargetPin = target?.pin,
            returnTargetName = target?.name,
            icons = SnowballIconCode.forVolley(volley.map { it.icon }),
            looks = volley.take(SnowballRules.MAX_SPLATS).map { SnowballIconCode.decode(it.icon) }
        )
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val currentPin by rememberUpdatedState(pin)

    LaunchedEffect(pin, baseDir, returnPrompt?.key) {
        val key = returnPrompt?.key ?: return@LaunchedEffect
        while (returnPrompt?.key == key) {
            val (offer, coins) = withContext(Dispatchers.IO) {
                val offer = loadSnowballShopOffer(baseDir)
                offer to if (offer != null && offer.price > 0 && pin != null) availableSnowballCoins(baseDir, pin) else 0
            }
            val prompt = returnPrompt?.takeIf { it.key == key } ?: break
            if (offer == null) {
                returnPrompt = null
                break
            }
            if (prompt.status == SnowballReturnStatus.Ready) {
                returnPrompt = prompt.copy(price = offer.price, canAfford = offer.canAfford(coins))
            }
            delay(2_000)
        }
    }
    val active = idlePhase == IdlePhase.ACTIVE
    val currentActive by rememberUpdatedState(active)

    Box(
        Modifier
            .fillMaxSize()
            // Watches for the next touch without taking it, so the tap still reaches the app.
            .pointerInput(pin) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val who = pin
                    val box = inbox
                    if (who != null && box != null && showing == null) {
                        scope.launch {
                            val decision = lock.withLock {
                                withContext(Dispatchers.IO) {
                                    runCatching { box.check(who, System.currentTimeMillis()) }.getOrDefault(SnowballDecision.Nothing)
                                }
                            }
                            if (currentPin == who && currentActive && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && decision is SnowballDecision.Land) {
                                land(decision.volley)
                            }
                        }
                    }
                }
            }
    ) {
        SnowballLayer(
            hit = showing,
            reduceMotion = reduceMotion,
            onCleared = { cleared, wipedOrShaken ->
                val volley = showingVolley
                showingVolley = null
                val who = pin
                val box = inbox
                if (who != null && box != null && volley != null) {
                    scope.launch {
                        lock.withLock {
                            val ok = withContext(Dispatchers.IO) {
                                runCatching { box.markLanded(who, volley, System.currentTimeMillis()) }.getOrDefault(false)
                            }
                            if (!ok) Log.w("Snowball", "Couldn't record the cleared hit for ${volley.size} snowball(s)")
                        }
                        if (currentPin == who) showing = null
                    }
                } else {
                    showing = null
                }
                val targetPin = cleared.returnTargetPin
                if (wipedOrShaken && who != null && targetPin != null) {
                    val targetName = cleared.returnTargetName ?: "them"
                    scope.launch {
                        val (offer, coins) = withContext(Dispatchers.IO) {
                            val offer = loadSnowballShopOffer(baseDir)
                            offer to if (offer != null && offer.price > 0) availableSnowballCoins(baseDir, who) else 0
                        }
                        if (showing == null && offer != null && currentPin == who) {
                            returnPrompt = SnowballReturnPromptUi(
                                key = cleared.key,
                                targetPin = targetPin,
                                targetName = targetName,
                                price = offer.price, canAfford = offer.canAfford(coins)
                            )
                        }
                    }
                }
            },
            returnPrompt = returnPrompt,
            onThrowBack = {
                val prompt = returnPrompt ?: return@SnowballLayer
                val who = pin ?: return@SnowballLayer
                if (prompt.status != SnowballReturnStatus.Ready) return@SnowballLayer
                returnPrompt = prompt.copy(status = SnowballReturnStatus.Throwing)
                scope.launch {
                    val (offer, coins) = withContext(Dispatchers.IO) {
                        val offer = loadSnowballShopOffer(baseDir)
                        offer to if (offer != null && offer.price > 0) availableSnowballCoins(baseDir, who) else 0
                    }
                    if (offer == null) {
                        returnPrompt = null
                        return@launch
                    }
                    if (currentPin != who) return@launch
                    if (offer.price != prompt.price || !offer.canAfford(coins)) {
                        returnPrompt = prompt.copy(price = offer.price, canAfford = offer.canAfford(coins),
                            message = "The shop price changed. Check the price before throwing back.")
                        return@launch
                    }
                    val ok = lock.withLock {
                        withContext(Dispatchers.IO) {
                            throwSnowballBackFromSheetTracker(
                                baseDir = baseDir,
                                fromPin = who,
                                fromName = myName,
                                toPin = prompt.targetPin,
                                toName = prompt.targetName,
                                icon = myLook.encode(),
                                expectedPrice = prompt.price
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
