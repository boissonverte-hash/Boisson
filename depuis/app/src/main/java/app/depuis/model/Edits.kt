package app.depuis.model

/** Modifications des données, sans effet de bord. */

fun AppData.putHabit(habit: Habit): AppData = copy(habits = habits.put(habit) { it.id })

fun AppData.insertHabit(position: Int, habit: Habit): AppData =
    copy(habits = habits.toMutableList().apply { add(position.coerceIn(0, size), habit) })

fun AppData.removeHabit(id: String): AppData = copy(habits = habits.filterNot { it.id == id })

fun AppData.editHabit(id: String, change: (Habit) -> Habit): AppData =
    copy(habits = habits.map { if (it.id == id) change(it) else it })

fun AppData.putTask(task: Task): AppData = copy(tasks = tasks.put(task) { it.id })

fun AppData.removeTasks(ids: Set<String>): AppData {
    val (gone, kept) = tasks.partition { it.id in ids }
    return copy(tasks = kept, doneLog = doneLog + gone.mapNotNull { it.doneAt })
}

/** Annule [removeTasks]. */
fun AppData.restoreTasks(removed: List<Task>): AppData =
    copy(tasks = tasks + removed, doneLog = removed.mapNotNull { it.doneAt }.fold(doneLog) { log, at -> log - at })

fun AppData.addUrge(id: String, at: Long): AppData =
    editHabit(id) { it.copy(urgesPassed = it.urgesPassed + 1, urgeLog = it.urgeLog + at) }

fun AppData.editTask(id: String, change: (Task) -> Task): AppData =
    copy(tasks = tasks.map { if (it.id == id) change(it) else it })

private fun <T> List<T>.put(item: T, key: (T) -> String): List<T> =
    if (any { key(it) == key(item) }) map { if (key(it) == key(item)) item else it } else this + item
