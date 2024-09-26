/*
 * Copyright (C) 2024 The Android Open Source Project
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

package com.android.internal.testproguard;

import android.content.Context;
import android.content.pm.PackageManager;

public final class TestSystemFeatures {
    private static final String TAG = "Test";

    public static void test(Context context) {
        testCurrent(context);
        testFeatureArg_Program(context);
        testFeatureArg_Program_NoContext();
        testFeatureArg_Library(context);
    }

    private static void testCurrent(Context context) {
        if (RoSystemFeatures.hasFeaturePc(context)) {
            // Stripped w/ opt
            // Stripped w/ shrink
            android.util.Log.i(TAG, "hasFeaturePc");
        }
    }

    private static void testFeatureArg_Program(Context context) {
        if (RoSystemFeatures.hasFeature(context, PackageManager.FEATURE_PC)) {
            // NOT stripped w/ opt, but should be.
            android.util.Log.i(TAG, "hasFeature(Pc)");
        }
    }

    private static void testFeatureArg_Program_NoContext() {
        if (RoSystemFeatures.hasFeatureNoContext(PackageManager.FEATURE_PC)) {
            // NOT stripped w/ opt, but should be.
            android.util.Log.i(TAG, "hasFeatureNoContext(Pc)");
        }
    }

    private static void testFeatureArg_Library(Context context) {
        if (RoSystemFeaturesLib.hasFeature(context, PackageManager.FEATURE_PC)) {
            // NOT stripped w/ opt, and shouldn't be due to libraryjars boundary.
            android.util.Log.i(TAG, "lib_hasFeature(Pc)");
        }
    }

    private static void testBasic(Context context) {
        android.util.Log.i(TAG, "THIS_IS_BROKEN");
    }
}
