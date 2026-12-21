plugins {
    id("titan.android.benchmark")
}

android {
    namespace = "com.titan.benchmark"

    // The app this module measures.
    targetProjectPath = ":app"
}
