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

package android.platform.test.ravenwood;

import android.app.AppCompatCallbacks;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.hardware.SerialManager;
import android.os.ServiceManager;
import android.os.SystemClock;
import android.ravenwood.example.BlueManager;
import android.ravenwood.example.RedManager;
import android.util.ArrayMap;
import android.util.ArraySet;

import com.android.server.LocalServices;
import com.android.server.SystemService;
import com.android.server.SystemServiceManager;
import com.android.server.compat.PlatformCompat;
import com.android.server.compat.PlatformCompatNative;
import com.android.server.utils.TimingsTraceAndSlog;

import java.util.List;
import java.util.Set;

public class RavenwoodSystemServer {

    static final String ANDROID_PACKAGE_NAME = "android";

    /**
     * Set of services that we know how to provide under Ravenwood. We keep this set distinct
     * from {@code com.android.server.SystemServer} to give us the ability to choose either
     * "real" or "fake" implementations based on the commitments of the service owner.
     *
     * Map from {@code FooManager.class} to the {@code com.android.server.SystemService}
     * lifecycle class name used to instantiate and drive that service.
     */
    private static final ArrayMap<Class<?>, String> sKnownServices = new ArrayMap<>();

    static {
        // Services provided by a typical shipping device
        sKnownServices.put(ClipboardManager.class,
                "com.android.server.FakeClipboardService$Lifecycle");
        sKnownServices.put(SerialManager.class,
                "com.android.server.SerialService$Lifecycle");

        // Additional services we provide for testing purposes
        sKnownServices.put(BlueManager.class,
                "com.android.server.example.BlueManagerService$Lifecycle");
        sKnownServices.put(RedManager.class,
                "com.android.server.example.RedManagerService$Lifecycle");
    }

    private static Set<Class<?>> sStartedServices;
    private static TimingsTraceAndSlog sTimings;
    private static SystemServiceManager sServiceManager;

    public static void init(RavenwoodConfig config) {
        // Always start PlatformCompat, regardless of the requested services.
        startPlatformCompat(config, config.mState.mSystemServerContext);

        // Avoid overhead if no services required
        if (config.mServicesRequired.isEmpty()) return;

        sStartedServices = new ArraySet<>();
        sTimings = new TimingsTraceAndSlog();
        sServiceManager = new SystemServiceManager(config.mState.mSystemServerContext);
        sServiceManager.setStartInfo(false,
                SystemClock.elapsedRealtime(),
                SystemClock.uptimeMillis());
        LocalServices.addService(SystemServiceManager.class, sServiceManager);

        startServices(config.mServicesRequired);
        sServiceManager.sealStartedServices();

        // TODO: expand to include additional boot phases when relevant
        sServiceManager.startBootPhase(sTimings, SystemService.PHASE_SYSTEM_SERVICES_READY);
        sServiceManager.startBootPhase(sTimings, SystemService.PHASE_BOOT_COMPLETED);
    }

    private static void startPlatformCompat(RavenwoodConfig config, Context context) {
        // Copied from SystemServer.java. TODO: Reuse the real code.
        PlatformCompat platformCompat = new PlatformCompat(context);
        ServiceManager.addService(Context.PLATFORM_COMPAT_SERVICE, platformCompat);

// TODO: Do we need it?
        ServiceManager.addService(Context.PLATFORM_COMPAT_NATIVE_SERVICE,
                new PlatformCompatNative(platformCompat));

// TODO: Move this part to client process initialization.

// From ProcessList
//        app.setDisabledCompatChanges(null);
//        app.setLoggableCompatChanges(null);
//        if (mPlatformCompat != null) {-
//            app.setDisabledCompatChanges(mPlatformCompat.getDisabledChanges(app.info));
//            app.setLoggableCompatChanges(mPlatformCompat.getLoggableChanges(app.info));
//        }

        // Compat framework only uses the package name and the target SDK level.
        ApplicationInfo appInfo = new ApplicationInfo();
        appInfo.packageName = config.mTargetPackageName;
        appInfo.targetSdkVersion = config.mTargetSdkLevel;

        var disabledChanges = platformCompat.getDisabledChanges(appInfo);
        var loggableChanges = platformCompat.getLoggableChanges(appInfo);

        AppCompatCallbacks.install(disabledChanges, loggableChanges);
    }

    public static void reset(RavenwoodConfig config) {
        // TODO: consider introducing shutdown boot phases

        LocalServices.removeServiceForTest(SystemServiceManager.class);
        sServiceManager = null;
        sTimings = null;
        sStartedServices = null;
    }

    private static void startServices(List<Class<?>> serviceClasses) {
        for (Class<?> serviceClass : serviceClasses) {
            // Quietly ignore duplicate requests if service already started
            if (sStartedServices.contains(serviceClass)) continue;
            sStartedServices.add(serviceClass);

            final String serviceName = sKnownServices.get(serviceClass);
            if (serviceName == null) {
                throw new RuntimeException("The requested service " + serviceClass
                        + " is not yet supported under the Ravenwood deviceless testing "
                        + "environment; consider requesting support from the API owner or "
                        + "consider using Mockito; more details at go/ravenwood-docs");
            }

            // Start service and then depth-first traversal of any dependencies
            final SystemService instance = sServiceManager.startService(serviceName);
            startServices(instance.getDependencies());
        }
    }
}
