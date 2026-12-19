package com.titan.buildlogic

/** The SDK levels the convention plugins compile and run their modules against. */
internal object AndroidSdk {
    const val COMPILE = 37

    /** The minor API level of [COMPILE]: modules compile against Android 37.1. */
    const val COMPILE_MINOR = 1

    const val MIN = 26

    /**
     * The level the app declares it was written against, and the third copy of a number `:app` also states in
     * `app/build.gradle.kts`.
     */
    const val TARGET = 36

    /** The floor for `:benchmark`. */
    const val BENCHMARK_MIN = 29

    /** The SDK level JVM unit tests run against under Robolectric. */
    const val ROBOLECTRIC = 34
}
