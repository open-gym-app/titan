package com.titan.core.domain.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/** The wire format of an [ActiveSession] draft: kotlinx.serialization JSON, defined here in the domain. */
object ActiveSessionFormat {

    /** The version stamped into every document [encode] writes and demanded by every document [decode] reads. */
    const val VERSION: Int = 1

    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
        classDiscriminator = "type"
    }

    /** The envelope as it is written: the session encoded against this build's model. */
    private val envelopeSerializer = Envelope.serializer(ActiveSession.serializer())

    /** The envelope as it is read: the session left uninterpreted until the version is checked. */
    private val rawEnvelopeSerializer = Envelope.serializer(JsonElement.serializer())

    /** [session] as a JSON document, stamped with [VERSION]. */
    fun encode(session: ActiveSession): String = json.encodeToString(envelopeSerializer, Envelope(VERSION, session))

    /** The draft [text] holds, or null when it does not hold one this build can read. */
    fun decode(text: String): ActiveSession? =
        try {
            val envelope = json.decodeFromString(rawEnvelopeSerializer, text)
            when (envelope.version) {
                VERSION -> json.decodeFromJsonElement(ActiveSession.serializer(), envelope.session)
                else -> null
            }
        } catch (_: IllegalArgumentException) {
            null
        }

    /** The versioned wrapper. */
    @Serializable
    private data class Envelope<T>(
        val version: Int,
        val session: T,
    )
}
