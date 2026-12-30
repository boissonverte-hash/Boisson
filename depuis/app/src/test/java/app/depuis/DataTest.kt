package app.depuis

import app.depuis.data.Backup
import app.depuis.data.Store
import app.depuis.model.AppData
import app.depuis.model.DATA_VERSION
import app.depuis.model.Habit
import app.depuis.model.Lapse
import app.depuis.model.Task
import app.depuis.model.putTask
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

private val sample = AppData(
    habits = listOf(Habit(name = "Café ☕", startedAt = 1_000, why = "Dormir", lapses = listOf(Lapse(2_000, "réunion")))),
    tasks = listOf(Task(title = "Appeler", whenWhere = "à midi", plannedDay = 20_000)),
)

class StoreTest {
    @get:Rule val folder = TemporaryFolder()
    private val file get() = File(folder.root, "depuis.json")
    private fun store() = Store(file, Dispatchers.Unconfined)

    @Test
    fun `les donnees survivent a un redemarrage`() {
        store().update { sample }
        assertEquals(sample, store().data.value)
    }

    @Test
    fun `un fichier abime est mis de cote, pas ecrase`() {
        file.writeText("{ abîmé")
        val store = store()
        assertEquals(AppData(), store.data.value)
        assertEquals(Store.Problem.UNREADABLE, store.problem.value)

        store.update { it.putTask(Task(title = "Nouvelle")) }
        val aside = folder.root.listFiles()!!.single { "illisible" in it.name }
        assertEquals("{ abîmé", aside.readText())
        assertEquals(1, store().data.value.tasks.size)
    }

    @Test
    fun `les donnees de la version 1_0 se lisent telles quelles`() {
        file.writeText(
            """{"version":1,"habits":[{"id":"a","name":"Tabac","startedAt":1000,"why":"","trigger":"","replacement":"",
            "lapses":[{"at":2000,"note":"soirée"}],"urgesPassed":3}],"tasks":[{"id":"t","title":"Cave","whenWhere":"",
            "plannedDay":null,"doneAt":5}]}""",
        )
        val store = store()
        assertNull(store.problem.value)
        val expected = AppData(
            habits = listOf(Habit("a", "Tabac", 1_000, lapses = listOf(Lapse(2_000, "soirée")), urgesPassed = 3)),
            tasks = listOf(Task("t", "Cave", doneAt = 5)),
        )
        assertEquals(expected, store.data.value)
    }

    @Test
    fun `une ecriture impossible est signalee et garde l'ancien fichier`() {
        val store = store()
        store.update { sample }
        assertNull(store.problem.value)
        File(folder.root, "depuis.json.tmp").mkdir() // bloque le fichier temporaire
        store.update { AppData() }
        assertEquals(Store.Problem.NOT_SAVED, store.problem.value)
        assertEquals(sample, store().data.value)
    }

    @Test
    fun `aucun fichier temporaire ne reste`() {
        store().update { sample }
        assertEquals(listOf("depuis.json"), folder.root.list()!!.toList())
    }
}

class BackupTest {
    private val password = "mot de passe é"

    private fun failure(bytes: ByteArray, password: String) =
        assertThrows(Backup.BackupException::class.java) { Backup.decrypt(bytes, password) }.failure

    @Test
    fun `aller-retour`() = assertEquals(sample, Backup.decrypt(Backup.encrypt(sample, password), password))

    @Test
    fun `rien n'est lisible dans le fichier, et deux exports different`() {
        val first = Backup.encrypt(sample, password)
        assertFalse("Café" in first.decodeToString())
        assertFalse("habits" in first.decodeToString())
        assertFalse(first.contentEquals(Backup.encrypt(sample, password)))
    }

    @Test
    fun `mauvais mot de passe ou fichier modifie`() {
        val bytes = Backup.encrypt(sample, password)
        assertEquals(Backup.Failure.WRONG_PASSWORD, failure(bytes, "autre"))
        bytes[bytes.lastIndex] = (bytes.last() + 1).toByte()
        assertEquals(Backup.Failure.WRONG_PASSWORD, failure(bytes, password))
    }

    @Test
    fun `autre fichier ou version plus recente`() {
        assertEquals(Backup.Failure.NOT_A_BACKUP, failure(ByteArray(0), password))
        assertEquals(Backup.Failure.NOT_A_BACKUP, failure(ByteArray(500) { 7 }, password))
        val newer = Backup.encrypt(sample.copy(version = DATA_VERSION + 1), password)
        assertEquals(Backup.Failure.NEWER_VERSION, failure(newer, password))
    }
}
