package com.titan.core.domain.backup

import com.titan.core.domain.backup.model.AchievementRow
import com.titan.core.domain.backup.model.BackupRow
import com.titan.core.domain.backup.model.BackupTable
import com.titan.core.domain.backup.model.BodyMeasurementRow
import com.titan.core.domain.backup.model.CollectedItemRow
import com.titan.core.domain.backup.model.DeletedHealthConnectSessionRow
import com.titan.core.domain.backup.model.ExerciseMuscleGroupRow
import com.titan.core.domain.backup.model.ExerciseRow
import com.titan.core.domain.backup.model.ExerciseTagRow
import com.titan.core.domain.backup.model.ExportDocument
import com.titan.core.domain.backup.model.FoodSeenRow
import com.titan.core.domain.backup.model.ImportError
import com.titan.core.domain.backup.model.MuscleGroupRow
import com.titan.core.domain.backup.model.PersonalRecordRow
import com.titan.core.domain.backup.model.PetBackdropRow
import com.titan.core.domain.backup.model.PetFeedRow
import com.titan.core.domain.backup.model.PetLoadoutRow
import com.titan.core.domain.backup.model.PetRow
import com.titan.core.domain.backup.model.PetStateRow
import com.titan.core.domain.backup.model.PetUnlockRow
import com.titan.core.domain.backup.model.PreferencesPayload
import com.titan.core.domain.backup.model.QuestCompletionRow
import com.titan.core.domain.backup.model.SessionExerciseRow
import com.titan.core.domain.backup.model.SessionLootClaimRow
import com.titan.core.domain.backup.model.SessionPetClaimRow
import com.titan.core.domain.backup.model.SessionXpClaimRow
import com.titan.core.domain.backup.model.TagRow
import com.titan.core.domain.backup.model.TemplateExerciseRow
import com.titan.core.domain.backup.model.TemplateSetRow
import com.titan.core.domain.backup.model.UnlockDropRow
import com.titan.core.domain.backup.model.UserProgressRow
import com.titan.core.domain.backup.model.WorkoutSessionRow
import com.titan.core.domain.backup.model.WorkoutSetRow
import com.titan.core.domain.backup.model.WorkoutTemplateRow
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.jsonObject
import java.io.IOException
import java.io.InputStream
import java.io.SequenceInputStream

/**
 * The wire format of an [ExportDocument]: one [Json] configuration, one row encoder, and one decoder that reads the
 * version before it interprets anything else.
 */
object ExportFormat {

    /** The configuration every document is written and read with. */
    private val json = Json {
        encodeDefaults = true
        explicitNulls = true
        ignoreUnknownKeys = true
    }

    /** The largest document [decode] reads: 64 MiB. */
    const val MAX_DOCUMENT_BYTES: Long = 64L * 1024 * 1024

    /** The keys of the envelope: everything in the document that is not one of the tables. */
    private val tableKeys: Set<String> = BackupTable.entries.mapTo(mutableSetOf()) { it.tableName }

    /** [row] as a JSON object, encoded against its own concrete serializer. */
    fun encodeRow(row: BackupRow): String =
        when (row) {
            is MuscleGroupRow -> json.encodeToString(MuscleGroupRow.serializer(), row)

            is TagRow -> json.encodeToString(TagRow.serializer(), row)

            is ExerciseRow -> json.encodeToString(ExerciseRow.serializer(), row)

            is ExerciseMuscleGroupRow -> json.encodeToString(ExerciseMuscleGroupRow.serializer(), row)

            is ExerciseTagRow -> json.encodeToString(ExerciseTagRow.serializer(), row)

            is WorkoutTemplateRow -> json.encodeToString(WorkoutTemplateRow.serializer(), row)

            is TemplateExerciseRow -> json.encodeToString(TemplateExerciseRow.serializer(), row)

            is TemplateSetRow -> json.encodeToString(TemplateSetRow.serializer(), row)

            is WorkoutSessionRow -> json.encodeToString(WorkoutSessionRow.serializer(), row)

            is SessionExerciseRow -> json.encodeToString(SessionExerciseRow.serializer(), row)

            is WorkoutSetRow -> json.encodeToString(WorkoutSetRow.serializer(), row)

            is PersonalRecordRow -> json.encodeToString(PersonalRecordRow.serializer(), row)

            is BodyMeasurementRow -> json.encodeToString(BodyMeasurementRow.serializer(), row)

            is DeletedHealthConnectSessionRow ->
                json.encodeToString(DeletedHealthConnectSessionRow.serializer(), row)

            is SessionXpClaimRow -> json.encodeToString(SessionXpClaimRow.serializer(), row)

            is SessionLootClaimRow -> json.encodeToString(SessionLootClaimRow.serializer(), row)

            is SessionPetClaimRow -> json.encodeToString(SessionPetClaimRow.serializer(), row)

            is UserProgressRow -> json.encodeToString(UserProgressRow.serializer(), row)

            is AchievementRow -> json.encodeToString(AchievementRow.serializer(), row)

            is QuestCompletionRow -> json.encodeToString(QuestCompletionRow.serializer(), row)

            is CollectedItemRow -> json.encodeToString(CollectedItemRow.serializer(), row)

            is PetRow -> json.encodeToString(PetRow.serializer(), row)

            is PetStateRow -> json.encodeToString(PetStateRow.serializer(), row)

            is PetFeedRow -> json.encodeToString(PetFeedRow.serializer(), row)

            is PetLoadoutRow -> json.encodeToString(PetLoadoutRow.serializer(), row)

            is FoodSeenRow -> json.encodeToString(FoodSeenRow.serializer(), row)

            is PetUnlockRow -> json.encodeToString(PetUnlockRow.serializer(), row)

            is PetBackdropRow -> json.encodeToString(PetBackdropRow.serializer(), row)

            is UnlockDropRow -> json.encodeToString(UnlockDropRow.serializer(), row)
        }

    /**
     * The document's envelope — everything before the first table — as an unclosed JSON object, ready for
     * [ExportWriter] to append table arrays to.
     */
    internal fun encodeEnvelope(
        exportedAt: Long,
        appVersion: String,
        preferences: PreferencesPayload,
    ): String {
        val skeleton = ExportDocument(
            exportedAt = exportedAt,
            appVersion = appVersion,
            preferences = preferences,
        )
        val encoded = json.encodeToJsonElement(ExportDocument.serializer(), skeleton).jsonObject
        val envelope = JsonObject(encoded.filterKeys { it !in tableKeys })
        return json.encodeToString(JsonObject.serializer(), envelope).removeSuffix("}")
    }

    /**
     * The document [source] holds, or the reason it was refused.
     *
     * @return [Decoded.Success] with the parsed document, [Decoded.Refused] with [ImportError.UnsupportedSchemaVersion]
     *   when the version is neither this build's nor one [SchemaUpgrade] carries forward,
     *   [ImportError.DocumentTooLarge] when the bytes run past [MAX_DOCUMENT_BYTES], [ImportError.MalformedJson] when
     *   they are not a document at all, or [ImportError.IoFailure] when they could not be read.
     */
    fun decode(source: ImportSource): Decoded = decode(source, MAX_DOCUMENT_BYTES)

    /** Whether [decode] reads a document of [bytes]. */
    fun isRestorable(bytes: Long): Boolean = bytes <= MAX_DOCUMENT_BYTES

    /** [decode] with the size limit as a parameter. */
    internal fun decode(
        source: ImportSource,
        maxBytes: Long,
    ): Decoded =
        try {
            val capped = ImportSource { CappedStream(source.open(), maxBytes) }
            when (val version = capped.readVersion(maxBytes)) {
                null -> Decoded.Refused(ImportError.MalformedJson("no `$VERSION_KEY` in the document"))

                ExportDocument.SCHEMA_VERSION, in SchemaUpgrade.READABLE_OLDER_VERSIONS ->
                    accept(capped.readDocument(), written = version)

                else -> unsupported(version)
            }
        } catch (failure: SourceTooLargeException) {
            Decoded.Refused(ImportError.DocumentTooLarge(limitBytes = failure.limitBytes))
        } catch (failure: IllegalArgumentException) {
            Decoded.Refused(ImportError.MalformedJson(failure.message.orEmpty()))
        } catch (failure: IOException) {
            Decoded.Refused(ImportError.IoFailure(failure.message.orEmpty()))
        }

    /** Takes the second pass's document, provided it still says the version the first pass read. */
    private fun accept(
        document: ExportDocument,
        written: Int,
    ): Decoded =
        if (document.schemaVersion == written) {
            Decoded.Success(SchemaUpgrade.toCurrent(WeeklyStreakUpgrade.apply(document)))
        } else {
            unsupported(document.schemaVersion)
        }

    private fun unsupported(version: Int): Decoded =
        Decoded.Refused(
            ImportError.UnsupportedSchemaVersion(found = version, supported = ExportDocument.SCHEMA_VERSION),
        )

    /**
     * The version this source's document claims, or null if it does not claim one. A stream that reports over
     * [PIPE_BYTES] available and opens with a version this build reads, as [ExportWriter] writes it, is read no further.
     *
     * @throws SourceTooLargeException when the stream reports more than [maxBytes] available, or runs past them.
     */
    @OptIn(ExperimentalSerializationApi::class)
    private fun ImportSource.readVersion(maxBytes: Long): Int? =
        open().use { stream ->
            val reported = stream.available()
            if (reported > maxBytes) throw SourceTooLargeException(maxBytes)
            val opening = stream.readOpening()
            leadingVersion(opening).takeIf { reported > PIPE_BYTES } ?: json.decodeFromStream(
                VersionEnvelope.serializer(),
                SequenceInputStream(opening.inputStream(), stream),
            ).schemaVersion
        }

    private fun leadingVersion(opening: ByteArray): Int? =
        LEADING_VERSION.find(opening.toString(Charsets.ISO_8859_1))?.groupValues?.get(1)?.toInt()
            ?.takeIf { it == ExportDocument.SCHEMA_VERSION || it in SchemaUpgrade.READABLE_OLDER_VERSIONS }

    /** The first [OPENING_BYTES] of this stream, or all of a shorter one. */
    private fun InputStream.readOpening(): ByteArray {
        val opening = ByteArray(OPENING_BYTES)
        var length = 0
        while (length < opening.size) {
            val read = read(opening, length, opening.size - length)
            if (read < 0) break
            length += read
        }
        return opening.copyOf(length)
    }

    /** The whole document, streamed off a second opening of the same bytes. */
    @OptIn(ExperimentalSerializationApi::class)
    private fun ImportSource.readDocument(): ExportDocument =
        open().use { json.decodeFromStream(ExportDocument.serializer(), it) }

    /** The document as the version pass sees it: one integer, and permission to ignore the rest. */
    @Serializable
    private class VersionEnvelope(@SerialName(VERSION_KEY) val schemaVersion: Int? = null)

    /** The result of [decode]. */
    sealed interface Decoded {

        /** The [source][decode] held a document at this build's schema version. */
        data class Success(val document: ExportDocument) : Decoded

        /** The document was refused with [error]. */
        data class Refused(val error: ImportError) : Decoded
    }

    /** The envelope key the version is read from, before anything else in the document is interpreted. */
    private const val VERSION_KEY = "schema_version"

    /** How much of a document [leadingVersion] looks at. */
    private const val OPENING_BYTES = 64

    /** The most a pipe reports available, whatever the size of the document behind it: 1 MiB. */
    private const val PIPE_BYTES = 1024 * 1024

    private val LEADING_VERSION = Regex("""^\s*\{\s*"$VERSION_KEY"\s*:\s*([1-9]\d{0,3})\s*,""")
}
