package com.example.myapplication.events.properties

import com.example.myapplication.events.EventReview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EventReviewTest {

    @Test fun pending_canBeDecided() = assertTrue(EventReview.canDecide(EventStatus.PENDING))
    @Test fun approved_cannotBeDecidedAgain() = assertFalse(EventReview.canDecide(EventStatus.APPROVED))
    @Test fun rejected_cannotBeDecidedAgain() = assertFalse(EventReview.canDecide(EventStatus.REJECTED))
    @Test fun cancelled_cannotBeDecided() = assertFalse(EventReview.canDecide(EventStatus.CANCELLED))

    @Test fun blankReason_isRejected() = assertNotNull(EventReview.validateRejectionReason(""))
    @Test fun whitespaceReason_isRejected() = assertNotNull(EventReview.validateRejectionReason("   \n "))
    @Test fun normalReason_isAccepted() = assertNull(EventReview.validateRejectionReason("Venue is not available"))

    @Test fun reasonAtLimit_isAccepted() =
        assertNull(EventReview.validateRejectionReason("a".repeat(EventReview.MAX_REASON_LENGTH)))

    @Test fun reasonOverLimit_isRejected() =
        assertEquals(
            "Keep the reason under 300 characters",
            EventReview.validateRejectionReason("a".repeat(EventReview.MAX_REASON_LENGTH + 1))
        )

    @Test fun paddingSpacesDoNotCountTowardsLimit() =
        assertNull(EventReview.validateRejectionReason("  " + "a".repeat(EventReview.MAX_REASON_LENGTH) + "  "))
}
