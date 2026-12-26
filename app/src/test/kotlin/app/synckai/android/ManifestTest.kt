package app.synckai.android

import app.synckai.android.core.model.Platform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

class ManifestTest {
    /** Le service d'accessibilité ne doit recevoir que les applications suivies : c'est ce qui est promis à la personne. */
    @Test fun onlyTheFollowedAppsAreRead() {
        val config = File("src/main/res/xml/screen_reader_service.xml").readText()
        val packages = Regex("""android:packageNames="([^"]+)"""").find(config)!!.groupValues[1].split(',').toSet()
        assertEquals(Platform.entries.map { it.packageName }.toSet(), packages)
    }

    /** À retirer avec la connexion à AniList, première raison d'aller sur Internet. */
    @Test fun noInternetYet() {
        assertFalse(File("src/main/AndroidManifest.xml").readText().contains("android.permission.INTERNET"))
    }
}
