package com.titan.feature.settings.healthconnect

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.health.connect.client.HealthConnectClient

/** Health Connect's page for this app's permissions, or nothing if it cannot be opened. */
internal fun Context.startHealthConnectSettings() {
    val appPermissions = Intent(ACTION_MANAGE_HEALTH_PERMISSIONS).putExtra(Intent.EXTRA_PACKAGE_NAME, packageName)
    val candidates = listOfNotNull(
        appPermissions.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE },
        HealthConnectClient.getHealthConnectManageDataIntent(this),
    )
    for (intent in candidates) {
        try {
            startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
        }
    }
}

/** Health Connect's store listing, or nothing if no store can open it. */
internal fun Context.startHealthConnectInstall() {
    val playStore = Intent(Intent.ACTION_VIEW)
        .setPackage(PLAY_STORE_PACKAGE)
        .setData(Uri.parse("market://details?id=$HEALTH_CONNECT_PACKAGE&url=healthconnect%3A%2F%2Fonboarding"))
        .putExtra("overlay", true)
        .putExtra("callerId", packageName)
    val web = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("https://play.google.com/store/apps/details?id=$HEALTH_CONNECT_PACKAGE"),
    )
    for (intent in listOf(playStore, web)) {
        try {
            startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
        }
    }
}

/** The Health Connect app's package on Android 13 and below, where it is installed from the store. */
private const val HEALTH_CONNECT_PACKAGE = "com.google.android.apps.healthdata"

private const val PLAY_STORE_PACKAGE = "com.android.vending"

/** `HealthConnectManager.ACTION_MANAGE_HEALTH_PERMISSIONS`, an API 34 constant. */
private const val ACTION_MANAGE_HEALTH_PERMISSIONS = "android.health.connect.action.MANAGE_HEALTH_PERMISSIONS"
