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

    @Test
    fun versionComparatorOrdersBetaAndStableCorrectly() {
        assertTrue(VersionComparator.isNewer("v0.8.0-beta.1", "0.7.0"))
        assertTrue(VersionComparator.isNewer("v0.8.0-beta.2", "0.8.0-beta.1"))
        assertTrue(VersionComparator.isNewer("v0.8.0-beta.10", "0.8.0-beta.2"))
        assertTrue(VersionComparator.isNewer("v0.8.0", "0.8.0-beta.2"))
        assertFalse(VersionComparator.isNewer("v0.8.0-beta.1", "0.8.0"))
        assertFalse(VersionComparator.isNewer("v0.7.0", "0.8.0-beta.1"))
    }

    @Test
    fun parseReleasesListJsonRespectsStableAndBetaChannels() {
        val releasesJson = """
            [
              {
                "tag_name": "v0.9.0-beta.1",
                "draft": false,
                "prerelease": true,
                "html_url": "https://example.com/v0.9.0-beta.1",
                "body": "[EN]\n- Beta feature",
                "assets": [
                  {"name": "MNML-v0.9.0-beta.1.apk", "size": 2700000, "browser_download_url": "https://example.com/beta.apk"}
                ]
              },
              {
                "tag_name": "v0.8.0",
                "draft": false,
                "prerelease": false,
                "html_url": "https://example.com/v0.8.0",
                "body": "[EN]\n- Stable feature",
                "assets": [
                  {"name": "MNML-v0.8.0.apk", "size": 2700000, "browser_download_url": "https://example.com/stable.apk"}
                ]
              }
            ]
        """.trimIndent()

        val stable = GitHubUpdateRepository.parseReleasesListJson(
            releasesJson,
            com.mnml.launcher.data.prefs.UpdateChannel.STABLE
        )
        val beta = GitHubUpdateRepository.parseReleasesListJson(
            releasesJson,
            com.mnml.launcher.data.prefs.UpdateChannel.BETA
        )

        assertNotNull(stable)
        assertEquals("v0.8.0", stable!!.tagName)
        assertFalse(stable.isPrerelease)

        assertNotNull(beta)
        assertEquals("v0.9.0-beta.1", beta!!.tagName)
        assertTrue(beta.isPrerelease)
    }

    @Test
    fun parseReleasesAtomHandlesChannelsAndSorting() {
        val sampleAtom = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <link rel="alternate" type="text/html" href="https://github.com/BoBoTM-ArchBTW/MNML-Launcher/releases/tag/v1.3.0-beta.2"/>
                <content type="html">&lt;p&gt;[EN]&lt;/p&gt;&lt;ul&gt;&lt;li&gt;No rate limits&lt;/li&gt;&lt;/ul&gt;</content>
              </entry>
              <entry>
                <link rel="alternate" type="text/html" href="https://github.com/BoBoTM-ArchBTW/MNML-Launcher/releases/tag/v1.2.0"/>
                <content type="html">&lt;p&gt;Stable release&lt;/p&gt;</content>
              </entry>
            </feed>
        """.trimIndent()

        val beta = GitHubUpdateRepository.parseReleasesAtom(
            sampleAtom,
            com.mnml.launcher.data.prefs.UpdateChannel.BETA
        )
        val stable = GitHubUpdateRepository.parseReleasesAtom(
            sampleAtom,
            com.mnml.launcher.data.prefs.UpdateChannel.STABLE
        )

        assertEquals(2, beta.size)
        assertEquals("v1.3.0-beta.2", beta.first().tagName)
        assertEquals(
            "https://github.com/BoBoTM-ArchBTW/MNML-Launcher/releases/download/v1.3.0-beta.2/MNML-v1.3.0-beta.2.apk",
            beta.first().apkDownloadUrl
        )
        assertTrue(beta.first().isPrerelease)

        assertEquals(1, stable.size)
        assertEquals("v1.2.0", stable.first().tagName)
        assertFalse(stable.first().isPrerelease)
    }
}
