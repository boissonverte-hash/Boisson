package app.depuis

import app.depuis.model.Task
import app.depuis.model.taskBoard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TasksTest {
    private val today = LocalDate.of(2026, 5, 2)
    private fun task(title: String, day: LocalDate? = null, doneAt: Long? = null) =
        Task(id = title, title = title, plannedDay = day?.toEpochDay(), doneAt = doneAt)

    private fun List<Task>.titles() = map { it.title }

    @Test
    fun `repartition entre aujourd'hui, plus tard et fait`() {
        val board = taskBoard(
            listOf(
                task("faite ce jour", today, doneAt = 5),
                task("ouverte ce jour", today),
                task("sans date"),
                task("hier non faite", today.minusDays(1)),
                task("hier faite", today.minusDays(1), doneAt = 2),
                task("ancienne faite", doneAt = 1),
            ),
            today,
        )
        assertEquals(listOf("ouverte ce jour", "faite ce jour"), board.today.titles())
        assertEquals(listOf("hier non faite", "sans date"), board.later.titles())
        assertEquals(listOf("hier faite", "ancienne faite"), board.done.titles())
    }

    @Test
    fun `terminer une tache libere une place`() {
        val three = List(3) { task("t$it", today) }
        assertFalse(taskBoard(three, today).hasRoomToday)
        assertTrue(taskBoard(three.drop(1) + task("t0", today, doneAt = 1), today).hasRoomToday)
    }

    @Test
    fun `la liste du jour est vide le lendemain`() {
        val board = taskBoard(List(3) { task("t$it", today) }, today.plusDays(1))
        assertTrue(board.today.isEmpty())
        assertEquals(3, board.later.size)
    }
}
