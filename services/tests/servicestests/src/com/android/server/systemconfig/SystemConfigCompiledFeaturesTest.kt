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

package com.android.server.systemconfig

import android.content.Context
import android.content.pm.FeatureInfo
import android.util.Xml

import androidx.test.filters.SmallTest
import androidx.test.platform.app.InstrumentationRegistry
import com.android.server.SystemConfig
import com.google.common.truth.Truth.assertThat
import org.junit.runner.RunWith
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@SmallTest
@RunWith(AndroidJUnit4::class)
class SystemConfigCompiledFeaturesTest {

    companion object {
        private const val FEATURE_ONE = "feature.test.1"
        private const val FEATURE_TWO = "feature.test.2"

        fun featureInfo(featureName: String) = FeatureInfo().apply { name = featureName }

        fun String.asFeaturePair() = Pair(this, featureInfo(this))
    }

    private val context: Context = InstrumentationRegistry.getInstrumentation().context

    @get:Rule
    val tempFolder = TemporaryFolder(context.filesDir)

    private val injector = TestInjector()

    private var uniqueCounter = 0

    @Test
    fun empty() {
        assertFeatures().isEmpty()
    }

    @Test
    fun compiledAvailable() {
        injector.addCompileTimeAvailableFeature(FEATURE_ONE)
        injector.addCompileTimeAvailableFeature(FEATURE_TWO)
        assertFeatures().containsAtLeastEntriesIn(injector.getCompileTimeAvailableFeatures())
    }

    @Test
    fun compiledAndRuntimeAvailable_Exclusive() {
        injector.addCompileTimeAvailableFeature(FEATURE_ONE)
        """
            <permission>
                <feature name="$FEATURE_TWO" />
            </permission>
        """.write()
        assertFeatures().containsAtLeastEntriesIn(
            mapOf(FEATURE_ONE.asFeaturePair(),
                  FEATURE_TWO.asFeaturePair()))
    }

    @Test
    fun compiledAndRuntimeAvailable_Inclusive() {
        injector.addCompileTimeAvailableFeature(FEATURE_ONE)
        """
            <permission>
                <feature name="$FEATURE_ONE" />
                <feature name="$FEATURE_TWO" />
            </permission>
        """.write()
        assertFeatures().containsAtLeastEntriesIn(
            mapOf(FEATURE_ONE.asFeaturePair(),
                  FEATURE_TWO.asFeaturePair()))
    }

    @Test
    fun compiledAvailableRuntimeUnavailable() {
        injector.addCompileTimeAvailableFeature(FEATURE_ONE)
        """
            <permission>
                <unavailable-feature name="$FEATURE_ONE" />
            </permission>
        """.write()
        assertFeatures().containsAtLeastEntriesIn(injector.getCompileTimeAvailableFeatures())
    }

    @Test
    fun compiledUnavailable() {
        injector.addCompileTimeUnavailableFeature(FEATURE_ONE)
        assertFeatures().doesNotContainKey(FEATURE_ONE)
    }

    @Test
    fun compiledAndRuntimeUnavailable() {
        injector.addCompileTimeUnavailableFeature(FEATURE_ONE)
        """
            <permission>
                <unavailable-feature name="$FEATURE_ONE" />
            </permission>
        """.write()
        assertFeatures().doesNotContainKey(FEATURE_ONE)
    }

    @Test
    fun compiledUnavailableRuntimeAvailable_Exclusive() {
        injector.addCompileTimeUnavailableFeature(FEATURE_ONE)
        """
            <permission>
                <feature name="$FEATURE_TWO" />
            </permission>
        """.write()
        assertFeatures().doesNotContainKey(FEATURE_ONE)
        assertFeatures().containsKey(FEATURE_TWO)
    }

    @Test
    fun compiledUnavailableRuntimeAvailable_Inclusive() {
        injector.addCompileTimeUnavailableFeature(FEATURE_ONE)
        """
            <permission>
                <feature name="$FEATURE_ONE" />
            </permission>
        """.write()
        assertFeatures().doesNotContainKey(FEATURE_ONE)
    }

    private fun String.write() = tempFolder.root.resolve("${uniqueCounter++}.xml")
            .writeText(this.trimIndent())

    private fun assertFeatures() = SystemConfig(false, injector).apply {
        val parser = Xml.newPullParser()
        readPermissions(parser, tempFolder.root, 0)
    }.let { assertThat(it.availableFeatures) }

    internal class TestInjector() : SystemConfig.Injector() {
        private val compiledAvailableFeatures = mutableMapOf<String, FeatureInfo>()
        private val compiledUnavailableFeatures = mutableSetOf<String>()

        fun addCompileTimeAvailableFeature(featureName: String) {
            compiledAvailableFeatures[featureName] = featureInfo(featureName)
        }

        fun addCompileTimeUnavailableFeature(featureName: String) {
            compiledUnavailableFeatures.add(featureName)
        }

        override fun isCompileTimeAvailableFeature(featureName: String, version: Int): Boolean {
            return compiledAvailableFeatures.containsKey(featureName)
        }

        override fun isCompileTimeUnavailableFeature(featureName: String, version: Int): Boolean {
            return compiledUnavailableFeatures.contains(featureName)
        }

        override fun getCompileTimeAvailableFeatures(): Map<String, FeatureInfo> {
            return compiledAvailableFeatures
        }
    }
}
