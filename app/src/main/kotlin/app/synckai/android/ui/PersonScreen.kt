package app.synckai.android.ui

import app.synckai.android.ui.theme.Palette
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.toggleable
import app.synckai.android.service.Heart
import app.synckai.android.core.list.Like
import app.synckai.android.service.MemberState
import androidx.compose.ui.res.pluralStringResource
import app.synckai.android.core.sync.ListStatus
import app.synckai.android.core.list.Voice
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.synckai.android.R
import app.synckai.android.core.list.Birthday
import app.synckai.android.core.list.Person
import app.synckai.android.core.list.PersonKind
import app.synckai.android.core.list.PersonLink
import app.synckai.android.core.list.PersonRole
import app.synckai.android.service.PersonState
import app.synckai.android.service.SynopsisTranslation
import coil3.compose.AsyncImage
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private const val FEW_ROLES = 8
private const val FEW_VOICES = 3
private const val LEAP_YEAR = 2024

class PersonActions(
    val onBack: () -> Unit = {},
    val onRetry: () -> Unit = {},
    val onOpen: (String) -> Unit = {},
    val onAnime: (Int) -> Unit = {},
    val onPerson: (PersonKind, Int) -> Unit = { _, _ -> },
    val onTranslate: (String, Boolean) -> Unit = { _, _ -> },
    val onKeepOriginal: () -> Unit = {},
    /** Masquer ou réafficher ce membre, `null` pour la personne elle-même. */
    val onHide: ((Boolean) -> Unit)? = null,
    /** Suivre ce membre et lui écrire ; `null` pour la personne elle-même, ou sans compte. */
    val bond: BondActions? = null,
    /** Favoris ; `null` sans compte AniList. */
    val onLove: ((Like) -> Unit)? = null,
)

/** Fiche d'un personnage, d'un membre d'une équipe, d'un studio ou d'un membre d'AniList. `parent` : comme pour la fiche d'un anime. */
@Composable
fun PersonScreen(state: PersonState, kind: PersonKind, parent: String?, actions: PersonActions, translation: SynopsisTranslation? = null, hidden: Boolean = false, bond: MemberState? = null, heart: Heart? = null) = key(state.page) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = if (kind == PersonKind.MEMBER) profileMargin() else sideMargin(), vertical = 16.dp),
        Arrangement.spacedBy(16.dp),
    ) {
        PageTop(parent, kind.title, actions.onBack)
        val person = state.person
        when {
            person != null -> Content(person, state.voice, actions, translation, hidden, bond, heart)
            state.failed -> StateCard(stringResource(R.string.page_failed), actions.onRetry)
            else -> KaiLoading(stringResource(R.string.page_loading))
        }
    }
}

@Composable
private fun Content(person: Person, voice: Voice?, actions: PersonActions, translation: SynopsisTranslation?, hidden: Boolean, bond: MemberState?, heart: Heart?) {
    if (person.kind == PersonKind.MEMBER) return Member(person, actions, hidden, bond)
    Identity(person, heart, actions.onLove)
    voice?.let { Heard(it, person.kind == PersonKind.CHARACTER, actions) }
    person.about?.let { Synopsis(R.string.person_about, it, translation, actions.onTranslate, actions.onKeepOriginal) }
    if (person.roles.isNotEmpty()) Folded(if (person.kind == PersonKind.STAFF) R.string.person_voices else R.string.person_appears, person.roles, FEW_ROLES) { Roles(it, actions) }
    if (person.works.isNotEmpty()) Folded(person.kind.works, person.works, FEW_ROLES) { Roles(it, actions) }
    val label = stringResource(R.string.series_open_title_on, person.name, Tracker.ANILIST.label)
    SecondaryButton(onClick = { actions.onOpen(person.page) }, Modifier.fillMaxWidth().semantics { contentDescription = label }) {
        TrackerLogo(Tracker.ANILIST, 18.dp)
        Text(Tracker.ANILIST.label, Modifier.weight(1f).padding(start = 12.dp))
        SmallIcon(R.drawable.ic_external, null, 14.dp, MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Le profil d'un membre, avec les mêmes rubriques que le sien. */
@Composable
private fun Member(person: Person, actions: PersonActions, hidden: Boolean, bond: MemberState?) = ProfileLayout(statsParts(person.stats, person, actions.onAnime, actions.onPerson), foot = {
    actions.onHide?.let { Hiding(person, hidden, { actions.onOpen(person.page) }, it) }
}) {
    ProfileHead(person.name, person.picture, person.banner, Tracker.ANILIST, stringResource(R.string.series_open_title_on, person.name, Tracker.ANILIST.label), person.stats, { actions.onOpen(person.page) })
    actions.bond?.let { BondRow(person.name, bond, it) }
}

@Composable
private fun Hiding(person: Person, hidden: Boolean, onOpen: () -> Unit, onHide: (Boolean) -> Unit) {
    var reporting by rememberSaveable { mutableStateOf(false) }
    PlainButton(onClick = { if (hidden) onHide(false) else reporting = true }, Modifier.fillMaxWidth()) { Text(stringResource(if (hidden) R.string.member_show else R.string.report_or_hide)) }
    if (reporting) ReportDialog(person.name, onOpen, { onHide(true) }) { reporting = false }
}

/** « Tu connais cette voix » : les autres rôles du doubleur dans les séries de la personne. */
@Composable
private fun Heard(voice: Voice, named: Boolean, actions: PersonActions) = Panel {
    Text(stringResource(R.string.voice_known), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
    if (named) LinkRow(R.string.voice_actor, voice.actor) { actions.onPerson(voice.actor.kind, voice.actor.id) }
    Hint(if (voice.more) stringResource(R.string.voice_heard_more, numberText(voice.series)) else pluralStringResource(R.plurals.voice_heard, voice.series, voice.series))
    var all by rememberSaveable { mutableStateOf(false) }
    Text(stringResource(if (named) R.string.voice_also else R.string.voice_roles), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    (if (all) voice.roles else voice.roles.take(FEW_VOICES)).forEach { (role, status, progress) ->
        val link = role.link
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(MaterialTheme.shapes.small).clickable(role = Role.Button) { if (link != null) actions.onPerson(link.kind, link.id) else actions.onAnime(role.anime) },
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            // Décoratif : le nom est écrit à côté
            AsyncImage(link?.picture ?: role.cover, null, Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
            Column(Modifier.weight(1f)) {
                Text(link?.name ?: role.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(listOfNotNull(role.title.takeIf { link != null }, stringResource(status.label), stringResource(R.string.episode_short, progress).takeIf { status != ListStatus.COMPLETED }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    if (!all && voice.roles.size > FEW_VOICES) PlainButton(onClick = { all = true }) { Text(stringResource(R.string.page_show_all)) }
}

@Composable
private fun Identity(person: Person, heart: Heart?, onLove: ((Like) -> Unit)?) = Panel {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (person.kind != PersonKind.STUDIO) Enlargeable(person.picture, R.string.image_open, person.name, Modifier.size(100.dp, 142.dp).clip(RoundedCornerShape(6.dp))) {
            Portrait(person.picture, Modifier.fillMaxSize())
        }
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
            Text(person.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            person.native?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (person.otherNames.isNotEmpty()) Text(person.otherNames.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            person.favourites?.takeIf { onLove == null }?.let { Info(R.string.page_favourites, numberText(it)) }
            person.birthday?.let { Info(R.string.person_birthday, birthdayText(it)) }
            person.age?.let { Info(R.string.person_age, it) }
            if (person.jobs.isNotEmpty()) Info(R.string.person_jobs, person.jobs.map { roleText(it) }.joinToString(", "))
            if (onLove != null) HeartPill(heart?.like ?: Like(person.favourites ?: 0, person.loved), heart?.busy == true, onLove)
            if (heart?.failed == true) Text(stringResource(R.string.entry_search_failed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

/** Le nombre de favoris, et l'appui ajoute à ceux de la personne ou en retire. */
@Composable
private fun HeartPill(like: Like, busy: Boolean, onLove: (Like) -> Unit) = Row(
    Modifier.padding(top = 4.dp).heightIn(min = 44.dp).clip(CircleShape).border(1.dp, if (like.mine) Palette.Sakura else MaterialTheme.colorScheme.outline, CircleShape).toggleable(like.mine, enabled = !busy, role = Role.Switch) { onLove(like) }.padding(horizontal = 16.dp),
    Arrangement.spacedBy(8.dp),
    Alignment.CenterVertically,
) {
    HeartIcon(like.mine, 18.dp)
    Text(numberText(like.count), style = MaterialTheme.typography.labelLarge)
    Text(stringResource(R.string.page_favourites).lowercase(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** « 5 mars », ou « 5 mars 1990 ». */
@Composable
private fun birthdayText(birthday: Birthday): String {
    val locale = LocalConfiguration.current.locales[0]
    val pattern = DateFormat.getBestDateTimePattern(locale, if (birthday.year == null) "dMMMM" else "dMMMyyyy")
    // Une date impossible ne ferme pas l'écran ; sans année, le 29 février existe
    return LocalDate.of(birthday.year ?: LEAP_YEAR, birthday.month, 1).plusDays(birthday.day - 1L).format(DateTimeFormatter.ofPattern(pattern, locale))
}

@Composable
private fun Roles(roles: List<PersonRole>, actions: PersonActions) = Column {
    roles.forEachIndexed { index, role ->
        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clip(MaterialTheme.shapes.small).clickable(role = Role.Button) { actions.onAnime(role.anime) }.padding(vertical = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                SmallCover(role.cover)
                Column(Modifier.weight(1f)) {
                    Text(role.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val part = role.main?.let { stringResource(if (it) R.string.page_role_main else R.string.page_role_supporting) } ?: role.job?.let { jobsText(it) }
                    Text(listOfNotNull(role.year?.toString(), part).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            role.link?.let { LinkedPerson(it) { actions.onPerson(it.kind, it.id) } }
        }
    }
}

@Composable
private fun jobsText(jobs: String): String = jobs.split(", ").map { roleText(it) }.joinToString(", ")

/** La voix d'un personnage, ou le personnage doublé. */
@Composable
private fun LinkedPerson(link: PersonLink, onClick: () -> Unit) = Row(
    Modifier.width(112.dp).heightIn(min = 48.dp).clip(MaterialTheme.shapes.small).clickable(role = Role.Button, onClick = onClick).padding(start = 8.dp),
    Arrangement.spacedBy(8.dp, Alignment.End),
    Alignment.CenterVertically,
) {
    Text(link.name, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
    AsyncImage(link.picture, null, Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
}

private val PersonKind.works
    get() = when (this) {
        PersonKind.STUDIO -> R.string.profile_animes
        else -> R.string.person_works
    }

private val PersonKind.title
    get() = when (this) {
        PersonKind.CHARACTER -> R.string.person_character
        PersonKind.STAFF -> R.string.person_staff
        PersonKind.STUDIO -> R.string.person_studio
        PersonKind.MEMBER -> R.string.person_member
    }
