package `in`.imutechz.sam.learn

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import `in`.imutechz.sam.core.Entries
import `in`.imutechz.sam.core.Entry
import `in`.imutechz.sam.core.Store
import `in`.imutechz.sam.ui.tap
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import `in`.imutechz.sam.core.Me

/**
 * A value made from the saved texts [keys], and from nothing else that can change: it is made again only when one of these is another one.
 * The policy counts: without it a derived value inside another one is always taken for changed.
 */
internal fun <T> saved(vararg keys: String, read: () -> T): State<T> {
    val from = derivedStateOf(structuralEqualityPolicy()) { keys.map { Store[it] } }
    return derivedStateOf(structuralEqualityPolicy()) { from.value; Snapshot.withoutReadObservation(read) }
}
/** The same for a page, which redraws only when the value changed. */
@Composable internal fun <T> fromStore(vararg keys: String, read: () -> T): State<T> = remember { saved(*keys, read = read) }
/** The person's own entries, read once for all pages. */
internal val myEntries: List<Entry> by saved("entries") { Entries.all }

private var warm = false
/** Reads what Study needs from the app's files while nobody waits for it, so the first tap on Study doesn't stand still. */
internal suspend fun warmUp() { if (warm) return; warm = true; withContext(Dispatchers.Default) { runCatching { Jobs.all.size + bank.size + Curriculum.lessons.count() + Me.allFields.size; dayText("2026-01-01"); clock12.zone } } }
