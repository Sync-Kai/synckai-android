package app.synckai.android

import app.synckai.android.core.model.Platform
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class ManifestTest {
    /** Le service d'accessibilité ne doit recevoir que les applications suivies : c'est ce qui est promis à la personne. */
    @Test fun onlyTheFollowedAppsAreRead() {
        val config = File("src/main/res/xml/screen_reader_service.xml").readText()
        val packages = Regex("""android:packageNames="([^"]+)"""").find(config)!!.groupValues[1].split(',').toSet()
        assertEquals(Platform.entries.map { it.packageName }.toSet(), packages)
    }

    /** Internet et son état servent aux listes, les deux dernières à installer une nouvelle version de SyncKai, rien d'autre n'est demandé. */
    @Test fun onlyTheNeededPermissions() {
        val asked = Regex("""<uses-permission android:name="android\.permission\.(\w+)"""").findAll(File("src/main/AndroidManifest.xml").readText())
        assertEquals(setOf("INTERNET", "ACCESS_NETWORK_STATE", "POST_NOTIFICATIONS", "REQUEST_INSTALL_PACKAGES", "UPDATE_PACKAGES_WITHOUT_USER_ACTION"), asked.map { it.groupValues[1] }.toSet())
    }
}
