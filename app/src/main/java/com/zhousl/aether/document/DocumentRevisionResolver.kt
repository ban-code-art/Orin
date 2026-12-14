package com.zhousl.aether.document

data class RevisionRef(
    val sessionId: String,
    val messageId: String,
    val documentId: String,
    val version: Int,
)

internal data class RevisionSource(val ref: RevisionRef, val markdown: String)

internal sealed interface RevisionDecision {
    data class Ready(val source: RevisionSource, val nextVersion: Int) : RevisionDecision
    data object Unavailable : RevisionDecision
    data object Empty : RevisionDecision
    data object InvalidCounter : RevisionDecision
}

/** Selection only. A numeric bound alone does not establish that all branches were read. */
internal fun resolveRevision(
    sessionId: String,
    ref: RevisionRef,
    active: List<RevisionSource>,
    highestRetainedVersion: Int?,
): RevisionDecision {
    if (sessionId.isBlank() || sessionId != ref.sessionId || ref.messageId.isBlank() ||
        ref.documentId.isBlank() || ref.version < 1
    ) return RevisionDecision.Unavailable
    val source = active.singleOrNull { it.ref == ref } ?: return RevisionDecision.Unavailable
    if (source.markdown.isBlank()) return RevisionDecision.Empty
    val highestVisible = active.asSequence().map { it.ref }
        .filter { it.sessionId == sessionId && it.documentId == ref.documentId }
        .maxOf { it.version }
    if (highestRetainedVersion == null || highestRetainedVersion < highestVisible ||
        highestRetainedVersion == Int.MAX_VALUE
    ) return RevisionDecision.InvalidCounter
    return RevisionDecision.Ready(source, highestRetainedVersion + 1)
}

/**
 * [active] is the selectable prefix. Include every other retained tail in
 * [retainedBranches], with a null entry for any failed read. The result
 * proposes a number without reserving it.
 */
internal fun resolveRevision(
    sessionId: String,
    ref: RevisionRef,
    active: List<RevisionSource>,
    retainedBranches: List<List<RevisionSource>?>,
): RevisionDecision {
    val highest = highestRetainedVersion(ref, active, retainedBranches)
    return resolveRevision(sessionId, ref, active, highest)
}

private fun highestRetainedVersion(
    target: RevisionRef,
    active: List<RevisionSource>,
    branches: List<List<RevisionSource>?>,
): Int? {
    val bodies = mutableMapOf<Int, String>()
    val seen = mutableSetOf<RevisionRef>()
    var highest = 0
    for (branch in sequenceOf(active) + branches.asSequence()) {
        for ((ref, markdown) in branch ?: return null) {
            if (ref.sessionId != target.sessionId || ref.documentId != target.documentId) continue
            if (ref.messageId.isBlank() || ref.version < 1 || markdown.isBlank()) return null

            // Check content before skipping a duplicate copy of the active tail.
            val previous = bodies.putIfAbsent(ref.version, markdown)
            if (previous != null && previous != markdown) return null
            if (seen.add(ref)) highest = maxOf(highest, ref.version)
        }
    }
    return highest
}
