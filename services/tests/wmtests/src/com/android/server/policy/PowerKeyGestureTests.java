/*
 * Copyright (C) 2022 The Android Open Source Project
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
package com.android.server.policy;

import static android.view.KeyEvent.KEYCODE_POWER;
import static android.view.KeyEvent.KEYCODE_VOLUME_UP;

import static com.android.server.policy.PhoneWindowManager.LONG_PRESS_POWER_ASSISTANT;
import static com.android.server.policy.PhoneWindowManager.LONG_PRESS_POWER_GLOBAL_ACTIONS;
import static com.android.server.policy.PhoneWindowManager.SHORT_PRESS_POWER_DREAM_OR_SLEEP;
import static com.android.server.policy.PhoneWindowManager.SHORT_PRESS_POWER_GO_TO_SLEEP;

import android.provider.Settings;
import android.view.Display;

import org.junit.Before;
import org.junit.Test;

/**
 * Test class for power key gesture.
 *
 * Build/Install/Run:
 *  atest WmTests:PowerKeyGestureTests
 */
public class PowerKeyGestureTests extends ShortcutKeyTestBase {

    private static final long INITIAL_EVENT_TIME_MILLIS = 20000L;

    @Before
    public void setUp() {
        setUpPhoneWindowManager();
    }

    /**
     * Power single press to turn screen on/off.
     */
    @Test
    public void testPowerSinglePress() {
        mPhoneWindowManager.setEmergencyCooldown(false);
        mPhoneWindowManager.overrideShortPressOnPower(SHORT_PRESS_POWER_GO_TO_SLEEP);
        sendKey(KEYCODE_POWER);
        mPhoneWindowManager.assertPowerSleep();

        // turn screen on when begin from non-interactive.
        mPhoneWindowManager.overrideDisplayState(Display.STATE_OFF);
        sendKey(KEYCODE_POWER);
        mPhoneWindowManager.assertPowerWakeUp();
        mPhoneWindowManager.assertNoPowerSleep();
    }

    /**
     * Power single press to start dreaming when so configured.
     */
    @Test
    public void testPowerSinglePressRequestsDream() {
        mPhoneWindowManager.setEmergencyCooldown(false);
        mPhoneWindowManager.overrideShortPressOnPower(SHORT_PRESS_POWER_DREAM_OR_SLEEP);
        mPhoneWindowManager.overrideCanStartDreaming(true);
        sendKey(KEYCODE_POWER);
        mPhoneWindowManager.assertDreamRequest();
        mPhoneWindowManager.overrideIsDreaming(true);
        mPhoneWindowManager.assertLockedAfterAppTransitionFinished();
    }

    @Test
    public void testAppTransitionFinishedCalledAfterDreamStoppedWillNotLockAgain() {
        mPhoneWindowManager.setEmergencyCooldown(false);
        mPhoneWindowManager.overrideShortPressOnPower(SHORT_PRESS_POWER_DREAM_OR_SLEEP);
        mPhoneWindowManager.overrideCanStartDreaming(true);
        sendKey(KEYCODE_POWER);
        mPhoneWindowManager.assertDreamRequest();
        mPhoneWindowManager.overrideIsDreaming(false);
        mPhoneWindowManager.assertDidNotLockAfterAppTransitionFinished();
    }

    /**
     * Power double-press to launch camera does not lock device when the single press behavior is to
     * dream.
     */
    @Test
    public void testPowerDoublePressWillNotLockDevice() {
        mPhoneWindowManager.setEmergencyCooldown(false);
        mPhoneWindowManager.enableCameraGesture(true);

        mPhoneWindowManager.overrideShortPressOnPower(SHORT_PRESS_POWER_DREAM_OR_SLEEP);
        mPhoneWindowManager.overrideCanStartDreaming(false);
        sendKey(KEYCODE_POWER);
        sendKey(KEYCODE_POWER);
        mPhoneWindowManager.assertCameraLaunch();
        mPhoneWindowManager.assertDidNotLockAfterAppTransitionFinished();
    }

    /**
     * When Camera Enabled,
     * power double press to trigger camera.
     */
    @Test
    public void testPowerDoublePress_CameraEnabled() {
        mPhoneWindowManager.setEmergencyCooldown(false);
        mPhoneWindowManager.enableCameraGesture(true);
        mPhoneWindowManager.overrideIsUserSetupComplete(true);
        mPhoneWindowManager.cameraLaunched(true);

        sendKey(KEYCODE_POWER);
        sendKey(KEYCODE_POWER);

        mPhoneWindowManager.assertCameraLaunch();
        mPhoneWindowManager.assertCameraLaunchedMetrics();
    }

    /**
     * When Camera Not Enabled,
     * power double press should not trigger camera.
     */
    @Test
    public void testPowerDoublePress_CameraNotEnabled() {
        mPhoneWindowManager.setEmergencyCooldown(false);
        mPhoneWindowManager.enableCameraGesture(false);
        mPhoneWindowManager.overrideIsUserSetupComplete(true);

        sendKey(KEYCODE_POWER);
        sendKey(KEYCODE_POWER);

        mPhoneWindowManager.assertCameraNoLaunch();
    }

    /**
     * When User Setup Not Completed,
     * power double press should not trigger camera.
     */
    @Test
    public void testPowerDoublePress_CameraEnabledSetupIncomplete() {
        mPhoneWindowManager.setEmergencyCooldown(false);
        mPhoneWindowManager.enableCameraGesture(true);
        mPhoneWindowManager.overrideIsUserSetupComplete(false);

        sendKey(KEYCODE_POWER);
        sendKey(KEYCODE_POWER);

        mPhoneWindowManager.assertCameraNoLaunch();
    }

    /**
     * When Emergency Enabled,
     * five power press to trigger emergency.
     */
    @Test
    public void testPowerFivePress_EmergencyEnabled() {
        mPhoneWindowManager.setEmergencyCooldown(false);
        mPhoneWindowManager.enableEmergencyGesture(true);
        mPhoneWindowManager.overrideIsUserSetupComplete(true);
        mPhoneWindowManager.emergencyLaunched(true);

        for (int i = 0; i < 5; i++) {
            sendKey(KEYCODE_POWER);
        }

        mPhoneWindowManager.assertEmergencyLaunch();
    }

    /**
     * When User Setup Not Completed,
     * five power press should not trigger emergency.
     */
    @Test
    public void testPowerFivePress_EmergencyDisabledSetupIncomplete() {
        mPhoneWindowManager.setEmergencyCooldown(false);
        mPhoneWindowManager.enableEmergencyGesture(false);
        mPhoneWindowManager.overrideIsUserSetupComplete(true);

        for (int i = 0; i < 5; i++) {
            sendKey(KEYCODE_POWER);
        }

        mPhoneWindowManager.assertNoEmergencyLaunch();
    }

    /**
     * When Emergency Enabled,
     * five power press should not trigger emergency.
     */
    @Test
    public void testPowerFivePress_EmergencyNotEnabled() {
        mPhoneWindowManager.setEmergencyCooldown(false);
        mPhoneWindowManager.enableEmergencyGesture(true);
        mPhoneWindowManager.overrideIsUserSetupComplete(false);

        for (int i = 0; i < 5; i++) {
            sendKey(KEYCODE_POWER);
        }

        mPhoneWindowManager.assertNoEmergencyLaunch();
    }

    /**
     * When emergency and cooldown have been triggered,
     * make sure the long presses are also ignored.
     */
    @Test
    public void testLongPowerPress_EmergencyEnabledCooldownEnabled() {
        mPhoneWindowManager.setEmergencyCooldown(true);
        mPhoneWindowManager.enableEmergencyGesture(true);
        mPhoneWindowManager.overrideIsUserSetupComplete(true);

        mPhoneWindowManager.overrideLongPressOnPower(LONG_PRESS_POWER_ASSISTANT);
        sendKey(KEYCODE_POWER, true);

        mPhoneWindowManager.verifyNoLongPress();
    }

    /**
     * When emergency is enabled and the cooldown has been triggered,
     * make sure the following power presses are ignored.
     */
    @Test
    public void testPowerFivePress_EmergencyEnabledCooldownEnabled() {
        mPhoneWindowManager.setEmergencyCooldown(true);
        mPhoneWindowManager.enableEmergencyGesture(true);
        mPhoneWindowManager.overrideIsUserSetupComplete(true);

        for (int i = 0; i < 5; i++) {
            sendKey(KEYCODE_POWER);
        }

        mPhoneWindowManager.assertNoEmergencyLaunch();
        mPhoneWindowManager.verifyNoPowerPress();
    }

    /**
     * When emergency, camera, and the cooldown has been enabled,
     * make sure the following power presses are ignored.
     */
    @Test
    public void testPowerFivePress_EmergencyCameraCooldownEnabled() {
        mPhoneWindowManager.setEmergencyCooldown(true);
        mPhoneWindowManager.enableEmergencyGesture(true);
        mPhoneWindowManager.enableCameraGesture(false);
        mPhoneWindowManager.overrideIsUserSetupComplete(true);

        for (int i = 0; i < 5; i++) {
            sendKey(KEYCODE_POWER);
        }

        mPhoneWindowManager.assertNoEmergencyLaunch();
        mPhoneWindowManager.assertCameraNoLaunch();
        mPhoneWindowManager.verifyNoPowerPress();
    }

    /**
     * Make sure Emergency doesn't launch if it's too fast.
     */
    @Test
    public void testPowerFivePressTooFast() {
        mPhoneWindowManager.setEmergencyCooldown(true);
        mPhoneWindowManager.enableEmergencyGesture(true);
        mPhoneWindowManager.overrideIsUserSetupComplete(true);

        long downTime = INITIAL_EVENT_TIME_MILLIS;
        for (int i = 0; i < 5; i++) {
            sendTimedKey(KEYCODE_POWER, downTime, downTime);
        }

        mPhoneWindowManager.assertNoEmergencyLaunch();
    }

    /**
     * Power long press to show assistant or global actions.
     */
    @Test
    public void testPowerLongPress() {
        mPhoneWindowManager.setEmergencyCooldown(false);
        // Show assistant.
        mPhoneWindowManager.overrideLongPressOnPower(LONG_PRESS_POWER_ASSISTANT);
        sendKey(KEYCODE_POWER, true);
        mPhoneWindowManager.assertSearchManagerLaunchAssist();

        // Show global actions.
        mPhoneWindowManager.overrideLongPressOnPower(LONG_PRESS_POWER_GLOBAL_ACTIONS);
        sendKey(KEYCODE_POWER, true);
        mPhoneWindowManager.assertShowGlobalActionsCalled();
    }

    /**
     * Ignore power press if combination key already triggered.
     */
    @Test
    public void testIgnoreSinglePressWhenCombinationKeyTriggered() {
        mPhoneWindowManager.setEmergencyCooldown(false);
        sendKeyCombination(new int[]{KEYCODE_POWER, KEYCODE_VOLUME_UP}, 0);
        mPhoneWindowManager.assertNoPowerSleep();
    }

    /**
     * When a phone call is active, and INCALL_POWER_BUTTON_BEHAVIOR_HANGUP is enabled, then the
     * power button should only stop phone call. The screen should not be turned off (power sleep
     * should not be activated).
     */
    @Test
    public void testIgnoreSinglePressWhenEndCall() {
        mPhoneWindowManager.setEmergencyCooldown(false);
        mPhoneWindowManager.overrideIncallPowerBehavior(
                Settings.Secure.INCALL_POWER_BUTTON_BEHAVIOR_HANGUP);
        sendKey(KEYCODE_POWER);
        mPhoneWindowManager.assertNoPowerSleep();
    }
}
