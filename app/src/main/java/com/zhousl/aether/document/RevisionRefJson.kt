package com.zhousl.aether.document

import org.json.JSONObject

internal fun RevisionRef.toRevisionJson(): JSONObject = JSONObject()
    .put("sessionId", sessionId)
    .put("messageId", messageId)
    .put("documentId", documentId)
    .put("version", version)

internal fun JSONObject.readRevisionRef(key: String): RevisionRef? {
    val raw = optJSONObject(key) ?: return null
    fun id(name: String) = (raw.opt(name) as? String)?.takeIf { it.isNotBlank() }
    val version = raw.opt("version") as? Int ?: return null
    if (version <= 0) return null
    return RevisionRef(
        id("sessionId") ?: return null,
        id("messageId") ?: return null,
        id("documentId") ?: return null,
        version,
    )
}
