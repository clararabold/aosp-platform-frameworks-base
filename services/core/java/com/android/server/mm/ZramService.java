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

package com.android.server.mm;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.os.FileUtils;
import android.os.SystemProperties;
import android.provider.DeviceConfig;
import android.util.Slog;
import android.os.Debug;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * Schedules jobs for triggering zram writeback.
 */
public final class ZramService extends JobService {
    private static final String TAG = "ZramService";
    private static final boolean DEBUG = false;

    private static final ComponentName sZramWriteback =
            new ComponentName("android", ZramService.class.getName());
    private static final int WRITEBACK_IDLE_JOB_ID = 812;
    private static int sZramDeviceId = 0;

    private static final String MM_STAT_PATH = "/sys/block/zram0/mm_stat";
    private static final String BD_STAT_PATH = "/sys/block/zram0/bd_stat";

    private static final String BDEV_SYS = "/sys/block/zram%d/backing_dev";

    private static final String MARK_IDLE_DELAY_PROP = "ro.zram.mark_idle_delay_mins";
    private static final String FIRST_WB_DELAY_PROP = "ro.zram.first_wb_delay_mins";
    private static final String PERIODIC_WB_DELAY_PROP = "ro.zram.periodic_wb_delay_hours";
    private static final String FORCE_WRITEBACK_PROP = "zram.force_writeback";

    private ZramWriteback writeback;

    public static long getLongProperty(String name, long def) {
        return DeviceConfig.getLong(DeviceConfig.NAMESPACE_MMD_NATIVE, "zram." + name,
                SystemProperties.getLong("mm.zram." + name, def));
    }

    public static boolean getBooleanProperty(String name, boolean def) {
        return DeviceConfig.getBoolean(DeviceConfig.NAMESPACE_MMD_NATIVE, "zram." + name,
                SystemProperties.getBoolean("mm.zram." + name, def));
    }

    public static long getCurrentIdleTimeSeconds(long minSeconds, long maxSeconds) {
        long[] mInfos = new long[Debug.MEMINFO_COUNT];
        Debug.getMemInfo(mInfos);
        double memUtilization = 1.0 - ((double) mInfos[Debug.MEMINFO_AVAILABLE])
                / ((double) mInfos[Debug.MEMINFO_TOTAL]);

        // Exponentially decay the age vs. memory utilization. The reason we choose exponential
        // decay is because we want to do as little work as possible when the system is under very
        // low memory pressure. As pressure increases we want to start aggressively shrinking our
        // idle age to force newer pages to be written back/recompressed.
        double LAMBDA = 5.0;
        return (long) ((maxSeconds - minSeconds) * Math.pow(Math.E, -LAMBDA * memUtilization))
                + minSeconds;
    }

    private static boolean isWritebackEnabled() {
        try {
            String backingDev = FileUtils
                    .readTextFile(new File(String.format(BDEV_SYS, sZramDeviceId)), 128, "");
            if (!"none".equals(backingDev.trim())) {
                return true;
            } else {
                Slog.w(TAG, "Writeback device is not set");
            }
        } catch (IOException e) {
            Slog.w(TAG, "Writeback is not enabled on zram");
        }
        return false;
    }

    private static void schedNextWriteback(Context context) {
        int nextWbDelay = SystemProperties.getInt(PERIODIC_WB_DELAY_PROP, 24);
        boolean forceWb = SystemProperties.getBoolean(FORCE_WRITEBACK_PROP, false);
        JobScheduler js = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);

        js.schedule(new JobInfo.Builder(WRITEBACK_IDLE_JOB_ID, sZramWriteback)
                .setMinimumLatency(TimeUnit.HOURS.toMillis(nextWbDelay))
                .setRequiresDeviceIdle(!forceWb)
                .build());
    }

    @Override
    public boolean onStartJob(JobParameters params) {

        if (!isWritebackEnabled()) {
            jobFinished(params, false);
            return false;
        }
        new Thread("ZramWriteback_WritebackIdlePages") {
            @Override
            public void run() {
                // TODO(kawasin): Load mm_stat and bd_stat
                // TODO(kawasin): consider error handling
                writeback.markAndFlushPages(0, 0);
                schedNextWriteback(ZramService.this);
                jobFinished(params, false);
            }
        }.start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        // The thread that triggers the writeback is non-interruptible
        return false;
    }

    /**
     * Schedule the zram writeback job to trigger a writeback when idle
     */
    public static void scheduleZramWriteback(Context context) {
        int markIdleDelay = SystemProperties.getInt(MARK_IDLE_DELAY_PROP, 20);
        int firstWbDelay = SystemProperties.getInt(FIRST_WB_DELAY_PROP, 180);
        boolean forceWb = SystemProperties.getBoolean(FORCE_WRITEBACK_PROP, false);

        JobScheduler js = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);

        // Schedule a one time job to flush idle pages to disk.
        // After the initial writeback, subsequent writebacks are done at interval set
        // by ro.zram.periodic_wb_delay_hours.
        js.schedule(new JobInfo.Builder(WRITEBACK_IDLE_JOB_ID, sZramWriteback)
                .setMinimumLatency(TimeUnit.MINUTES.toMillis(firstWbDelay))
                .setRequiresDeviceIdle(!forceWb)
                .build());
    }
}