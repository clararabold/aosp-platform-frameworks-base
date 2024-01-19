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

import com.android.systemui.log.table.Diffable
import com.android.systemui.log.table.TableRowLogger

data class ImsCapabilities(
    /** Whether the MmTelFeature supports Voice calling */
    val isVoiceCapable: Boolean = false,
    /** Whether the MmTelFeature supports Video */
    val isVideoCapable: Boolean = false,
) : Diffable<ImsCapabilities> {
    override fun logDiffs(prevVal: ImsCapabilities, row: TableRowLogger) {
        if (prevVal.isVoiceCapable != isVoiceCapable) {
            row.logChange(COL_VOICE_CAPABLE, isVoiceCapable)
        }
        if (prevVal.isVideoCapable != isVideoCapable) {
            row.logChange(COL_VIDEO_CAPABLE, isVideoCapable)
        }
    }

    companion object {
        const val COL_VOICE_CAPABLE = "isVoiceCapable"
        const val COL_VIDEO_CAPABLE = "isVideoCapable"
    }
}

