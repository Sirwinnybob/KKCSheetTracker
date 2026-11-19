package com.kkc.sheettracker.data.mixfiles

import com.google.gson.JsonParser
import com.kkc.sheettracker.data.cnc.CncMachines
import com.kkc.sheettracker.data.mixservice.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.Assert.*
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SecondPassTest {
    private val none = SecondPassState(false, false, false)
    private val standard = SecondPassState(true, false, false)
    private val superState = SecondPassState(true, true, false)
    private fun draft(current: SecondPassState, wanted: SecondPassState) =
        SecondPassDraft(mapOf("p.pgm" to wanted), mapOf("p.pgm" to current))

    @Test fun pairedASideStaysVisibleButNeverEntersEditOrRevertPlans() {
        val pair = listOf("R1a.PGM", "R1Z.pgm")
        val history = PgmEditHistoryView(mapOf("R1a.PGM" to
            PgmEditFileHistory(PgmEditCurrentState("none", true), stateSource = "ledger")), ok = true, stateSource = "ledger")
        val initial = SecondPassDrafts.from(history, pair)
        assertEquals(pair, initial.wanted.keys.toList())
        for (field in SecondPassField.entries) {
            val changed = SecondPassDrafts.setAll(initial, pair, field, true)
            assertEquals(initial.current["R1a.PGM"], changed.wanted["R1a.PGM"])
            assertEquals(TriState.ON, SecondPassDrafts.tri(changed, pair, field))
            val rows = planSecondPass(changed).filterIsInstance<SecondPassStep.Edit>().flatMap { it.rows }
            assertEquals(listOf("R1Z.pgm"), rows.map { it.name })
        }
        val stale = SecondPassDraft(mapOf("R1a.PGM" to none, "R1Z.pgm" to none),
            mapOf("R1a.PGM" to superState.copy(removePUnload = true), "R1Z.pgm" to standard))
        assertEquals(listOf(SecondPassStep.Revert(listOf("R1Z.pgm"))), planSecondPass(stale))
        assertEquals(1, stale.changeCount)
        assertFalse(stale.pending(listOf("R1a.PGM")))
    }

    @Test fun draftReadsCurrentFromHistory() {
        val d = SecondPassDrafts.from(PgmEditHistoryView(mapOf("opaque +.pgm" to
            PgmEditFileHistory(PgmEditCurrentState("super", true), stateSource = "ledger")), ok = true, stateSource = "ledger"), listOf("opaque +.pgm", "new.pgm"))
        assertEquals(SecondPassState(true, true, true), d.current["opaque +.pgm"])
        assertEquals(none, d.current["new.pgm"])
        assertEquals(d.current, d.wanted)
        assertEquals(0, d.changeCount)
        val changed = SecondPassDrafts.set(d, "new.pgm", SecondPassState(false, true, false))
        assertEquals(superState, changed.wanted["new.pgm"])
        assertEquals(1, changed.changeCount)
        assertEquals(none, d.wanted["new.pgm"])
    }

    @Test fun blueFixedPunloadRemovalIsAlwaysOnAndAlwaysSent() {
        assertTrue(CncMachines.scmNew.forcesPUnloadRemoval)
        assertFalse(CncMachines.scm.forcesPUnloadRemoval)
        val history = PgmEditHistoryView(mapOf("edited.pgm" to
            PgmEditFileHistory(PgmEditCurrentState("standard", true), stateSource = "ledger")), ok = true, stateSource = "ledger")
        val d = SecondPassDrafts.from(history, listOf("edited.pgm", "new.pgm"), punloadFixed = true)
        assertTrue(d.punloadFixed)
        assertTrue(d.current.values.all { it.removePUnload } && d.wanted.values.all { it.removePUnload })
        assertEquals(0, d.changeCount) // Fixed removal never shows as a pending change.
        assertEquals(d, SecondPassDrafts.setAll(d, listOf("new.pgm"), SecondPassField.PUNLOAD, false))
        assertEquals(d, SecondPassDrafts.set(d, "new.pgm", none))
        assertEquals(TriState.ON, SecondPassDrafts.tri(d, listOf("edited.pgm", "new.pgm"), SecondPassField.PUNLOAD))
        val on = SecondPassDrafts.setAll(d, listOf("new.pgm"), SecondPassField.SECOND, true)
        assertEquals(listOf(SecondPassStep.Edit(listOf(PgmEditRow("new.pgm", "standard", true)))), planSecondPass(on))
        val off = SecondPassDrafts.setAll(d, listOf("edited.pgm"), SecondPassField.SECOND, false)
        assertEquals(listOf(SecondPassStep.Revert(listOf("edited.pgm")), SecondPassStep.Edit(listOf(PgmEditRow("edited.pgm", "none", true)))), planSecondPass(off))
        // Red keeps the optional checkbox.
        assertFalse(SecondPassDrafts.from(history, listOf("new.pgm")).current.getValue("new.pgm").removePUnload)
    }

    @Test fun addOnlyPlansSingleEdit() {
        val d = SecondPassDraft(
            linkedMapOf("new.pgm" to standard, "upgrade.pgm" to superState, "pun.pgm" to standard.copy(removePUnload = true)),
            linkedMapOf("new.pgm" to none, "upgrade.pgm" to standard, "pun.pgm" to standard))
        assertEquals(listOf(SecondPassStep.Edit(listOf(PgmEditRow("new.pgm", "standard", false),
            PgmEditRow("upgrade.pgm", "super", false), PgmEditRow("pun.pgm", "standard", true)))), planSecondPass(d))
    }

    @Test fun takingOff2ndPlansRevertThenEditForRemainingPun() {
        assertEquals(listOf(SecondPassStep.Revert(listOf("p.pgm")),
            SecondPassStep.Edit(listOf(PgmEditRow("p.pgm", "none", true)))),
            planSecondPass(draft(standard.copy(removePUnload = true), none.copy(removePUnload = true))))
    }

    @Test fun takingOffEverythingPlansRevertOnly() {
        assertEquals(listOf(SecondPassStep.Revert(listOf("p.pgm"))), planSecondPass(draft(superState.copy(removePUnload = true), none)))
        assertTrue(planSecondPass(draft(none, none)).isEmpty())
    }

    @Test fun superToStandardIsRevertThenStandard() {
        assertEquals(listOf(SecondPassStep.Revert(listOf("p.pgm")),
            SecondPassStep.Edit(listOf(PgmEditRow("p.pgm", "standard", false)))), planSecondPass(draft(superState, standard)))
    }

    @Test fun punloadBackOnIsOneRestoreStepWhenTheMachineSupportsIt() {
        val restore = PgmEditRow("p.pgm", "none", false, restorePUnload = true)
        assertEquals(listOf(SecondPassStep.Edit(listOf(restore))),
            planSecondPass(draft(standard.copy(removePUnload = true), standard), punloadRestore = true))
        assertEquals(listOf(SecondPassStep.Edit(listOf(restore))),
            planSecondPass(draft(superState.copy(removePUnload = true), superState), punloadRestore = true))
    }

    @Test fun punloadBackOnKeepsRevertThenEditOtherwise() {
        val twoStep = listOf(SecondPassStep.Revert(listOf("p.pgm")), SecondPassStep.Edit(listOf(PgmEditRow("p.pgm", "standard", false))))
        // Unsupported service.
        assertEquals(twoStep, planSecondPass(draft(standard.copy(removePUnload = true), standard)))
        // Mode changes too.
        assertEquals(twoStep, planSecondPass(draft(superState.copy(removePUnload = true), standard), punloadRestore = true))
        // Mode none is already one step: Revert only.
        assertEquals(listOf(SecondPassStep.Revert(listOf("p.pgm"))),
            planSecondPass(draft(none.copy(removePUnload = true), none), punloadRestore = true))
        // Blue forces removal: a fixed draft never plans a restore, and the machine never qualifies.
        val blue = SecondPassDraft(mapOf("p.pgm" to standard), mapOf("p.pgm" to standard.copy(removePUnload = true)), punloadFixed = true)
        assertEquals(twoStep, planSecondPass(blue, punloadRestore = true))
        assertFalse(supportsPunloadRestore(CncMachines.scmNew, setOf(PUNLOAD_RESTORE_FEATURE)))
        assertFalse(supportsPunloadRestore(CncMachines.scm, setOf("pgm-edit-revisions")))
        assertFalse(supportsPunloadRestore(CncMachines.scm, null))
        assertTrue(supportsPunloadRestore(CncMachines.scm, setOf(PUNLOAD_RESTORE_FEATURE)))
        // Other rows in the same plan are unchanged. (Names avoid "...A.pgm", which tablets never edit.)
        val mixed = SecondPassDraft(linkedMapOf("p1.pgm" to standard, "p2.pgm" to superState),
            linkedMapOf("p1.pgm" to standard.copy(removePUnload = true), "p2.pgm" to standard))
        assertEquals(listOf(SecondPassStep.Edit(listOf(PgmEditRow("p1.pgm", "none", false, restorePUnload = true),
            PgmEditRow("p2.pgm", "super", false)))), planSecondPass(mixed, punloadRestore = true))
    }

    private fun restoreOutcome(finalMode: String, punloadRemoved: Boolean, requested: Map<String, Any> =
        mapOf("mode" to "none", "removePUnload" to false, "restorePUnload" to true)) =
        MixServiceOperation(id = "op", state = "completed", stage = "completed", result = mapOf("ok" to true, "files" to listOf(mapOf(
            "name" to "P.pgm", "status" to "succeeded", "requested" to requested,
            "before" to mapOf("mode" to "standard", "punloadRemoved" to true),
            "final" to mapOf("mode" to finalMode, "punloadRemoved" to punloadRemoved)))))

    @Test fun restoreOutcomeMustEchoTheRestoreAndKeepModeWithPunload() = runTest {
        val plan = planSecondPass(draft(standard.copy(removePUnload = true), standard), punloadRestore = true)
        val ok = FakeService(restoreOutcome("standard", false))
        assertEquals(SecondPassOutcome.Done, SecondPassRunner(ok, { _, _, _, _ -> error("no revert") }, { "r" }).apply("J", "M", plan) {})
        assertEquals(listOf(PgmEditRow("p.pgm", "none", false, restorePUnload = true)), ok.submissions.single()[3])
        for (bad in listOf(restoreOutcome("standard", true), restoreOutcome("none", false),
            restoreOutcome("standard", false, mapOf("mode" to "none", "removePUnload" to false)),
            restoreOutcome("standard", false, mapOf("mode" to "standard", "removePUnload" to false, "restorePUnload" to true)))) {
            val failed = SecondPassRunner(FakeService(bad), { _, _, _, _ -> error("no revert") }, { "r" }).apply("J", "M", plan) {}
            assertTrue("$bad", failed is SecondPassOutcome.Failed && failed.partial)
        }
        // The watcher's file check alone rejects a restore that left PUNLOAD removed or changed the mode.
        assertTrue(secondPassFilesSucceeded(restoreOutcome("standard", false).result))
        assertFalse(secondPassFilesSucceeded(restoreOutcome("standard", true).result))
        assertFalse(secondPassFilesSucceeded(restoreOutcome("super", false).result))
    }

    @Test fun setAllSkipsPgmsNotPassed() {
        val d = SecondPassDrafts.from(com.kkc.sheettracker.data.mixservice.PgmEditHistoryView(ok = true, stateSource = "ledger"), listOf("unlocked.pgm", "locked.pgm"))
        val on = SecondPassDrafts.setAll(d, listOf("unlocked.pgm"), SecondPassField.SUPER, true)
        assertEquals(superState, on.wanted["unlocked.pgm"])
        assertEquals(none, on.wanted["locked.pgm"])
        assertEquals(none, SecondPassDrafts.setAll(on, listOf("unlocked.pgm"), SecondPassField.SECOND, false).wanted["unlocked.pgm"])
        assertEquals(none.copy(removePUnload = true), SecondPassDrafts.setAll(d, listOf("unlocked.pgm"), SecondPassField.PUNLOAD, true).wanted["unlocked.pgm"])
    }

    @Test fun triStateCountsPartial() {
        val d = SecondPassDrafts.set(SecondPassDrafts.from(com.kkc.sheettracker.data.mixservice.PgmEditHistoryView(ok = true, stateSource = "ledger"), listOf("a", "b", "c")), "a", standard)
        assertEquals(TriState.PARTIAL(1), SecondPassDrafts.tri(d, listOf("a", "b", "c"), SecondPassField.SECOND))
        assertEquals(TriState.ON, SecondPassDrafts.tri(d, listOf("a"), SecondPassField.SECOND))
        assertEquals(TriState.OFF, SecondPassDrafts.tri(d, listOf("b", "c"), SecondPassField.SECOND))
        assertEquals(TriState.OFF, SecondPassDrafts.tri(d, emptyList(), SecondPassField.SUPER))
    }

    @Test fun runnerPollsUntilTerminalAndChecksFileStatuses() = runTest {
        val service = FakeService().apply {
            polls.add(MixServiceOperation(id = "op", state = "running", stage = "compiling"))
            polls.add(completed(true, "succeeded", "failed_restored"))
        }
        val progress = mutableListOf<String>()
        val runner = SecondPassRunner(service, { _, _, _, _ -> error("unexpected revert") }, { "tablet-test-1" })
        val result = runner.apply("J", "M", listOf(SecondPassStep.Edit(listOf(PgmEditRow("a", "standard", false)))), progress::add)
        assertTrue((result as SecondPassOutcome.Failed).partial)
        assertEquals(2_000L, currentTime)
        assertEquals(listOf("op", "op"), service.pollIds)
        assertEquals(listOf("J", "M", "tablet-test-1"), service.submissions.single().take(3))
        assertTrue(progress.contains("compiling"))
    }

    @Test fun completedRequiresTopLevelOkAndEveryFileStatus() = runTest {
        for (op in listOf(completed(false, "succeeded"), completed(true, "unknown"),
            MixServiceOperation(state = "completed", result = null))) {
            val runner = SecondPassRunner(FakeService(op), { _, _, _, _ -> error("unexpected") }, { "r" })
            assertTrue(runner.apply("J", "M", listOf(SecondPassStep.Edit(listOf(PgmEditRow("a", "standard", false))))) {} is SecondPassOutcome.Failed)
        }
        val runner = SecondPassRunner(FakeService(completed(true, "succeeded", "skipped")), { _, _, _, _ -> error("unexpected") }, { "r" })
        assertEquals(SecondPassOutcome.Done, runner.apply("J", "M", listOf(SecondPassStep.Edit(listOf(PgmEditRow("a", "standard", false))))) {})
    }

    @Test fun disabledSecondPassMapsToCopy() = runTest {
        val runner = SecondPassRunner(FakeService(MixServiceOperation(state = "failed", code = "edit_failed", error = "second-pass PGM editing is disabled")), { _, _, _, _ -> error("unexpected") }, { "r" })
        val failed = runner.apply("J", "M", listOf(SecondPassStep.Edit(listOf(PgmEditRow("a", "standard", false))))) {} as SecondPassOutcome.Failed
        assertEquals("Second-pass editing is switched off on the CNC", failed.message)
        assertFalse(failed.partial)
    }

    @Test fun revertCompletesBeforeEditWithDistinctRequestIdsAndFailureStopsPlan() = runTest {
        val ids = secondPassRequestIds("shop tablet/#", { 42L })
        val service = FakeService(completed(true, "succeeded"))
        val events = mutableListOf<String>()
        val runner = SecondPassRunner(service, { job, material, id, pgms ->
            assertEquals("J", job); assertEquals("M", material); assertEquals(listOf("p.pgm"), pgms)
            assertTrue(service.submissions.isEmpty()); events.add(id); completed(true, "skipped")
        }, ids)
        val plan = planSecondPass(draft(superState, standard))
        assertEquals(SecondPassOutcome.Done, runner.apply("J", "M", plan) {})
        assertEquals(listOf("tablet-shop_tablet__-42"), events)
        assertEquals("tablet-shop_tablet__-43", service.submissions.single()[2])
        val blocked = SecondPassRunner(service, { _, _, _, _ -> MixServiceOperation(state = "interrupted", error = "stopped") }, ids)
        assertTrue(blocked.apply("J", "M", plan) {} is SecondPassOutcome.Failed)
        assertEquals(1, service.submissions.size)
    }

    @Test fun cancellationPropagatesAndUncertainSubmissionIsNotRetried() = runTest {
        val service = FakeService()
        var attempts = 0
        val runner = SecondPassRunner(service, { _, _, _, _ -> attempts++; throw java.io.IOException("connection lost") }, { "r" })
        val failed = runner.apply("J", "M", listOf(SecondPassStep.Revert(listOf("a")))) {} as SecondPassOutcome.Failed
        assertTrue(failed.partial)
        assertEquals(1, attempts)
        val cancelled = SecondPassRunner(service, { _, _, _, _ -> throw CancellationException("cancelled") }, { "r" })
        try { cancelled.apply("J", "M", listOf(SecondPassStep.Revert(listOf("a")))) {}; fail("Cancellation swallowed") }
        catch (_: CancellationException) { }
    }

    @Test fun revertUsesCapabilityGateAsyncEnvelopeAndOpaqueSegments() = runTest {
        val server = MockWebServer(); server.start()
        try {
            val api = MixFilesClient(CncMachines.scm.copy(baseUrl = server.url("/").toString()))
            server.enqueue(MockResponse().setBody("""{"ok":true,"features":[]}"""))
            try { api.submitPgmEditRevert("J", "M", "r", listOf("a.pgm")); fail("Unsupported revert submitted") }
            catch (_: MixOperationClientException) { }
            assertEquals("/status", server.takeRequest().path)
            assertEquals(1, server.requestCount)
            server.enqueue(MockResponse().setBody("""{"ok":true,"features":["pgm-edits-revert"]}"""))
            server.enqueue(MockResponse().setResponseCode(202).setBody("""{"ok":true,"operation":{"id":"revert-op","kind":"pgm_edit","state":"queued"}}"""))
            assertEquals("revert-op", api.submitPgmEditRevert("J/#", "M+ /", "r-2", listOf("opaque +.pgm")).id)
            assertEquals("/status", server.takeRequest().path)
            val sent = server.takeRequest()
            assertEquals("POST", sent.method)
            assertEquals("/jobs/J%2F%23/materials/M+%20%2F/pgm-edits/revert", sent.path)
            assertEquals(JsonParser.parseString("""{"requestId":"r-2","files":[{"name":"opaque +.pgm","to":"original"}]}"""), JsonParser.parseString(sent.body.readUtf8()))
        } finally { server.shutdown() }
    }

    @Test fun revertRefusesMismatchedOrReadOnlyBlueServiceBeforePosting() = runTest {
        val server = MockWebServer(); server.start()
        try {
            val api = MixFilesClient(CncMachines.scmNew.copy(baseUrl = server.url("/").toString()))
            listOf(
                """{"ok":true,"features":["pgm-edits-revert"],"machineId":"scm","machineName":"Red SCM","readOnly":false}""",
                """{"ok":true,"features":["pgm-edits-revert"],"machineId":"scm-new","machineName":"Blue SCM","readOnly":true}""",
            ).forEach { body ->
                server.enqueue(MockResponse().setBody(body))
                try { api.submitPgmEditRevert("J", "M", "r", listOf("a.pgm")); fail("Refused service received a revert") }
                catch (refused: MixOperationClientException) { assertTrue(refused.message!!.contains("Blue SCM")) }
                assertEquals("/status", server.takeRequest().path)
            }
            assertEquals(2, server.requestCount)
        } finally { server.shutdown() }
    }

    @Test fun realHistoryDecoderPopulatesTypedEventsAndBeforeFinalStates() = runTest {
        val server = MockWebServer(); server.start()
        try {
            server.enqueue(MockResponse().setBody("""{"ok":true,"stateSource":"ledger","error":null,"files":{"opaque +.pgm":{"stateSource":"ledger","current":{"mode":"standard","punloadRemoved":true},"history":[{"eventId":"r:1","requestId":"r","at":"2026-10-30T08:00:00","actor":"cnc","action":"edit_reverted","requestedMode":"standard","punloadRequested":true,"before":{"mode":"super","punloadRemoved":true},"final":{"mode":"standard","punloadRemoved":true},"result":{"mode":"standard","punloadRemoved":true},"backup":"BACKUP_new/opaque +.pgm","restoredFrom":"BACKUP_first/opaque +.pgm","mixFiles":["opaque +.mix"]}]}}}"""))
            val view = MixServiceClient(com.kkc.sheettracker.data.cnc.CncMachines.scm.copy(baseUrl = server.url("/").toString())).listPgmEdits("J", "M")!!
            val event: PgmEditHistoryEvent = view.files.getValue("opaque +.pgm").history.single()
            assertEquals("r:1", event.eventId); assertEquals("r", event.requestId)
            assertEquals("edit_reverted", event.action); assertEquals("cnc", event.actor)
            assertEquals("2026-10-30T08:00:00", event.at)
            assertEquals("standard", event.requestedMode); assertEquals(true, event.punloadRequested)
            assertEquals("super", event.before?.mode); assertEquals("standard", event.final?.mode)
            assertEquals(true, event.result?.punloadRemoved)
            assertEquals("BACKUP_first/opaque +.pgm", event.restoredFrom)
            assertEquals("BACKUP_new/opaque +.pgm", event.backup)
            assertEquals(listOf("opaque +.mix"), event.mixFiles)
        } finally { server.shutdown() }
    }

    @Test fun editClientDoesNotReplaySubmissionAfterLostResponse() = runTest {
        val server = MockWebServer(); server.start()
        try {
            val client = MixServiceClient(CncMachines.scm.copy(baseUrl = server.url("/").toString()))
            server.enqueue(MockResponse().setBody("""{"ok":true,"operation":{"id":"old","state":"completed"}}"""))
            client.getOperation("old") // Establish a pooled connection before its next response disappears.
            server.enqueue(MockResponse().setBody("""{"ok":true,"features":[]}""")) // Identity preflight.
            server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST))
            server.enqueue(MockResponse().setResponseCode(202).setBody("""{"ok":true,"operation":{"id":"duplicate"}}"""))
            try { client.submitPgmEdits("J", "M", "tablet-test-42", listOf(PgmEditRow("p.pgm", "standard", false))); fail("Uncertain submission was replayed") }
            catch (_: MixOperationClientException) { }
            assertEquals(3, server.requestCount)
        } finally { server.shutdown() }
    }

    private fun completed(ok: Boolean, vararg statuses: String) = MixServiceOperation(id = "op", state = "completed", stage = "completed",
        result = mapOf("ok" to ok, "files" to statuses.mapIndexed { i, s -> mapOf("name" to "$i.pgm", "status" to s) }))

    private class FakeService(var submitted: MixServiceOperation = MixServiceOperation(id = "op")) : MixOperationService {
        val polls = ArrayDeque<MixServiceOperation>()
        val pollIds = mutableListOf<String>()
        val submissions = mutableListOf<List<Any>>()
        override suspend fun submitPgmEdits(job: String, material: String, requestId: String, files: List<PgmEditRow>): MixServiceOperation {
            submissions.add(listOf(job, material, requestId, files)); return submitted
        }
        override suspend fun getOperation(id: String): MixServiceOperation { pollIds.add(id); return polls.removeFirst() }
    }
}
