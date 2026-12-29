package com.titan.app.store

import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset

/** Where the store listing's generated assets live, and the moment they are generated at. */
internal object StoreAssets {

    /** The last day the demo lifter trained: a Monday. */
    val LAST_TRAINING_DAY: LocalDate = LocalDate.of(2026, 9, 28)

    /** "Now", for everything generated: the export's own timestamp and the clock the screenshots are taken under. */
    val DEMO_NOW: Long = LAST_TRAINING_DAY.plusDays(2).atTime(17, 40).toInstant(ZoneOffset.UTC).toEpochMilli()

    /** Seeds every random draw the generator makes. */
    const val DEMO_SEED = 46L

    /** What the export's `app_version` says. */
    const val DEMO_APP_VERSION = "demo"

    /**
     * The repository root, which Gradle passes in: a unit test runs with the module directory as its working directory,
     * and the assets belong to the repository.
     */
    val rootDir: File
        get() = File(
            System.getProperty(ROOT_DIR_PROPERTY) ?: error("$ROOT_DIR_PROPERTY is not set; run through Gradle"),
        )

    fun demoFile(locale: StoreLocale): File = File(rootDir, "tools/demo/titan-demo-${locale.tag}.json")

    fun screenshotDir(locale: StoreLocale): File =
        File(rootDir, "fastlane/metadata/android/${locale.tag}/images/phoneScreenshots")

    /** Whether this run writes the assets (`make demo-data`, `make store-screenshots`) or checks them. */
    val isRecording: Boolean
        get() = System.getProperty(RECORD_PROPERTY).toBoolean()

    private const val ROOT_DIR_PROPERTY = "titan.rootDir"
    private const val RECORD_PROPERTY = "titan.storeAssets.record"
}

/** The four listings, one per language the app ships in (docs/TRANSLATION.md). */
internal enum class StoreLocale(val tag: String) {
    EN_US("en-US"),
    FR_FR("fr-FR"),
    ES_ES("es-ES"),
    PT_BR("pt-BR"),
}
