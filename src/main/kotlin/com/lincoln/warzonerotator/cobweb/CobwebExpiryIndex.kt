package com.lincoln.warzonerotator.cobweb

import com.lincoln.warzonerotator.rotation.BlockPosition
import com.lincoln.warzonerotator.rotation.TemporaryCobweb
import java.util.PriorityQueue

class CobwebExpiryIndex(initial: Collection<TemporaryCobweb> = emptyList()) {
    private val tracked = linkedMapOf<BlockPosition, TemporaryCobweb>()
    private val queue = PriorityQueue(compareBy(TemporaryCobweb::expiresAtMillis))

    init {
        initial.forEach(::track)
    }

    fun track(web: TemporaryCobweb) {
        tracked[web.position] = web
        queue += web
    }

    fun forget(position: BlockPosition): Boolean = tracked.remove(position) != null

    fun expired(nowMillis: Long): List<TemporaryCobweb> =
        buildList {
            while (queue.peek()?.expiresAtMillis?.let { it <= nowMillis } == true) {
                val candidate = queue.remove()
                if (tracked[candidate.position] == candidate) {
                    tracked.remove(candidate.position)
                    add(candidate)
                }
            }
        }

    fun clear() {
        tracked.clear()
        queue.clear()
    }

    fun values(): List<TemporaryCobweb> = tracked.values.toList()

    val size: Int get() = tracked.size
}
