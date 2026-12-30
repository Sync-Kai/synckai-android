package app.synckai.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GitHubReleasesTest {
    private val page = "https://github.com/Sync-Kai/synckai-android/releases/download/v0.90.0/"
    private fun reply(tag: String, vararg files: Pair<String, String>) =
        """{"tag_name":"$tag","draft":false,"assets":[${files.joinToString { (name, url) -> """{"name":"$name","size":42,"browser_download_url":"$url"}""" }}]}"""

    @Test fun readsTheApkOfTheLatestVersion() {
        assertEquals(Release(90_000, "${page}SyncKai-0.90.0.apk", 42), parseRelease(reply("v0.90.0", "notes.txt" to "${page}notes.txt", "SyncKai-0.90.0.apk" to "${page}SyncKai-0.90.0.apk")))
    }

    @Test fun nothingWithoutAnApkOfThisRepository() {
        assertNull(parseRelease(reply("v0.90.0")))
        assertNull(parseRelease(reply("v0.90.0", "SyncKai.apk" to "https://example.org/SyncKai.apk")))
        assertNull(parseRelease(reply("nightly", "SyncKai.apk" to "${page}SyncKai.apk")))
        assertNull(parseRelease("""{"message":"Not Found"}"""))
        assertNull(parseRelease("<html>"))
    }
}
