/*
 * Copyright (C) 2020 The Android Open Source Project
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

package com.android.server.net;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.anyInt;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.content.Context;
import android.os.Looper;
import android.telephony.PhoneStateListener;
import android.telephony.ServiceState;
import android.telephony.SubscriptionManager;
import android.telephony.TelephonyManager;

import com.android.internal.util.CollectionUtils;
import com.android.server.net.NetworkStatsSubscriptionsMonitor.Delegate;
import com.android.server.net.NetworkStatsSubscriptionsMonitor.RatTypeListener;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.JUnit4;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

@RunWith(JUnit4.class)
public final class NetworkStatsSubscriptionsMonitorTest {
    @Mock private Context mContext;
    @Mock private PhoneStateListener mPhoneStateListener;
    @Mock private SubscriptionManager mSubscriptionManager;
    @Mock private TelephonyManager mTelephonyManager;
    @Mock private Delegate mDelegate;
    private List<Integer> mTestSubList = new ArrayList<>();

    private final Executor mExecutor = Executors.newSingleThreadExecutor();
    private NetworkStatsSubscriptionsMonitor mMonitor;

    @Before
    public void setUp() {
        MockitoAnnotations.initMocks(this);

        if (Looper.myLooper() == null) {
            Looper.prepare();
        }

        when(mTelephonyManager.createForSubscriptionId(anyInt())).thenReturn(mTelephonyManager);

        when(mContext.getSystemService(eq(Context.TELEPHONY_SUBSCRIPTION_SERVICE)))
                .thenReturn(mSubscriptionManager);
        when(mContext.getSystemService(eq(Context.TELEPHONY_SERVICE)))
                .thenReturn(mTelephonyManager);

        mMonitor = new NetworkStatsSubscriptionsMonitor(mContext, mExecutor, mDelegate);
    }

    @Test
    public void testStartStop() {
        // Verify that addOnSubscriptionsChangedListener() is never called before start().
        verify(mSubscriptionManager, never())
                .addOnSubscriptionsChangedListener(mExecutor, mMonitor);
        mMonitor.start();
        verify(mSubscriptionManager).addOnSubscriptionsChangedListener(mExecutor, mMonitor);

        // Verify that removeOnSubscriptionsChangedListener() is never called before stop()
        verify(mSubscriptionManager, never()).removeOnSubscriptionsChangedListener(mMonitor);
        mMonitor.stop();
        verify(mSubscriptionManager).removeOnSubscriptionsChangedListener(mMonitor);
    }

    private static final int ADD_SUBID = 0;
    private static final int REMOVE_SUBID = 1;

    private int[] updateTestSubList(int subId, int cmd) {
        switch(cmd) {
            case ADD_SUBID:
                if (!mTestSubList.contains(subId)) {
                    mTestSubList.add(subId);
                }
                break;
            case REMOVE_SUBID:
                mTestSubList.removeIf(it -> it == subId);
                break;
        }

        final int[] list = new int[mTestSubList.size()];
        for (int i = 0; i < mTestSubList.size(); i++) {
            list[i] = mTestSubList.get(i);
        }
        return list;
    }

    private void setRatTypeForSub(List<RatTypeListener> listeners,
            int subId, int type) {
        final ServiceState serviceState = mock(ServiceState.class);
        when(serviceState.getDataNetworkType()).thenReturn(type);
        final RatTypeListener match = CollectionUtils
                .find(listeners, it -> it.getSubId() == subId);
        if (match != null) {
            match.onServiceStateChanged(serviceState);
        }
    }

    private void setSubscriberIdForSub(int subId, String subscriberId, int cmd) {
        final int[] subList = updateTestSubList(subId, cmd);
        when(mSubscriptionManager.getActiveAndHiddenSubscriptionIdList())
                .thenReturn(subList);
        when(mTelephonyManager.getSubscriberId(subId)).thenReturn(subscriberId);
        mMonitor.onSubscriptionsChanged();
    }

    private void assertRatTypeChangeForSub(String subscriberId, int ratType) {
        assertEquals(mMonitor.getRatTypeForSubscriberId(subscriberId), ratType);
        final ArgumentCaptor<Integer> typeCaptor = ArgumentCaptor.forClass(Integer.class);
        verify(mDelegate).onCollapsedRatTypeChanged(eq(subscriberId), typeCaptor.capture());
        final int type = typeCaptor.getValue();
        assertEquals(ratType, type);
    }

    private void assertRatTypeNotChangeForSub(String subscriberId, int ratType) {
        assertEquals(mMonitor.getRatTypeForSubscriberId(subscriberId), ratType);
        // Should never get callback with any RAT type.
        verify(mDelegate, never()).onCollapsedRatTypeChanged(eq(subscriberId), anyInt());
    }

    @Test
    public void testOnSubscriptionsChangedAndRatTypeListener() {
        final int TEST_SUBID1 = 3;
        final int TEST_SUBID2 = 5;
        final String TEST_IMSI1 = "466921234567890";
        final String TEST_IMSI2 = "466920987654321";
        final String TEST_IMSI3 = "466929999999999";

        final ArgumentCaptor<RatTypeListener> ratTypeListenerCaptor =
                ArgumentCaptor.forClass(RatTypeListener.class);

        mMonitor.start();
        // Insert sim1.
        setSubscriberIdForSub(TEST_SUBID1, TEST_IMSI1, ADD_SUBID);
        // Verify RAT type is NETWORK_TYPE_UNKNOWN before receive onServiceStateChanged()
        // and never get onCollapsedRatTypeChanged() callback.
        assertRatTypeNotChangeForSub(TEST_IMSI1, TelephonyManager.NETWORK_TYPE_UNKNOWN);
        // Insert sim2.
        setSubscriberIdForSub(TEST_SUBID2, TEST_IMSI2, ADD_SUBID);
        assertRatTypeNotChangeForSub(TEST_IMSI1, TelephonyManager.NETWORK_TYPE_UNKNOWN);
        verify(mTelephonyManager, times(2)).listen(ratTypeListenerCaptor.capture(),
                eq(PhoneStateListener.LISTEN_SERVICE_STATE));
        reset(mDelegate);

        // Set RAT type of sim1 to UMTS and verify RAT type after subscriber gets
        // onServiceStateChanged() callback.
        setRatTypeForSub(ratTypeListenerCaptor.getAllValues(), TEST_SUBID1,
                TelephonyManager.NETWORK_TYPE_UMTS);
        assertRatTypeChangeForSub(TEST_IMSI1, TelephonyManager.NETWORK_TYPE_UMTS);
        // Set RAT type of sim2 to LTE and verify RAT type after subscriber gets
        // onServiceStateChanged() callback.
        setRatTypeForSub(ratTypeListenerCaptor.getAllValues(), TEST_SUBID2,
                TelephonyManager.NETWORK_TYPE_LTE);
        assertRatTypeChangeForSub(TEST_IMSI2, TelephonyManager.NETWORK_TYPE_LTE);
        // Get NETWORK_TYPE_UNKNOWN since the subscriber does not register.
        assertRatTypeNotChangeForSub(TEST_IMSI3, TelephonyManager.NETWORK_TYPE_UNKNOWN);
        reset(mDelegate);

        // Remove sim2.
        // Verify that callbacks are fired and RAT type is correct after removing sim.
        setSubscriberIdForSub(TEST_SUBID2, TEST_IMSI2, REMOVE_SUBID);
        verify(mTelephonyManager).listen(ratTypeListenerCaptor.capture(),
                eq(PhoneStateListener.LISTEN_NONE));
        assertRatTypeChangeForSub(TEST_IMSI2, TelephonyManager.NETWORK_TYPE_UNKNOWN);
        // Verify that sim1 does not get any callback and the RAT type does not be changed.
        assertRatTypeNotChangeForSub(TEST_IMSI1, TelephonyManager.NETWORK_TYPE_UMTS);
        // Verify no sim3.
        assertRatTypeNotChangeForSub(TEST_IMSI3, TelephonyManager.NETWORK_TYPE_UNKNOWN);
        reset(mDelegate);

        mMonitor.stop();
        // Verify stop monitoring subscription changes and listener for sim1 is removed.
        assertRatTypeChangeForSub(TEST_IMSI1, TelephonyManager.NETWORK_TYPE_UNKNOWN);
    }
}
