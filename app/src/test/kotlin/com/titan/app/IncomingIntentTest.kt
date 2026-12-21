package com.titan.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.core.net.toUri
import androidx.navigation.NavController
import androidx.test.core.app.ApplicationProvider
import com.titan.core.ui.state.SCREEN_STATE_KEY
import com.titan.feature.settings.navigation.BackupDestination
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.serialization.serializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What an intent from outside the app can reach through `MainActivity`. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class IncomingIntentTest {

    @get:Rule
    val hilt = HiltAndroidRule(this)

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `navigation's own extras are gone before the graph can read them`() {
        val activity = Robolectric.buildActivity(MainActivity::class.java, navigationExtrasToBackup()).create().get()

        assertNull(activity.intent.extras)
        assertNull(activity.intent.data)
    }

    @Test
    fun `a link that arrives while the app is running is handed on without its extras`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java, Intent(Intent.ACTION_MAIN)).create()
        val handed = mutableListOf<Intent>()
        controller.get().addOnNewIntentListener { handed += it }

        controller.newIntent(navigationExtrasToBackup().setAction(Intent.ACTION_VIEW).setData(LINK.toUri()))

        val incoming = handed.single()
        assertEquals(LINK.toUri(), incoming.data)
        assertNull(incoming.extras)
        assertNull(controller.get().intent.extras)
    }

    @Test
    fun `a link keeps its action and its data and nothing else`() {
        val sent = navigationExtrasToBackup()
            .setAction(Intent.ACTION_VIEW)
            .setData(LINK.toUri())

        val kept = sent.forNavigation(keepLink = true)

        assertEquals(Intent.ACTION_VIEW, kept.action)
        assertEquals(LINK.toUri(), kept.data)
        assertNull(kept.extras)
        assertNull(kept.component)
    }

    @Test
    fun `a link under any action but VIEW is dropped`() {
        val sent = Intent(Intent.ACTION_SEND, LINK.toUri())

        assertNull(sent.forNavigation(keepLink = true).data)
    }

    @Test
    fun `a recreated activity does not open its launch link a second time`() {
        val sent = Intent(Intent.ACTION_VIEW, LINK.toUri())

        assertNull(sent.forNavigation(keepLink = false).data)
    }

    /**
     * The intent a hostile app would send: no action, no link, and Navigation's own extras naming the backup screen
     * with a restore already pending.
     */
    private fun navigationExtrasToBackup(): Intent =
        Intent(context, MainActivity::class.java)
            .putExtra(
                NavController.KEY_DEEP_LINK_IDS,
                intArrayOf(ROOT_GRAPH_ID, serializer<BackupDestination>().descriptor.serialName.hashCode()),
            )
            .putExtra(
                NavController.KEY_DEEP_LINK_EXTRAS,
                Bundle().apply {
                    putString(SCREEN_STATE_KEY, """{"pendingRestoreUri":"content://elsewhere/backup.json"}""")
                },
            )

    private companion object {
        const val ROOT_GRAPH_ID = 0

        const val LINK = "titan://session/new"
    }
}
