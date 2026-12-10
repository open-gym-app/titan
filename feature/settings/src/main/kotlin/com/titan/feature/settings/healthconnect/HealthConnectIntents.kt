package com.titan.feature.settings.healthconnect

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.health.connect.client.HealthConnectClient

/*
 * The two ways out of the app that the Health Connect screen's route starts: Health Connect's own
 * settings for this app, and its store listing. Kept apart from the screen, which stays a
 * function of its state and takes both as callbacks.
 */

/**
 * Health Connect's page for this app's permissions, or nothing if it cannot be opened.
 *
 * From Android 14 the system has a page for one app's health permissions, and that is where a
 * user who refused the dialog has to go to change their mind — and where "Disconnect" leads, as
 * the app cannot give its grant back at once there. The client's "manage data" intent
 * is not it — it opens the data browser, three screens away from the switches — so it is only
 * the fallback, for Android 13 and below, where Health Connect is an app and opens its own home.
 *
 * Nothing rather than a crash: the row that calls this is only drawn while Health Connect is
 * available, so the one way to get here without it is an uninstall between the draw and the tap.
 */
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
            // Try the next one. Past the last, Health Connect went between the draw and the
            // tap, and the resume that follows redraws without the row.
        }
    }
}

/**
 * Health Connect's store listing, or nothing if no store can open it.
 *
 * The Play Store first, with the `onboarding` deep link Health Connect's own documentation gives,
 * which brings the user back into its setup once it is installed; then the same listing on the web,
 * for a phone without the Play Store. Nothing rather than a crash, as for
 * [startHealthConnectSettings]: the resume that follows redraws the screen as it then is.
 */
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
            // Try the next one. Past the last, there is no store and no browser to send them to.
        }
    }
}

/** The Health Connect app's package on Android 13 and below, where it is installed from the store. */
private const val HEALTH_CONNECT_PACKAGE = "com.google.android.apps.healthdata"

private const val PLAY_STORE_PACKAGE = "com.android.vending"

/** `HealthConnectManager.ACTION_MANAGE_HEALTH_PERMISSIONS`, an API 34 constant. */
private const val ACTION_MANAGE_HEALTH_PERMISSIONS = "android.health.connect.action.MANAGE_HEALTH_PERMISSIONS"
