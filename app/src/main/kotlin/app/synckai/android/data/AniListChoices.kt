package app.synckai.android.data

import app.synckai.android.core.profile.AccountChoices
import app.synckai.android.core.sync.ListStatus
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

private const val OPTIONS = "{options{restrictMessagesToFollowing notificationOptions{type enabled}disabledListActivity{type disabled}}}"
internal const val CHOICES = "{Viewer$OPTIONS}"
internal const val CHOOSE = "mutation(\$silent:[ListActivityOptionInput],\$notices:[NotificationOptionInput],\$followed:Boolean){" +
    "UpdateUser(disabledListActivity:\$silent,notificationOptions:\$notices,restrictMessagesToFollowing:\$followed)$OPTIONS}"

/** Seulement ce qui change ; une liste part toujours entière. */
internal fun JsonObjectBuilder.changes(before: AccountChoices, after: AccountChoices) {
    if (after.silent != before.silent) putJsonArray("silent") { after.silent.forEach { (status, disabled) -> addJsonObject { put("type", status.name); put("disabled", disabled) } } }
    if (after.notices != before.notices) putJsonArray("notices") { after.notices.forEach { (type, enabled) -> addJsonObject { put("type", type); put("enabled", enabled) } } }
    if (after.followedOnly != before.followedOnly) put("followed", after.followedOnly)
}

/** `null` si un réglage manque : écrire sans le connaître l'effacerait. */
internal fun parseChoices(data: JsonObject): AccountChoices? =
    ((data.read("Viewer", RawChooser.serializer()) ?: data.read("UpdateUser", RawChooser.serializer()))?.options)?.let { raw ->
        val silent = raw.disabledListActivity ?: return@let null
        val notices = raw.notificationOptions ?: return@let null
        AccountChoices(
            silent.mapNotNull { row -> row.type?.let { it to (row.disabled == true) } }.toMap(),
            notices.mapNotNull { row -> row.type?.let { it to (row.enabled == true) } }.toMap(),
            raw.restrictMessagesToFollowing == true,
        )
    }

@Serializable private data class RawChooser(val options: RawChoices? = null)
@Serializable private data class RawChoices(val restrictMessagesToFollowing: Boolean? = null, val notificationOptions: List<RawNotify>? = null, val disabledListActivity: List<RawSilent>? = null)
@Serializable private data class RawNotify(val type: String? = null, val enabled: Boolean? = null)
@Serializable private data class RawSilent(val type: ListStatus? = null, val disabled: Boolean? = null)

/** Langue des titres d'AniList, choisie dans l'app sans toucher au compte. */
enum class TitleLanguage(internal val field: String) { ROMAJI("romaji"), ENGLISH("english"), JAPANESE("native") }

private const val USUAL = "usual"
private const val SHOWN = "userPreferred"
private val TITLE = Regex("title\\{([^}]*)\\b$SHOWN\\b")

/** Demande le titre dans cette langue, avec le titre habituel pour les animes qui n'en ont pas. */
internal fun String.titledIn(language: TitleLanguage): String = replace(TITLE) { "title{${it.groupValues[1]}$SHOWN:${language.field} $USUAL:$SHOWN" }

/** Remet le titre habituel là où cette langue n'en a pas. */
internal fun JsonObject.withUsualTitles(): JsonObject {
    fun JsonElement.fixed(): JsonElement = when (this) {
        is JsonArray -> JsonArray(map { it.fixed() })
        is JsonObject -> {
            val usual = this[USUAL]
            if (usual != null) JsonObject((this - USUAL).let { if (it[SHOWN] in listOf(null, JsonNull)) it + (SHOWN to usual) else it }) else JsonObject(mapValues { it.value.fixed() })
        }
        else -> this
    }
    return fixed() as JsonObject
}
