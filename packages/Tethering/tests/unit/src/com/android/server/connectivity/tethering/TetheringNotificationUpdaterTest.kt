/*
 * Copyright (C) 2019 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.server.connectivity.tethering

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.res.Resources
import android.content.res.TypedArray
import android.net.ConnectivityManager.TETHERING_WIFI
import androidx.test.InstrumentationRegistry
import androidx.test.filters.SmallTest
import androidx.test.runner.AndroidJUnit4
import com.android.internal.util.test.BroadcastInterceptingContext
import com.android.tethering.R
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.eq
import org.mockito.Mock
import org.mockito.Mockito.doReturn
import org.mockito.Mockito.never
import org.mockito.Mockito.reset
import org.mockito.Mockito.spy
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.MockitoAnnotations

const val TEST_SUBID_1 = 0
const val TEST_SUBID_2 = 1
const val NOTIFICATION_TITTLE_NO_CLIENT = "Tethering active"
const val NOTIFICATION_TITTLE_WITH_CLIENT = "Mobile hotspot active"
const val NOTIFICATION_TITTLE_PAUSE = "Tethering pause"
const val NOTIFICATION_TEXT_NO_CLIENT = "Tap here to set up."
const val NOTIFICATION_TEXT_WITH_CLIENT = "%d device connected."
const val NOTIFICATION_TEXT_PAUSE = "Tap here to set up. Tethering is paused during SRLTE call."
const val NOTIFICATION_TEXT_POWER_SAVING = "Tap here to set up. Power saving on."
const val NOTIFICATION_TEXT_C_AND_PS = "%d device connected. Power saving on."

@RunWith(AndroidJUnit4::class)
@SmallTest
class TetheringNotificationUpdaterTest {
    // lateinit used here for mocks as they need to be reinitialized between each test and the test
    // should crash if they are used before being initialized.
    @Mock private lateinit var notificationManager: NotificationManager
    @Mock private lateinit var resources: Resources
    @Mock private lateinit var resources2: Resources
    @Mock private lateinit var iconArray: TypedArray
    @Mock private lateinit var iconArray2: TypedArray
    @Mock private lateinit var numberIconArray: TypedArray
    @Mock private lateinit var numberIconArray2: TypedArray
    @Mock private lateinit var pauseIconArray: TypedArray
    private lateinit var notificationUpdater: TetheringNotificationUpdater

    fun setupResources() {
        // Overlay resource(Has set tethering icon and number icon)
        doReturn(iconArray).`when`(resources)
                .obtainTypedArray(R.array.tethering_notification_icons)
        doReturn(numberIconArray).`when`(resources)
                .obtainTypedArray(R.array.tethering_notification_number_icons)
        doReturn(pauseIconArray).`when`(resources)
                .obtainTypedArray(R.array.tethering_notification_pause_icons)
        doReturn(1).`when`(iconArray).length()
        doReturn(1).`when`(numberIconArray).length()
        doReturn(1).`when`(pauseIconArray).length()
        doReturn(emptyArray<String>()).`when`(resources)
                .getStringArray(R.array.tethering_downstream_combinations)
        doReturn(NOTIFICATION_TITTLE_NO_CLIENT).`when`(resources)
                .getString(R.string.tethering_notification_title_noclients)
        doReturn(NOTIFICATION_TITTLE_PAUSE).`when`(resources)
                .getString(R.string.tethering_notification_pause_title)
        doReturn(NOTIFICATION_TEXT_NO_CLIENT).`when`(resources)
                .getString(R.string.tethering_notification_text_noclients)
        doReturn(NOTIFICATION_TEXT_PAUSE).`when`(resources)
                .getString(R.string.tethering_notification_pause_text)
        doReturn(NOTIFICATION_TEXT_POWER_SAVING).`when`(resources)
                .getString(R.string.tethering_notification_text_power_saving_noclients)
        doReturn(NOTIFICATION_TITTLE_WITH_CLIENT).`when`(resources)
                .getQuantityString(eq(R.plurals.tethering_notification_title), anyInt())
        doReturn(NOTIFICATION_TEXT_WITH_CLIENT).`when`(resources)
                .getQuantityString(eq(R.plurals.tethering_notification_text), anyInt())
        doReturn(NOTIFICATION_TEXT_C_AND_PS).`when`(resources)
                .getQuantityString(eq(R.plurals.tethering_notification_text_power_saving), anyInt())

        // Default resource(No tethering icon or number icon set)
        doReturn(iconArray2).`when`(resources2)
                .obtainTypedArray(R.array.tethering_notification_icons)
        doReturn(numberIconArray2).`when`(resources2)
                .obtainTypedArray(R.array.tethering_notification_number_icons)
        doReturn(0).`when`(iconArray2).length()
        doReturn(0).`when`(numberIconArray2).length()
    }

    @Before
    fun setUp() {
        MockitoAnnotations.initMocks(this)

        val context = spy(BroadcastInterceptingContext(InstrumentationRegistry.getContext())).also {
            doReturn(notificationManager).`when`(it).getSystemService(Context.NOTIFICATION_SERVICE)
            doReturn(resources).`when`(it).getResources()
        }

        setupResources()

        notificationUpdater = spy(TetheringNotificationUpdater(context)).also {
            doReturn(resources2).`when`(it).getResourcesForSubId(any(), anyInt())
            doReturn(resources).`when`(it).getResourcesForSubId(any(), eq(TEST_SUBID_2))
        }
    }

    private fun getNotificationTitle(n: Notification) = n.extras.getString(Notification.EXTRA_TITLE)
    private fun getNotificationText(n: Notification) = n.extras.getString(Notification.EXTRA_TEXT)

    private fun expectNotification(title: String, text: String) {
        verify(notificationManager, never()).cancel(any(), anyInt())

        val notificationCaptor = ArgumentCaptor.forClass(Notification::class.java)
        verify(notificationManager, times(1))
                .notify(any(), anyInt(), notificationCaptor.capture())

        val notification = notificationCaptor.getValue()
        assertEquals(title, getNotificationTitle(notification))
        assertEquals(text, getNotificationText(notification))
    }

    private fun expectClearNotification() {
        verify(notificationManager, times(1)).cancel(any(), anyInt())
        verify(notificationManager, never())
                .notify(any(), anyInt(), any())
    }

    private fun expectNoNotification() {
        verify(notificationManager, never()).cancel(any(), anyInt())
        verify(notificationManager, never())
                .notify(any(), anyInt(), any())
    }

    @Test
    fun testNoNotificationWithDefaultResource() {
        notificationUpdater.onActiveSubscriptionIdChanged(TEST_SUBID_1)
        expectClearNotification()

        reset(notificationManager)
        notificationUpdater.onDownstreamStarted(TETHERING_WIFI)
        expectNoNotification()

        reset(notificationManager)
        notificationUpdater.onPowerSavingChanged(true)
        expectNoNotification()

        reset(notificationManager)
        notificationUpdater.onNetworkSuspendChanged(true)
        expectNoNotification()

        reset(notificationManager)
        notificationUpdater.onConnectedClientsChanged(1)
        expectNoNotification()
    }

    @Test
    fun testNoNotificationWithInvalidSubscriptionId() {
        notificationUpdater.onDownstreamStarted(TETHERING_WIFI)
        expectClearNotification()

        reset(notificationManager)
        notificationUpdater.onPowerSavingChanged(true)
        expectClearNotification()

        reset(notificationManager)
        notificationUpdater.onNetworkSuspendChanged(true)
        expectClearNotification()

        reset(notificationManager)
        notificationUpdater.onConnectedClientsChanged(1)
        expectClearNotification()
    }

    @Test
    fun testNoNotificationWithoutDownstream() {
        notificationUpdater.onActiveSubscriptionIdChanged(TEST_SUBID_1)
        expectClearNotification()

        reset(notificationManager)
        notificationUpdater.onPowerSavingChanged(true)
        expectClearNotification()

        reset(notificationManager)
        notificationUpdater.onNetworkSuspendChanged(true)
        expectClearNotification()

        reset(notificationManager)
        notificationUpdater.onConnectedClientsChanged(1)
        expectClearNotification()
    }

    @Test
    fun testShowNotificationWithResourceOverlay() {
        notificationUpdater.onActiveSubscriptionIdChanged(TEST_SUBID_2)
        expectClearNotification()

        // No client and power saving off, show enable notification
        reset(notificationManager)
        notificationUpdater.onDownstreamStarted(TETHERING_WIFI)
        expectNotification(NOTIFICATION_TITTLE_NO_CLIENT, NOTIFICATION_TEXT_NO_CLIENT)

        // Power saving on
        reset(notificationManager)
        notificationUpdater.onPowerSavingChanged(true)
        expectNotification(NOTIFICATION_TITTLE_NO_CLIENT, NOTIFICATION_TEXT_POWER_SAVING)

        // One client connected and power saving on.
        reset(notificationManager)
        val numClient = 1
        notificationUpdater.onConnectedClientsChanged(numClient)
        expectNotification(
                NOTIFICATION_TITTLE_WITH_CLIENT,
                String.format(NOTIFICATION_TEXT_C_AND_PS, numClient))

        // One client connected and power saving off
        reset(notificationManager)
        notificationUpdater.onPowerSavingChanged(false)
        expectNotification(
                NOTIFICATION_TITTLE_WITH_CLIENT,
                String.format(NOTIFICATION_TEXT_WITH_CLIENT, numClient))

        // Remove downstream, no notification showed.
        reset(notificationManager)
        notificationUpdater.onDownstreamStopped(TETHERING_WIFI)
        expectClearNotification()
    }

    @Test
    fun testShowPauseNotification() {
        notificationUpdater.onActiveSubscriptionIdChanged(TEST_SUBID_2)
        expectClearNotification()

        // Show enable notification
        reset(notificationManager)
        notificationUpdater.onDownstreamStarted(TETHERING_WIFI)
        expectNotification(NOTIFICATION_TITTLE_NO_CLIENT, NOTIFICATION_TEXT_NO_CLIENT)

        // In SRLTE call, show pause notification
        reset(notificationManager)
        notificationUpdater.onNetworkSuspendChanged(true)
        expectNotification(NOTIFICATION_TITTLE_PAUSE, NOTIFICATION_TEXT_PAUSE)

        // Power saving on, still show pause notification
        reset(notificationManager)
        notificationUpdater.onPowerSavingChanged(true)
        expectNotification(NOTIFICATION_TITTLE_PAUSE, NOTIFICATION_TEXT_PAUSE)

        // One client connected, still show pause notification
        reset(notificationManager)
        val numClient = 1
        notificationUpdater.onConnectedClientsChanged(numClient)
        expectNotification(NOTIFICATION_TITTLE_PAUSE, NOTIFICATION_TEXT_PAUSE)

        // End of SRLTE call, show enable notification with client and power saving info.
        reset(notificationManager)
        notificationUpdater.onNetworkSuspendChanged(false)
        expectNotification(
                NOTIFICATION_TITTLE_WITH_CLIENT,
                String.format(NOTIFICATION_TEXT_C_AND_PS, numClient))

        // Remove downstream, no notification showed.
        reset(notificationManager)
        notificationUpdater.onDownstreamStopped(TETHERING_WIFI)
        expectClearNotification()
    }

    @Test
    fun testSubscriptionIdChanged() {
        notificationUpdater.onActiveSubscriptionIdChanged(TEST_SUBID_1)
        expectClearNotification()

        // No notification with default resource.
        reset(notificationManager)
        notificationUpdater.onDownstreamStarted(TETHERING_WIFI)
        expectNoNotification()

        // Subscription id changed, no notification showed.
        reset(notificationManager)
        notificationUpdater.onActiveSubscriptionIdChanged(TEST_SUBID_2)
        expectClearNotification()

        // Remove downstream, no notification showed.
        reset(notificationManager)
        notificationUpdater.onDownstreamStopped(TETHERING_WIFI)
        expectClearNotification()

        // Show notification with overlay resource.
        reset(notificationManager)
        notificationUpdater.onDownstreamStarted(TETHERING_WIFI)
        expectNotification(NOTIFICATION_TITTLE_NO_CLIENT, NOTIFICATION_TEXT_NO_CLIENT)
    }
}
