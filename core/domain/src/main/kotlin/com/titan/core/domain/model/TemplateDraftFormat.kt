package com.titan.core.domain.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/** The wire format of a [TemplateDraft]: kotlinx.serialization JSON, defined here in the domain. */
object TemplateDraftFormat {

    /** The version stamped into every document [encode] writes and demanded by every document [decode] reads. */
    const val VERSION: Int = 1

    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    private val envelopeSerializer = Envelope.serializer(TemplateDraft.serializer())

    private val rawEnvelopeSerializer = Envelope.serializer(JsonElement.serializer())

    /** [draft] as a JSON document, stamped with [VERSION]. */
    fun encode(draft: TemplateDraft): String = json.encodeToString(envelopeSerializer, Envelope(VERSION, draft))

    /** The draft [text] holds, or null when it does not hold one this build can read. */
    fun decode(text: String): TemplateDraft? =
        try {
            val envelope = json.decodeFromString(rawEnvelopeSerializer, text)
            when (envelope.version) {
                VERSION -> json.decodeFromJsonElement(TemplateDraft.serializer(), envelope.draft)
                else -> null
            }
        } catch (_: IllegalArgumentException) {
            null
        }

    /** The versioned wrapper. */
    @Serializable
    private data class Envelope<T>(
        val version: Int,
        val draft: T,
    )
}
