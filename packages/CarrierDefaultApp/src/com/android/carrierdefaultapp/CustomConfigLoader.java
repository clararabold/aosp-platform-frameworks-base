/*
 * Copyright (C) 2016 The Android Open Source Project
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
package com.android.carrierdefaultapp;

import android.content.Context;
import android.content.Intent;
import android.os.PersistableBundle;
import android.telephony.CarrierConfigManager;
import android.telephony.Rlog;
import android.text.TextUtils;
import android.util.Log;
import android.util.Pair;

import com.android.internal.telephony.TelephonyIntents;
import com.android.internal.util.ArrayUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * Default carrier app allows carrier customization. Carriers could configure a list
 * of supported carrier actions to act upon certain signal or even different args of the same
 * signal. This allows different interpretations of the signal between carriers
 * and could easily alter the app's behavior in a configurable way.
 * This helper class loads and parses the carrier configs and return a list of
 * predefined carrier action idx for the given input signal.
 */
public class CustomConfigLoader {
    // delimiters for parsing carrier configs
    private static final String INTRA_GROUP_DELIMITER = "\\s*,\\s*";
    private static final String INTER_GROUP_DELIMITER = "\\s*:\\s*";

    private static final String TAG = CustomConfigLoader.class.getSimpleName();
    private static final boolean VDBG = Rlog.isLoggable(TAG, Log.VERBOSE);

    // return a list of carrier action idx for the given signal based on the carrier config.
    // Example: input intent TelephonyIntent.ACTION_CARRIER_SIGNAL_REQUEST_NETWORK_FAILED
    // This intent allows fined-grained matching based on both intent type & extra values:
    // apnType and errorCode.
    // apnType read from passing intent is "default" and errorCode is 0x26 for example and
    // returned carrier config from carrier_default_actions_on_redirection_string_array is
    // {
    //      "default, 0x26(NETWORK_FAILURE):1,4",
    //      "default, 0x70(APN_TYPE_CONFLICT):2,3"
    // }
    // based on the matching rule, [1, 4] will be returned as the action index list.
    public static List<Integer> loadCarrierActionList(Context context, Intent intent) {
        CarrierConfigManager carrierConfigManager = (CarrierConfigManager) context.getSystemService(
                Context.CARRIER_CONFIG_SERVICE);
        List<Integer> ret = null;
        if (carrierConfigManager == null) {
            Rlog.e(TAG, "load carrier config failure with carrier config manager uninitialized");
            return null;
        }
        PersistableBundle b = carrierConfigManager.getConfig();
        if (b != null) {
            String[] configs = null;
            // used for intents which allow fine-grained interpretation based on intent extras
            String arg1 = null;
            String arg2 = null;
            switch (intent.getAction()) {
                case TelephonyIntents.ACTION_CARRIER_SIGNAL_REDIRECTED:
                    configs = b.getStringArray(CarrierConfigManager
                            .KEY_CARRIER_DEFAULT_ACTIONS_ON_REDIRECTION_STRING_ARRAY);
                    break;
                case TelephonyIntents.ACTION_CARRIER_SIGNAL_REQUEST_NETWORK_FAILED:
                    configs = b.getStringArray(CarrierConfigManager
                            .KEY_CARRIER_DEFAULT_ACTIONS_ON_DCFAILURE_STRING_ARRAY);
                    arg1 = intent.getStringExtra(TelephonyIntents.EXTRA_APN_TYPE_KEY);
                    arg2 = intent.getStringExtra(TelephonyIntents.EXTRA_ERROR_CODE_KEY);
                    break;
                default:
                    Rlog.e(TAG, "load carrier config failure with un-configured key: " +
                            intent.getAction());
                    break;
            }
            if (!ArrayUtils.isEmpty(configs)) {
                for (String config : configs) {
                    // parse each entry until find the entry with matching signal & args
                    List<Integer> actionList = matchConfig(config, arg1, arg2);
                    if (!actionList.isEmpty()) {
                        if (ret == null) {
                            // first match
                            if (VDBG) Rlog.d(TAG, "found match action list: " +
                                    actionList.toString());
                            ret = actionList;
                        } else {
                            // there should be only one match, considered as bad config otherwise
                            Rlog.e(TAG, "bad config with multiple matched entries: "
                                    + actionList.toString());
                        }
                        return ret;
                    }
                }
            }
            Rlog.d(TAG, "no matching entry for signal: " + intent.getAction() + "arg1: " + arg1
                    + "arg2: " + arg2);
        }
        return null;
    }

    // passing arg1, arg2 should match the format of the config
    // case 1: config {actionIdx1, actionIdx2...} both arg1 and arg2 must be null
    // case 2: config {arg1, arg2 : actionIdx1, actionIdx2...} requires full match of non-null args
    // case 3: config {arg1 : actionIdx1, actionIdx2...} only need to match arg1
    private static List<Integer> matchConfig(String config, String arg1, String arg2) {
        String[] splitStr = config.trim().split(INTER_GROUP_DELIMITER, 2);
        String actionStr = null;

        if (splitStr.length == 1 && arg1 == null && arg2 == null) {
            // case 1
            actionStr = splitStr[0];
        } else if (splitStr.length == 2 && arg1 != null && arg2 != null) {
            // case 2
            String[] args = splitStr[0].split(INTRA_GROUP_DELIMITER);
            if (args.length == 2 && TextUtils.equals(arg1, args[0]) &&
                    TextUtils.equals(arg2, args[1])) {
                actionStr = splitStr[1];
            }
        } else if ((splitStr.length == 2) && (arg1 != null) && (arg2 == null)) {
            // case 3
            String[] args = splitStr[0].split(INTRA_GROUP_DELIMITER);
            if (args.length == 1 && TextUtils.equals(arg1, args[0])) {
                actionStr = splitStr[1];
            }
        }
        // convert from string -> action idx list if found a matching entry
        String[] actions = null;
        if (!TextUtils.isEmpty(actionStr)) {
            actions = actionStr.split(INTRA_GROUP_DELIMITER);
        }
        if (!ArrayUtils.isEmpty(actions)) {
            List<Integer> ret = new ArrayList<>();
            for (String idx : actions) {
                try {
                    ret.add(Integer.parseInt(idx));
                } catch (NumberFormatException e) {
                    Rlog.e(TAG, "NumberFormatException on " + idx);
                    return null;
                }
            }
            return ret;
        }
        return null;
    }
}
