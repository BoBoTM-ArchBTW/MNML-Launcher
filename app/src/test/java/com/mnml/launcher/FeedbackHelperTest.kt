package com.mnml.launcher

import com.mnml.launcher.data.feedback.FeedbackHelper
import com.mnml.launcher.data.feedback.FeedbackType
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackHelperTest {

    @Test
    fun buildsEncodedBugAndFeatureGitHubIssueUrls() {
        val bugUrl = FeedbackHelper.buildGitHubIssueUrl(
            type = FeedbackType.BUG,
            title = "Clock overlap",
            description = "Happens after rotation",
            appVersion = "1.1.0-beta.2",
            androidVersion = "Android 15 (SDK 35)",
            deviceModel = "Nothing Phone (2)",
            hasScreenshot = true
        )
        assertTrue(bugUrl.startsWith("https://github.com/BoBoTM-ArchBTW/MNML-Launcher/issues/new?"))
        assertTrue(bugUrl.contains("labels=bug"))
        assertTrue(bugUrl.contains("Clock+overlap"))
        assertTrue(bugUrl.contains("1.1.0-beta.2"))
        assertTrue(bugUrl.contains("Screenshot"))

        val featUrl = FeedbackHelper.buildGitHubIssueUrl(
            type = FeedbackType.FEATURE,
            title = "Add Doto font",
            description = "Love dot matrix style",
            appVersion = "1.1.0-beta.2",
            androidVersion = "Android 15 (SDK 35)",
            deviceModel = "Pixel",
            hasScreenshot = false
        )
        assertTrue(featUrl.contains("labels=enhancement"))
        assertTrue(featUrl.contains("Add+Doto+font"))
    }
}
