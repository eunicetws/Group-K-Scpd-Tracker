package com.example.myapplication.ui.admin

import com.example.myapplication.events.properties.Event
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminApprovalViewModelTest {

    private fun ev(id: String) = Event(id = id, title = "Event $id")

    private class Fake {
        var admin = true
        var adminError: String? = null
        var pending = listOf<Event>()
        var loadError: String? = null
        var approveError: String? = null
        var rejectError: String? = null
        var loads = 0
        var checks = 0
        val approved = mutableListOf<String>()
        val rejected = mutableListOf<Pair<String, String>>()
        // when set, the call does not answer until the test calls it (simulates a slow network)
        var heldApprove: ((Boolean, String?) -> Unit)? = null
        var holdApprove = false

        fun vm() = AdminApprovalViewModel(
            checkAdminCall = { cb -> checks++; cb(admin, adminError) },
            loadPendingCall = { cb -> loads++; cb(if (loadError == null) pending else emptyList(), loadError) },
            approveCall = { id, cb ->
                approved += id
                if (holdApprove) heldApprove = cb else cb(approveError == null, approveError)
            },
            rejectCall = { id, reason, cb -> rejected += id to reason; cb(rejectError == null, rejectError) }
        )
    }

    @Test fun notAdmin_doesNotLoadEvents() {
        val f = Fake().apply { admin = false; pending = listOf(ev("1")) }
        val vm = f.vm(); vm.start()
        assertFalse(vm.ui.isAdmin)
        assertFalse(vm.ui.checking)
        assertEquals(0, f.loads)
        assertTrue(vm.ui.messageIsError)
    }

    @Test fun notAdmin_cannotApprove() {
        val f = Fake().apply { admin = false }
        val vm = f.vm(); vm.start()
        vm.approve(ev("1"))
        assertTrue(f.approved.isEmpty())
    }

    @Test fun adminCheckError_isShown() {
        val f = Fake().apply { admin = false; adminError = "offline" }
        val vm = f.vm(); vm.start()
        assertEquals("offline", vm.ui.message)
    }

    @Test fun admin_loadsPendingEvents() {
        val f = Fake().apply { pending = listOf(ev("1"), ev("2")) }
        val vm = f.vm(); vm.start()
        assertTrue(vm.ui.isAdmin)
        assertEquals(2, vm.ui.events.size)
        assertFalse(vm.ui.loading)
    }

    @Test fun start_runsOnlyOnce() {
        val f = Fake()
        val vm = f.vm(); vm.start(); vm.start()
        assertEquals(1, f.checks)
        assertEquals(1, f.loads)
    }

    @Test fun loadFailure_keepsOldList() {
        val f = Fake().apply { pending = listOf(ev("1")) }
        val vm = f.vm(); vm.start()
        f.loadError = "network"
        vm.refresh()
        assertEquals(1, vm.ui.events.size)
        assertEquals("network", vm.ui.message)
        assertTrue(vm.ui.messageIsError)
    }

    @Test fun approve_removesEventAndShowsMessage() {
        val f = Fake().apply { pending = listOf(ev("1"), ev("2")) }
        val vm = f.vm(); vm.start()
        vm.approve(ev("1"))
        assertEquals(listOf("1"), f.approved)
        assertEquals(listOf("2"), vm.ui.events.map { it.id })
        assertEquals("Approved \"Event 1\"", vm.ui.message)
        assertFalse(vm.ui.messageIsError)
        assertNull(vm.ui.busyEventId)
    }

    @Test fun approveFailure_keepsEvent() {
        val f = Fake().apply { pending = listOf(ev("1")); approveError = "already approved" }
        val vm = f.vm(); vm.start()
        vm.approve(ev("1"))
        assertEquals(1, vm.ui.events.size)
        assertEquals("already approved", vm.ui.message)
        assertTrue(vm.ui.messageIsError)
        assertNull(vm.ui.busyEventId)
    }

    @Test fun secondApproveIgnoredWhileBusy() {
        val f = Fake().apply { pending = listOf(ev("1"), ev("2")); holdApprove = true }
        val vm = f.vm(); vm.start()
        vm.approve(ev("1"))
        assertEquals("1", vm.ui.busyEventId)
        vm.approve(ev("2"))
        assertEquals(listOf("1"), f.approved)
        f.heldApprove!!(true, null)
        assertNull(vm.ui.busyEventId)
    }

    @Test fun startReject_opensDialogWithEmptyReason() {
        val f = Fake().apply { pending = listOf(ev("1")) }
        val vm = f.vm(); vm.start()
        vm.startReject(ev("1"))
        assertEquals("1", vm.ui.rejecting?.id)
        assertEquals("", vm.ui.reason)
    }

    @Test fun reject_withBlankReason_isBlockedAndNotSent() {
        val f = Fake().apply { pending = listOf(ev("1")) }
        val vm = f.vm(); vm.start()
        vm.startReject(ev("1"))
        vm.onReasonChange("   ")
        vm.confirmReject()
        assertTrue(f.rejected.isEmpty())
        assertNotNull(vm.ui.reasonError)
        assertNotNull(vm.ui.rejecting)
    }

    @Test fun typingClearsReasonError() {
        val f = Fake().apply { pending = listOf(ev("1")) }
        val vm = f.vm(); vm.start()
        vm.startReject(ev("1")); vm.confirmReject()
        assertNotNull(vm.ui.reasonError)
        vm.onReasonChange("x")
        assertNull(vm.ui.reasonError)
    }

    @Test fun reject_trimsReason_removesEvent_closesDialog() {
        val f = Fake().apply { pending = listOf(ev("1"), ev("2")) }
        val vm = f.vm(); vm.start()
        vm.startReject(ev("1"))
        vm.onReasonChange("  Venue clash  ")
        vm.confirmReject()
        assertEquals(listOf("1" to "Venue clash"), f.rejected)
        assertEquals(listOf("2"), vm.ui.events.map { it.id })
        assertNull(vm.ui.rejecting)
        assertEquals("Rejected \"Event 1\"", vm.ui.message)
    }

    @Test fun rejectFailure_keepsDialogOpenWithError() {
        val f = Fake().apply { pending = listOf(ev("1")); rejectError = "permission denied" }
        val vm = f.vm(); vm.start()
        vm.startReject(ev("1")); vm.onReasonChange("No")
        vm.confirmReject()
        assertNotNull(vm.ui.rejecting)
        assertEquals("permission denied", vm.ui.reasonError)
        assertEquals(1, vm.ui.events.size)
        assertEquals("No", vm.ui.reason)
    }

    @Test fun cancelReject_closesDialog() {
        val f = Fake().apply { pending = listOf(ev("1")) }
        val vm = f.vm(); vm.start()
        vm.startReject(ev("1")); vm.onReasonChange("abc")
        vm.cancelReject()
        assertNull(vm.ui.rejecting)
        assertEquals("", vm.ui.reason)
    }

    @Test fun confirmReject_withNoDialog_doesNothing() {
        val f = Fake()
        val vm = f.vm(); vm.start()
        vm.confirmReject()
        assertTrue(f.rejected.isEmpty())
    }
}
