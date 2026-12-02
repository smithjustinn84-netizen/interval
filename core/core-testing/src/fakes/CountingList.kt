package dev.justinsmith.interval.fakes

/**
 * [items], counting what is read of them: whether work over a list has run yet, where what it makes can't be seen.
 */
class CountingList<T>(private val items: List<T>) : AbstractList<T>() {
    var reads = 0
        private set

    override val size: Int get() = items.size

    override fun get(index: Int): T = items[index].also { reads++ }
}
