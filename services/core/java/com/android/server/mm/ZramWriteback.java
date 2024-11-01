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

import android.os.FileUtils;
import android.util.Pair;
import android.util.Slog;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Deque;
import java.util.LinkedList;

public class ZramWriteback {
    private static final String TAG = ZramWriteback.class.getName();

    private static final long PAGE_SIZE = 4096;
    // 300 MiB worth of pages
    private static final long DEFAULT_MAX_PAGES = (300 << 20) / PAGE_SIZE;
    // 5 MiB worth of pages
    private static final long DEFAULT_MIN_PAGES = (5 << 20) / PAGE_SIZE;
    // 1 GiB worth of pages
    private static final long DEFAULT_MAX_PAGES_PER_DAY = (1 << 30) / PAGE_SIZE;
    private static final long BPS = 100 * 100;


    public ZramWriteback(long totalZramPages, long totalBackingDevicePages) {
        assert totalZramPages > 0;
        assert totalBackingDevicePages > 0;
        mTotalZramPages = totalZramPages;
        mTotalBackingDevicePages = totalBackingDevicePages;
    }

    private final long mTotalZramPages;
    private final long mTotalBackingDevicePages;
    private final Deque<Pair<Instant, Long>> mHistory = new LinkedList<>();

    public void markAndFlushPages(long originalDataSize, long pagesInBackingDevice) {
        long dailyLimit = computeWritebackDailyLimit();
        if (dailyLimit == 0) {
            return;
        }
        long maxPages = computeWritebackLimit(originalDataSize, pagesInBackingDevice);
        maxPages = Math.min(maxPages, dailyLimit);

        long minIdleSeconds = ZramService.getLongProperty("writeback.idle_min_time_seconds",
                DEFAULT_MAX_PAGES);
        long maxIdleSeconds = ZramService.getLongProperty("writeback.idle_max_time_seconds",
                DEFAULT_MAX_PAGES);

        if (ZramService.getBooleanProperty("writeback.huge_idle_enabled", true)) {
            long pagesWrittenBack = writeback(maxPages, minIdleSeconds, maxIdleSeconds,
                    "huge_idle");
            if (pagesWrittenBack > 0) {
                Slog.i(TAG, "huge idle pages written to disk is " + pagesWrittenBack);
            }
            maxPages -= pagesWrittenBack;
        }

        if (ZramService.getBooleanProperty("writeback.idle_enabled", true)) {
            long pagesWrittenBack = writeback(maxPages, minIdleSeconds, maxIdleSeconds, "idle");
            if (pagesWrittenBack > 0) {
                Slog.i(TAG, "idle pages written to disk is " + pagesWrittenBack);
            }
            maxPages -= pagesWrittenBack;
        }

        if (ZramService.getBooleanProperty("writeback.huge_enabled", true)) {
            long pagesWrittenBack = writeback(maxPages, minIdleSeconds, maxIdleSeconds, "huge");
            if (pagesWrittenBack > 0) {
                Slog.i(TAG, "huge pages written to disk is " + pagesWrittenBack);
            }
        }
    }

    private long writeback(long maxPages, long minIdleSeconds, long maxIdleSeconds, String mode) {
        long idleSeconds = ZramService.getCurrentIdleTimeSeconds(minIdleSeconds, maxIdleSeconds);
        // TODO(kawasin): adjust duration with suspend duration
        long pagesWrittenBack = writebackBinder(maxPages, idleSeconds, "huge_idle");
        mHistory.addFirst(new Pair<>(Instant.now(), pagesWrittenBack));
        return pagesWrittenBack;
    }

    // TODO(kawasin): Replace this with Binder call.
    private static long writebackBinder(long maxPages, long idleDurationSeconds, String mode) {
        try {
            FileUtils.stringToFile(new File("/sys/block/zram0/writeback_limit"),
                    Long.toString(maxPages));
            long writebackLimit = Integer.parseInt(
                    FileUtils.readTextFile(new File("/sys/block/zram0/writeback_limit"), 100,
                            null));

            // MarkIdle
            FileUtils.stringToFile(new File("/sys/block/zram0/idle"),
                    Long.toString(idleDurationSeconds));
            // Writeback
            FileUtils.stringToFile(new File("/sys/block/zram0/writeback"), mode);
            long writebackLimitAfter = Integer.parseInt(
                    FileUtils.readTextFile(new File("/sys/block/zram0/writeback_limit"), 100,
                            null));

            long pagesWrittenback = writebackLimit - writebackLimitAfter;
            if (pagesWrittenback < 0) {
                Slog.e(TAG, String.format("writeback_limit increased from %d to %d", writebackLimit,
                        writebackLimitAfter));
                return 0;
            }
            return pagesWrittenback;
        } catch (IOException e) {
            Slog.e(TAG, "Failed to write", e);
        }
        return 0;
    }

    // We need to decide how many pages we will want to write back total, this includes huge and
    // idle if they are both enabled. The calculation is based on zram utilization, writeback
    // utilization, and memory pressure.
    private long computeWritebackLimit(long originalDataSize, long pagesInBackingDevice) {
        long maxPages = ZramService.getLongProperty("writeback.max_pages", DEFAULT_MAX_PAGES);
        long minPages = ZramService.getLongProperty("writeback.min_pages", DEFAULT_MIN_PAGES);
        // TODO(kawasin): I don't think we need to calculate this with BPS, but just use double.
        long zramUtilizationBps = originalDataSize / PAGE_SIZE * BPS / mTotalZramPages;
        long n = zramUtilizationBps * maxPages / BPS;

        // And try to limit it to the approximate number of free backing device pages (if it's
        // less).
        long freeBackingDevicePages = mTotalBackingDevicePages - pagesInBackingDevice;
        n = Math.min(n, freeBackingDevicePages);

        if (n < minPages) {
            // Configured to not writeback fewer than configured min_pages.
            return 0;
        }

        // Finally enforce the limits, we won't even attempt writeback if we cannot writeback at
        // least the min, and we will cap to the max if it's greater.
        n = Math.min(n, maxPages);

        return n;
    }

    private long computeWritebackDailyLimit() {
        long maxPagePerDay = ZramService.getLongProperty("writeback.max_pages_per_day",
                DEFAULT_MAX_PAGES_PER_DAY);
        while (!mHistory.isEmpty() && Duration.between(
                mHistory.getLast().first, Instant.now()).compareTo(Duration.ofDays(1)) <= 0) {
            mHistory.removeLast();
        }
        long sum = 0;
        for (Pair<Instant, Long> item : mHistory) {
            sum += item.second;
        }
        if (sum >= maxPagePerDay) {
            return 0;
        }
        return maxPagePerDay - sum;
    }
}
