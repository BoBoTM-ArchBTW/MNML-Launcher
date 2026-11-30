package com.mnml.launcher

import com.mnml.launcher.data.update.GitHubUpdateRepository
import com.mnml.launcher.data.update.VersionComparator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun versionComparatorHandlesSemverAndVPrefix() {
        assertTrue(VersionComparator.isNewer("v0.3.0", "0.2.0"))
        assertTrue(VersionComparator.isNewer("0.10.0", "0.9.5"))
        assertTrue(VersionComparator.isNewer("1.0.0", "0.99.9"))
        assertFalse(VersionComparator.isNewer("v0.3.0", "0.3.0"))
        assertFalse(VersionComparator.isNewer("0.2.9", "0.3.0"))
    }

    @Test
    fun parseReleaseJsonExtractsApkAssetAndChangelog() {
        val sampleJson = """
            {
              "tag_name": "v0.3.0",
              "draft": false,
              "prerelease": false,
              "html_url": "https://github.com/BoBoTM-ArchBTW/MNML-Launcher/releases/tag/v0.3.0",
              "body": "## What's New\n- In-app OTA updates via GitHub Releases\n- Permanent release signing key",
              "assets": [
                {
                  "name": "checksums.txt",
                  "size": 120,
                  "browser_download_url": "https://github.com/BoBoTM-ArchBTW/MNML-Launcher/releases/download/v0.3.0/checksums.txt"
                },
                {
                  "name": "MNML-v0.3.0.apk",
                  "size": 2621440,
                  "browser_download_url": "https://github.com/BoBoTM-ArchBTW/MNML-Launcher/releases/download/v0.3.0/MNML-v0.3.0.apk"
                }
              ]
            }
        """.trimIndent()

        val release = GitHubUpdateRepository.parseReleaseJson(sampleJson)
        assertNotNull(release)
        assertEquals("v0.3.0", release!!.tagName)
        assertEquals("0.3.0", release.versionName)
        assertEquals("MNML-v0.3.0.apk", release.apkFileName)
        assertEquals(2621440L, release.apkSizeBytes)
        assertTrue(release.releaseNotes.contains("In-app OTA updates"))
    }

    @Test
    fun parseReleaseJsonSkipsDraftsOrReleasesWithoutApk() {
        val draftJson = """{"tag_name":"v0.4.0","draft":true,"prerelease":false,"assets":[]}"""
        assertNull(GitHubUpdateRepository.parseReleaseJson(draftJson))

        val noApkJson = """{"tag_name":"v0.4.0","draft":false,"prerelease":false,"assets":[{"name":"notes.txt","size":10,"browser_download_url":"https://example.com/notes.txt"}]}"""
        assertNull(GitHubUpdateRepository.parseReleaseJson(noApkJson))
    }

    @Test
    fun releaseNotesFormatterSelectsLanguageAndCleansMarkdown() {
        val raw = """
            [EN]
            - **Live clock editor** on home screen
            - Drag edges to resize widgets

            [CS]
            - **Živá úprava hodin** na domovské obrazovce
            - Roztahování widgetů za okraje
        """.trimIndent()

        val en = com.mnml.launcher.data.update.ReleaseNotesFormatter.formatForLanguage(raw, isCzech = false)
        val cs = com.mnml.launcher.data.update.ReleaseNotesFormatter.formatForLanguage(raw, isCzech = true)

        assertEquals("• Live clock editor on home screen\n• Drag edges to resize widgets", en)
        assertEquals("• Živá úprava hodin na domovské obrazovce\n• Roztahování widgetů za okraje", cs)
    }
}
