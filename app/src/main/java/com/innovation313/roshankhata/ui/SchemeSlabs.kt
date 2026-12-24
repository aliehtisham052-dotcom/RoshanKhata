package com.innovation313.roshankhata.ui

import com.innovation313.roshankhata.data.Digits
import com.innovation313.roshankhata.data.SchemeMath

/**
 * The scheme form's levels, a target and its reward each (22 Dec 2026, BC-1873). A level with only one of its two boxes
 * filled was dropped in silence: 200,000 with its reward forgotten was simply not saved. Only a level with both empty is
 * no level; one that cannot be read is said on its own box.
 *
 * Plain Kotlin (no Android type), so it is tested on the computer (SchemeHalfSlabTest).
 */
object SchemeSlabs {

    enum class Why { TARGET_MISSING, REWARD_MISSING, PERCENT_OVER_100, SAME_TARGET }

    class Fault(val level: Int, val why: Why)

    /** [slabs] by target, smallest first; [fault] the first level that cannot stand, or null. */
    class Read(val slabs: List<Pair<Double, Double>>, val fault: Fault?)

    fun read(targets: List<String>, rewards: List<String>, percent: Boolean): Read {
        val slabs = ArrayList<Pair<Double, Double>>()
        for (i in targets.indices) {
            if (targets[i].isBlank() && rewards[i].isBlank()) continue
            val t = Digits.parse(targets[i])?.takeIf { it > 0.0 } ?: return Read(slabs, Fault(i, Why.TARGET_MISSING))
            val r = Digits.parse(rewards[i])?.takeIf { it > 0.0 } ?: return Read(slabs, Fault(i, Why.REWARD_MISSING))
            if (percent && r > 100.0) return Read(slabs, Fault(i, Why.PERCENT_OVER_100))
            slabs += t to r
            if (SchemeMath.sameTarget(slabs.map { it.first }) != null) return Read(slabs, Fault(i, Why.SAME_TARGET))
        }
        return Read(slabs.sortedBy { it.first }, null)
    }
}
