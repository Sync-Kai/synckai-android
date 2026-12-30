package app.synckai.android.ui

import java.io.File
import app.synckai.android.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class NewsTest {
    /** Une version sort avec ses nouveautés : « 0.63.2-debug » cherche la 63. */
    @Test fun thisVersionHasItsNews() = assertEquals(BuildConfig.VERSION_NAME.split('.')[1].toInt(), NEWS.first().version)

    /** Un vrai retour à la ligne dans le fichier devient une espace : seul « \n » sépare deux nouveautés. */
    @Test fun eachNewsHasItsLine() = assertEquals(
        emptyList<String>(),
        File("src/main/res").walk().filter { it.name == "strings.xml" }.flatMap { file -> Regex("""name="(news_\d+)">([^<]*)<""").findAll(file.readText()).filter { '\n' in it.groupValues[2] }.map { file.parentFile!!.name + " " + it.groupValues[1] } }.toList(),
    )

    @Test fun mostRecentFirst() = assertEquals(NEWS.map { it.version }.distinct().sortedDescending(), NEWS.map { it.version })
}
