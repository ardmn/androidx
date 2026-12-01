/*
 * Copyright 2026 The Android Open Source Project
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

package androidx.wear.compose.remote.material3

import android.content.Context
import androidx.compose.remote.creation.compose.capture.createRemoteCreationDisplayInfo
import androidx.compose.remote.player.compose.test.utils.GoldenScreenshotName
import androidx.compose.remote.player.compose.test.utils.RemoteScreenshotTestRule
import androidx.compose.ui.geometry.Size
import androidx.test.core.app.ApplicationProvider
import androidx.test.filters.MediumTest
import androidx.test.filters.SdkSuppress
import androidx.test.screenshot.matchers.MSSIMMatcher
import androidx.wear.compose.remote.material3.previews.RemoteCurvedProgressFullRing100Progress
import androidx.wear.compose.remote.material3.previews.RemoteCurvedProgressFullRing99Progress
import androidx.wear.compose.remote.material3.util.ComponentContainer
import androidx.wear.compose.remote.material3.util.SCREENSHOT_GOLDEN_DIRECTORY
import org.junit.Rule
import org.junit.Test
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@MediumTest
@SdkSuppress(minSdkVersion = 35, maxSdkVersion = 35)
@RunWith(JUnit4::class)
class RemoteCurvedProgressIndicatorFullRingTest {

    @get:Rule
    val remoteComposeTestRule =
        RemoteScreenshotTestRule(
            moduleDirectory = SCREENSHOT_GOLDEN_DIRECTORY,
            context = ApplicationProvider.getApplicationContext(),
            // The default threshold of 0.98 doesn't catch a pinch in a full ring.
            matcher = MSSIMMatcher(threshold = 0.999),
        )

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val creationDisplayInfo = createRemoteCreationDisplayInfo(context, Size(400f, 400f))

    @Test
    fun indicator_fullRing_99_progress() {
        remoteComposeTestRule.runScreenshotTest(
            goldenScreenshotName =
                goldenNameNextToOtherCurvedGoldens(testName = "indicator_fullRing_99_progress"),
            remoteCreationDisplayInfo = creationDisplayInfo,
        ) {
            ComponentContainer { RemoteCurvedProgressFullRing99Progress() }
        }
    }

    @Test
    fun indicator_fullRing_100_progress() {
        remoteComposeTestRule.runScreenshotTest(
            goldenScreenshotName =
                goldenNameNextToOtherCurvedGoldens(testName = "indicator_fullRing_100_progress"),
            remoteCreationDisplayInfo = creationDisplayInfo,
        ) {
            ComponentContainer { RemoteCurvedProgressFullRing100Progress() }
        }
    }

    /** Names the golden as if [testName] were in [RemoteCurvedProgressIndicatorTest]. */
    private fun goldenNameNextToOtherCurvedGoldens(testName: String): GoldenScreenshotName =
        GoldenScreenshotName(
            description =
                Description.createTestDescription(
                    RemoteCurvedProgressIndicatorTest::class.java,
                    testName,
                )
        )
}
