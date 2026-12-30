package app.synckai.android.ui

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import app.synckai.android.R

/** Appui long sur l'icône de l'application. Les noms sont gardés par Android sur l'écran d'accueil : ils ne changent plus. */
enum class Shortcut(val section: Section, @get:StringRes val label: Int, @get:DrawableRes val icon: Int) {
    SEARCH(Section.SEARCH, R.string.shortcut_search, R.drawable.shortcut_search),
    DICE(Section.WATCHING, R.string.shortcut_dice, R.drawable.shortcut_dice),
    TIME(Section.WATCHING, R.string.evening_open, R.drawable.shortcut_time),
    AGENDA(Section.AGENDA, R.string.nav_schedule, R.drawable.shortcut_agenda),
}

/** Posés par l'application plutôt que par le manifeste : ils suivent la langue choisie. `context` : dans cette langue ; `aniList` : « Pour toi » en vient. */
fun publishShortcuts(context: Context, aniList: Boolean) {
    context.getSystemService(ShortcutManager::class.java).dynamicShortcuts = (Shortcut.entries - listOfNotNull(Shortcut.DICE.takeUnless { aniList })).mapIndexed { rank, shortcut ->
        ShortcutInfo.Builder(context, shortcut.name)
            .setShortLabel(context.getString(shortcut.label))
            .setIcon(Icon.createWithResource(context, shortcut.icon))
            .setIntent(Intent(context, MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra(MainActivity.SHORTCUT, shortcut.name))
            .setRank(rank)
            .build()
    }
}
