package com.eplico.openfit.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** Reading GitHub's "latest release" answer (org.json comes from the Android framework, hence Robolectric). */
@RunWith(AndroidJUnit4::class)
class AppUpdaterTest {
    private fun release(vararg assets: String) = """
        {
          "tag_name": "v0.7.0",
          "name": "OpenFit 0.7.0",
          "body": "Easy installs\n\nUpdates from Settings.",
          "assets": [${assets.joinToString(",")}]
        }
    """.trimIndent()

    private fun asset(name: String, size: Long) =
        """{"name": "$name", "size": $size, "browser_download_url": "https://github.com/Eplico/OpenFit/releases/download/v0.7.0/$name"}"""

    @Test
    fun findsTheApkInTheLatestRelease() {
        val info = AppUpdater.parseRelease(release(asset("notes.txt", 10), asset("OpenFit.apk", 12_345_678)))
        assertEquals(
            ReleaseInfo(
                version = "0.7.0",
                notes = "Easy installs\n\nUpdates from Settings.",
                apkUrl = "https://github.com/Eplico/OpenFit/releases/download/v0.7.0/OpenFit.apk",
                apkBytes = 12_345_678,
            ),
            info,
        )
    }

    @Test
    fun aReleaseWithoutTheApkIsNoUpdate() {
        assertNull(AppUpdater.parseRelease(release(asset("app-debug.apk", 10))))
        assertNull(AppUpdater.parseRelease("""{"tag_name": "v0.7.0"}"""))
    }
}
