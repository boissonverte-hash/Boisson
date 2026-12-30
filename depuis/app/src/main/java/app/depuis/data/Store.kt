package app.depuis.data

import app.depuis.model.AppData
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

internal val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

/**
 * Un seul fichier JSON dans l'espace privé de l'app. Chaque écriture passe par un fichier
 * temporaire puis un remplacement atomique : une coupure en plein enregistrement laisse
 * l'ancienne version intacte.
 */
class Store(
    private val file: File,
    writer: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1),
) {
    enum class Problem { UNREADABLE, NOT_SAVED }

    // Portée propre au Store : fermer l'écran n'annule pas un enregistrement en cours.
    private val scope = CoroutineScope(SupervisorJob() + writer)

    private val _problem = MutableStateFlow<Problem?>(null)
    val problem: StateFlow<Problem?> = _problem.asStateFlow()

    private val _data = MutableStateFlow(load())
    val data: StateFlow<AppData> = _data.asStateFlow()

    fun update(change: (AppData) -> AppData) {
        _data.update(change)
        // Écritures en file, chacune avec l'état le plus récent : la dernière gagne toujours.
        scope.launch { save(_data.value) }
    }

    fun problemSeen() {
        _problem.value = null
    }

    private fun load(): AppData {
        if (!file.exists()) return AppData()
        return try {
            json.decodeFromString<AppData>(file.readText())
        } catch (e: SerializationException) {
            setAside()
        } catch (e: IllegalArgumentException) {
            setAside()
        }
    }

    /** Un fichier illisible est mis de côté, jamais écrasé. */
    private fun setAside(): AppData {
        val copy = File(file.parentFile, "${file.nameWithoutExtension}-illisible-${System.currentTimeMillis()}.json")
        Files.move(file.toPath(), copy.toPath())
        _problem.value = Problem.UNREADABLE
        return AppData()
    }

    private fun save(data: AppData) {
        val temp = File(file.parentFile, "${file.name}.tmp")
        try {
            FileOutputStream(temp).use {
                it.write(json.encodeToString(data).toByteArray())
                it.fd.sync()
            }
            Files.move(temp.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
        } catch (e: IOException) {
            _problem.value = Problem.NOT_SAVED
        }
    }
}
