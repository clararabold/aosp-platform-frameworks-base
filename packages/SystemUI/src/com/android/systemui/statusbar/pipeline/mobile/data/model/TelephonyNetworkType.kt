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

package com.android.systemui.statusbar.pipeline.mobile.data.model

import android.telephony.TelephonyManager
import com.android.systemui.log.table.Diffable
import com.android.systemui.log.table.TableRowLogger

/** Internal enum representation of the telephony network type */
enum class TelephonyNetworkType : Diffable<TelephonyNetworkType> {
    UNKNOWN,
    GPRS,
    EDGE,
    UMTS,
    CDMA,
    EVDO_0,
    EVDO_A,
    OnexRTT,
    HSDPA,
    HSUPA,
    HSPA,
    IDEN,
    EVDO_B,
    LTE,
    EHRPD,
    HSPAP,
    GSM,
    TD_SCDMA,
    IWLAN,
    LTE_CA,
    NR,
    Invalid;

    override fun logDiffs(prevVal: TelephonyNetworkType, row: TableRowLogger) {
        if (prevVal != this) {
            row.logChange(COL_NETWORK_TYPE, name)
        }
    }

    companion object {
        private const val COL_NETWORK_TYPE = "NetworkType"
    }
}

fun /*@receiver:TelephonyManager.NetworkType*/ Int.toTelephonyNetworkType(): TelephonyNetworkType =
    when (this) {
        TelephonyManager.NETWORK_TYPE_GPRS -> TelephonyNetworkType.GPRS
        TelephonyManager.NETWORK_TYPE_EDGE -> TelephonyNetworkType.EDGE
        TelephonyManager.NETWORK_TYPE_UMTS -> TelephonyNetworkType.UMTS
        TelephonyManager.NETWORK_TYPE_CDMA -> TelephonyNetworkType.CDMA
        TelephonyManager.NETWORK_TYPE_EVDO_0 -> TelephonyNetworkType.EVDO_0
        TelephonyManager.NETWORK_TYPE_EVDO_A -> TelephonyNetworkType.EVDO_A
        TelephonyManager.NETWORK_TYPE_1xRTT -> TelephonyNetworkType.OnexRTT
        TelephonyManager.NETWORK_TYPE_HSDPA -> TelephonyNetworkType.HSDPA
        TelephonyManager.NETWORK_TYPE_HSUPA -> TelephonyNetworkType.HSUPA
        TelephonyManager.NETWORK_TYPE_HSPA -> TelephonyNetworkType.HSPA
        TelephonyManager.NETWORK_TYPE_IDEN -> TelephonyNetworkType.IDEN
        TelephonyManager.NETWORK_TYPE_EVDO_B -> TelephonyNetworkType.EVDO_B
        TelephonyManager.NETWORK_TYPE_LTE -> TelephonyNetworkType.LTE
        TelephonyManager.NETWORK_TYPE_EHRPD -> TelephonyNetworkType.EHRPD
        TelephonyManager.NETWORK_TYPE_HSPAP -> TelephonyNetworkType.HSPAP
        TelephonyManager.NETWORK_TYPE_GSM -> TelephonyNetworkType.GSM
        TelephonyManager.NETWORK_TYPE_TD_SCDMA -> TelephonyNetworkType.TD_SCDMA
        TelephonyManager.NETWORK_TYPE_IWLAN -> TelephonyNetworkType.IWLAN
        TelephonyManager.NETWORK_TYPE_LTE_CA -> TelephonyNetworkType.LTE_CA
        TelephonyManager.NETWORK_TYPE_NR -> TelephonyNetworkType.NR
        TelephonyManager.NETWORK_TYPE_UNKNOWN -> TelephonyNetworkType.UNKNOWN
        else -> TelephonyNetworkType.Invalid
    }