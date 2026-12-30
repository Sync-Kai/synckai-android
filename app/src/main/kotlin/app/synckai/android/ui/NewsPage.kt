package app.synckai.android.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.kai.Costume
import java.time.LocalDate

/** Ce qu'une version a apporté. `version` : 63 pour les 0.63.x, `lines` : une nouveauté par ligne. */
class News(val version: Int, val date: LocalDate, @param:StringRes val lines: Int, val kai: Costume)

private fun december(day: Int) = LocalDate.of(2026, 12, day)

/** La plus récente d'abord. Chaque nouvelle version ajoute la sienne ici (`NewsTest`) ; les premières sont regroupées. */
val NEWS = listOf(
    News(89, december(30), R.string.news_89, Costume.MOUNTAINEERING),
    News(88, december(30), R.string.news_88, Costume.SPACE),
    News(87, december(30), R.string.news_87, Costume.VTUBER),
    News(86, december(30), R.string.news_86, Costume.CALLIGRAPHY),
    News(85, december(30), R.string.news_85, Costume.WRITING),
    News(84, december(30), R.string.news_84, Costume.COMEDY),
    News(83, december(30), R.string.news_83, Costume.ROMANCE),
    News(82, december(30), R.string.news_82, Costume.CHEERLEADING),
    News(81, december(30), R.string.news_81, Costume.ENSEMBLE),
    News(80, december(30), R.string.news_80, Costume.HERO),
    News(79, december(30), R.string.news_79, Costume.IYASHIKEI),
    News(78, december(30), R.string.news_78, Costume.MEDICINE),
    News(77, december(30), R.string.news_77, Costume.FAMILY),
    News(76, december(30), R.string.news_76, Costume.WRITING),
    News(75, december(30), R.string.news_75, Costume.COASTAL),
    News(74, december(30), R.string.news_74, Costume.SCHOOL),
    News(73, december(30), R.string.news_73, Costume.BAND),
    News(72, december(30), R.string.news_72, Costume.ASTRONOMY),
    News(71, december(30), R.string.news_71, Costume.BAND),
    News(70, december(30), R.string.news_70, Costume.BUTLER),
    News(69, december(30), R.string.news_69, Costume.NINJA),
    News(68, december(30), R.string.news_68, Costume.TRAINS),
    News(67, december(30), R.string.news_67, Costume.ACROBATICS),
    News(66, december(30), R.string.news_66, Costume.CLASSICLIT),
    News(65, december(30), R.string.news_65, Costume.NINJA),
    News(64, december(30), R.string.news_64, Costume.ATHLETICS),
    News(63, december(30), R.string.news_63, Costume.COSPLAY),
    News(62, december(30), R.string.news_62, Costume.HENSHIN),
    News(61, december(30), R.string.news_61, Costume.BUTLER),
    News(60, december(30), R.string.news_60, Costume.FASHION),
    News(58, december(30), R.string.news_58, Costume.IDOL),
    News(57, december(30), R.string.news_57, Costume.CIRCUS),
    News(56, december(30), R.string.news_56, Costume.DAILY),
    News(54, december(30), R.string.news_54, Costume.CHIBI),
    News(53, december(30), R.string.news_53, Costume.DESERT),
    News(51, december(30), R.string.news_51, Costume.AMNESIA),
    News(50, december(30), R.string.news_50, Costume.DRAWING),
    News(47, december(30), R.string.news_47, Costume.PHOTOGRAPHY),
    News(45, december(28), R.string.news_45, Costume.FILMMAKING),
    News(41, december(27), R.string.news_41, Costume.CRAFTS),
    News(39, december(27), R.string.news_39, Costume.VOLLEYBALL),
    News(34, december(27), R.string.news_34, Costume.MYSTERY),
    News(27, december(27), R.string.news_27, Costume.FOREIGN),
    News(18, december(27), R.string.news_18, Costume.BAND),
    News(12, december(27), R.string.news_12, Costume.ADVENTURE),
    News(6, december(27), R.string.news_6, Costume.COMINGOFAGE),
)

/** « Nouveautés », embarquées dans l'application : lisibles sans réseau. */
@Composable
internal fun NewsPage() = NEWS.forEachIndexed { index, news ->
    Panel {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.news_version, "0.${news.version}"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Text(news.date.format(dateFormatter("dMMMMyyyy")), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (index == 0) Pill(stringResource(R.string.news_installed))
            DressedKai(news.kai, Modifier.size(48.dp))
        }
        stringResource(news.lines).lines().forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("•", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
                Text(line, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
