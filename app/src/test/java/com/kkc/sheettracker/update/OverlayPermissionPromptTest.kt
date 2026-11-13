package com.kkc.sheettracker.update

import com.kkc.sheettracker.testutil.SourceFiles
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayPermissionPromptTest {

    private val day = 86_400_000L

    @Test
    fun askWhenNeverAsked() {
        assertTrue(shouldAskOverlayPermission(canDraw = false, lastAskedAtMs = null, nowMs = 1_000L))
    }

    @Test
    fun noAskWhenGranted() {
        assertFalse(shouldAskOverlayPermission(canDraw = true, lastAskedAtMs = null, nowMs = 1_000L))
        assertFalse(shouldAskOverlayPermission(canDraw = true, lastAskedAtMs = 0L, nowMs = 10 * day))
    }

    @Test
    fun noAskWithinADay() {
        val asked = 5_000L
        assertFalse(shouldAskOverlayPermission(canDraw = false, lastAskedAtMs = asked, nowMs = asked + day - 1))
    }

    @Test
    fun askAfterADay() {
        val asked = 5_000L
        assertTrue(shouldAskOverlayPermission(canDraw = false, lastAskedAtMs = asked, nowMs = asked + day))
    }

    @Test
    fun promptWaitsUntilTheRootComposeDialogsAreKnownAndClosed() {
        assertFalse("compose not reported yet (first frame)", overlayPromptAllowedNow(blocked = false, composeDialogShowing = null))
        assertFalse("an in-app dialog is showing", overlayPromptAllowedNow(blocked = false, composeDialogShowing = true))
        assertFalse("onboarding on top", overlayPromptAllowedNow(blocked = true, composeDialogShowing = false))
        assertTrue(overlayPromptAllowedNow(blocked = false, composeDialogShowing = false))
    }

    private val source by lazy { SourceFiles.mainSource("com/kkc/sheettracker/update/OverlayPermissionPrompt.kt").readText() }
    private val activity by lazy { SourceFiles.mainSource("com/kkc/sheettracker/MainActivity.kt").readText() }

    @Test
    fun theDailySlotIsSpentOnlyByAnAnswerNotByShowing() {
        val show = source.indexOf(".show()")
        val maybeShow = source.substring(source.indexOf("fun maybeShow("), show)
        assertFalse("no timestamp written when the dialog is shown", maybeShow.contains("putLong(KEY_LAST_ASKED"))
        val positive = maybeShow.substring(maybeShow.indexOf("setPositiveButton(\"Open settings\")"), maybeShow.indexOf("setNegativeButton("))
        assertTrue("positive button records", positive.contains("markAsked()"))
        assertTrue("negative button records", maybeShow.contains("setNegativeButton(\"Not now\") { _, _ -> markAsked() }"))
        assertTrue("Back / outside tap records", maybeShow.contains("setOnCancelListener { markAsked() }"))
        assertFalse("a dismiss from onDestroy must not record", maybeShow.contains("setOnDismissListener"))
    }

    @Test
    fun migrationScreenReportsNoRootDialogsSoThePromptCanShow() {
        val branch = activity.indexOf("if (!migrationReady && !forceViewOnlyMode) {")
        assertTrue(branch >= 0)
        val window = activity.substring(branch, activity.indexOf("setContent {", branch))
        assertTrue(window.contains("overlayPermissionPrompt.composeDialogShowing = false"))
    }

    @Test
    fun activityReportsItsRootDialogsAndReChecksWhenTheyClose() {
        val effect = activity.indexOf("LaunchedEffect(rootComposeDialogShowing)")
        assertTrue(effect >= 0)
        val window = activity.substring(effect, activity.indexOf("}", activity.indexOf("maybeShow(", effect)))
        assertTrue(window.contains("overlayPermissionPrompt.composeDialogShowing = rootComposeDialogShowing"))
        assertTrue(window.contains("if (!rootComposeDialogShowing) overlayPermissionPrompt.maybeShow(blocked = pendingOnboardingStep != null)"))
        val flag = activity.substring(activity.indexOf("val rootComposeDialogShowing ="), effect)
        assertTrue(flag.contains("showSyncthingSetupPrompt && syncthingApiKey.isBlank()"))
        assertTrue(flag.contains("showViewOnlyNotice"))
        assertTrue(flag.contains("showSyncNotRunningModal"))
    }
}
