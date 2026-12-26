package app.synckai.android.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.io.OutputStream

private val json = Json { ignoreUnknownKeys = true }

/** Valeur gardée dans un fichier JSON privé. Un fichier illisible est remplacé par la valeur par défaut. */
fun <T> jsonStore(context: Context, name: String, serializer: KSerializer<T>, default: T): DataStore<T> = DataStoreFactory.create(
    serializer = JsonSerializer(serializer, default),
    corruptionHandler = ReplaceFileCorruptionHandler { default },
    produceFile = { File(context.filesDir, "datastore/$name") },
)

private class JsonSerializer<T>(private val serializer: KSerializer<T>, override val defaultValue: T) : Serializer<T> {
    override suspend fun readFrom(input: InputStream): T = try {
        json.decodeFromString(serializer, input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("JSON illisible", e)
    }

    override suspend fun writeTo(t: T, output: OutputStream) = output.write(json.encodeToString(serializer, t).encodeToByteArray())
}
