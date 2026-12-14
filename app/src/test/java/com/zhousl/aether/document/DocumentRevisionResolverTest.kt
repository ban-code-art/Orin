package com.zhousl.aether.document

import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentRevisionResolverTest {
    private val ref = RevisionRef("S", "m1", "D", 1)
    private val first = RevisionSource(ref, "# 原标题\n\n松树-17")
    private val second = RevisionSource(ref.copy(messageId = "m2", version = 2), "海风-32")
    private val other = RevisionSource(ref.copy(documentId = "E"), "同名文档")

    @Test fun selectedBodyAndNextVersionAreIndependent() {
        val active = listOf(other, second, first)
        assertEquals(RevisionDecision.Ready(first, 3), resolveRevision("S", ref, active, 2))
        assertEquals(RevisionDecision.Ready(first, 3), resolveRevision("S", ref, active.reversed(), 2))
    }

    @Test fun hiddenVersionCountsButItsBodyIsNotSelectable() {
        assertEquals(RevisionDecision.Ready(first, 3), resolveRevision("S", ref, listOf(first), 2))
        assertEquals(RevisionDecision.Unavailable, resolveRevision("S", second.ref, listOf(first), 2))
    }

    @Test fun rejectsForeignSessionAndWrongMessage() {
        assertEquals(RevisionDecision.Unavailable, resolveRevision("X", ref, listOf(first), 1))
        val wrong = first.copy(ref = ref.copy(messageId = "sibling"))
        assertEquals(RevisionDecision.Unavailable, resolveRevision("S", ref, listOf(wrong, other), 1))
    }

    @Test fun rejectsAmbiguousOrEmptySource() {
        assertEquals(RevisionDecision.Unavailable, resolveRevision("S", ref, listOf(first, first), 1))
        val blank = first.copy(markdown = " \n")
        assertEquals(RevisionDecision.Empty, resolveRevision("S", ref, listOf(blank), 1))
    }

    @Test fun rejectsIncompleteStaleOrOverflowingVersionCounters() {
        for (counter in listOf(null, 0, 1, Int.MAX_VALUE)) {
            assertEquals(RevisionDecision.InvalidCounter,
                resolveRevision("S", ref, listOf(first, second), counter))
        }
    }

    private fun resolveBranches(vararg branches: List<RevisionSource>?) =
        resolveRevision("S", ref, listOf(first), branches.asList())

    @Test fun repeatedActiveTailCountsOnce() {
        val tail = listOf(first, second)
        assertEquals(RevisionDecision.Ready(first, 3), resolveRevision("S", ref, tail, listOf(tail)))
        assertEquals(RevisionDecision.Unavailable, resolveRevision("S", ref, tail + first, listOf(tail)))
    }

    @Test fun hiddenBranchesCanOnlyContributeToNumbering() {
        val tail = listOf(first, second)
        assertEquals(RevisionDecision.Ready(first, 3), resolveBranches(tail, tail))
        assertEquals(RevisionDecision.Unavailable,
            resolveRevision("S", second.ref, listOf(first), listOf(tail)))
    }

    @Test fun malformedReferencesCannotSelectEvenAnExactMatch() {
        for (invalid in listOf(
            ref.copy(sessionId = " "),
            ref.copy(messageId = ""),
            ref.copy(documentId = " "),
            ref.copy(version = 0),
        )) {
            val active = listOf(first.copy(ref = invalid))
            assertEquals(RevisionDecision.Unavailable,
                resolveRevision(invalid.sessionId, invalid, active, emptyList()))
        }
    }

    @Test fun conflictingVersionIsRejectedEvenWhenMessageIdsDiffer() {
        val conflict = second.copy(ref = second.ref.copy(messageId = "m4"), markdown = "conflict")
        assertEquals(RevisionDecision.InvalidCounter, resolveBranches(listOf(second), listOf(conflict)))
        assertEquals(RevisionDecision.InvalidCounter, resolveBranches(listOf(first.copy(markdown = "changed"))))
    }

    @Test fun unreadableBranchInvalidatesTheWholeCounter() {
        assertEquals(RevisionDecision.InvalidCounter, resolveBranches(listOf(second), null))
    }

    @Test fun unrelatedVersionsDoNotAffectTheCounter() {
        val foreign = second.copy(ref = second.ref.copy(sessionId = "X", version = Int.MAX_VALUE))
        assertEquals(RevisionDecision.Ready(first, 2), resolveBranches(listOf(other, foreign)))
    }

    @Test fun incompleteRetainedCardOrOverflowRejectsNumbering() {
        for (invalid in listOf(
            second.copy(markdown = " "),
            second.copy(ref = second.ref.copy(version = 0)),
            second.copy(ref = second.ref.copy(messageId = "")),
            second.copy(ref = second.ref.copy(version = Int.MAX_VALUE)),
        )) {
            assertEquals(RevisionDecision.InvalidCounter, resolveBranches(listOf(invalid)))
        }
    }
}
