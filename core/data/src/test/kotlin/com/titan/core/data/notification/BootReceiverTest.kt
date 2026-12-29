package com.titan.core.data.notification

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** That the two events which empty the alarm table are actually listened for. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BootReceiverTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `the reboot broadcast resolves to this app`() {
        assertTrue(
            "nothing in this app answers BOOT_COMPLETED",
            receiversFor(Intent.ACTION_BOOT_COMPLETED).isNotEmpty(),
        )
    }

    @Test
    fun `so does an app update, through the same receiver`() {
        assertEquals(
            receiversFor(Intent.ACTION_BOOT_COMPLETED).map { it.activityInfo.name },
            receiversFor(Intent.ACTION_MY_PACKAGE_REPLACED).map { it.activityInfo.name },
        )
    }

    @Test
    fun `and so does the exact-alarm permission being granted again`() {
        val grant = AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED

        assertEquals(
            receiversFor(Intent.ACTION_BOOT_COMPLETED).map { it.activityInfo.name },
            receiversFor(grant).map { it.activityInfo.name },
        )
    }

    @Test
    fun `the receiver is exported, because the sender is the system`() {
        val receiver = receiversFor(Intent.ACTION_BOOT_COMPLETED).single()

        assertEquals(BootReceiver::class.java.name, receiver.activityInfo.name)
        assertTrue(receiver.activityInfo.exported)
    }

    @Test
    fun `the boot permission is declared`() {
        val permissions = context.packageManager
            .getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions
            .orEmpty()

        assertTrue(android.Manifest.permission.RECEIVE_BOOT_COMPLETED in permissions)
    }

    private fun receiversFor(action: String) =
        context.packageManager.queryBroadcastReceivers(Intent(action).setPackage(context.packageName), 0)
}
