package com.titan.core.domain.superset

import com.titan.core.domain.validation.ValidationResult

/**
 * The rules for supersets. `null` means the exercise stands alone; a shared non-null id means those exercises are one
 * superset.
 */
object Supersets {

    /** Fewer than two exercises back to back is not a superset, it is an exercise. */
    const val MIN_MEMBERS = 2

    /** The members of each group in [grouping], as indices into it. */
    fun groups(grouping: List<Int?>): Map<Int, List<Int>> {
        val members = LinkedHashMap<Int, MutableList<Int>>()
        grouping.forEachIndexed { index, group ->
            if (group != null) members.getOrPut(group) { mutableListOf() }.add(index)
        }
        return members
    }

    /**
     * Whether [grouping] satisfies both structural rules: every group has at least [MIN_MEMBERS] members, and every
     * group occupies consecutive positions.
     */
    fun validate(grouping: List<Int?>): ValidationResult {
        val violations = groups(grouping).mapNotNull { (group, indices) ->
            when {
                indices.size < MIN_MEMBERS ->
                    "superset $group has ${indices.size} exercise, a superset needs at least $MIN_MEMBERS"

                indices.last() - indices.first() + 1 != indices.size ->
                    "superset $group is split by another exercise; its members must be next to each other"

                else -> null
            }
        }

        return if (violations.isEmpty()) {
            ValidationResult.Valid
        } else {
            ValidationResult.Invalid(violations.joinToString("; "))
        }
    }

    /**
     * [grouping] in its canonical form: groups left with fewer than [MIN_MEMBERS] members dissolved back to standalone,
     * and the survivors renumbered densely from 0 in position order.
     *
     * Proof: `supersets/grouping-stays-valid`.
     */
    fun normalize(grouping: List<Int?>): List<Int?> {
        val surviving = groups(grouping)
            .filterValues { it.size >= MIN_MEMBERS }
            .keys
            .withIndex()
            .associate { (ordinal, group) -> group to ordinal }

        return grouping.map { group -> group?.let(surviving::get) }
    }

    /**
     * [grouping] with every group cut back to the run of consecutive positions it still occupies, then normalised.
     *
     * Proof: `supersets/grouping-stays-valid`.
     */
    fun tear(grouping: List<Int?>): List<Int?> {
        var fresh = (grouping.filterNotNull().maxOrNull() ?: -1) + 1
        val cut = grouping.toMutableList()

        groups(grouping).forEach { (group, indices) ->
            var run = group
            indices.zipWithNext().forEach { (previous, member) ->
                if (member != previous + 1) run = fresh++
                cut[member] = run
            }
        }

        return normalize(cut)
    }

    /**
     * [grouping] with the exercises at [indices] made into one superset, normalised.
     *
     * Proof: `supersets/grouping-stays-valid`.
     */
    fun form(
        grouping: List<Int?>,
        indices: Set<Int>,
    ): Result<List<Int?>> {
        if (indices.size < MIN_MEMBERS) {
            return failure("a superset needs at least $MIN_MEMBERS exercises, ${indices.size} given")
        }
        val outOfRange = indices.filterNot { it in grouping.indices }
        if (outOfRange.isNotEmpty()) {
            return failure("no exercise at position ${outOfRange.sorted().joinToString()}")
        }
        val ordered = indices.sorted()
        if (ordered.last() - ordered.first() + 1 != ordered.size) {
            return failure("a superset's exercises must be next to each other, got ${ordered.joinToString()}")
        }

        val fresh = (grouping.filterNotNull().maxOrNull() ?: -1) + 1
        val formed = normalize(grouping.mapIndexed { index, group -> if (index in indices) fresh else group })

        return when (val result = validate(formed)) {
            is ValidationResult.Valid -> Result.success(formed)
            is ValidationResult.Invalid -> failure(result.reason)
        }
    }

    /**
     * [grouping] with the exercises at [index] and `index + 1` performed back to back.
     *
     * Proof: `supersets/grouping-stays-valid`.
     */
    fun join(
        grouping: List<Int?>,
        index: Int,
    ): Result<List<Int?>> {
        if (index !in grouping.indices || index + 1 !in grouping.indices) {
            return failure("nothing to join at position $index of ${grouping.size} exercises")
        }
        return form(grouping, membersAt(grouping, index) + membersAt(grouping, index + 1))
    }

    /**
     * [grouping] with the exercise at [index] no longer performed back to back with the one after it, normalised.
     *
     * Proof: `supersets/grouping-stays-valid`.
     */
    fun split(
        grouping: List<Int?>,
        index: Int,
    ): List<Int?> {
        val group = grouping.getOrNull(index)
        if (group == null || grouping.getOrNull(index + 1) != group) return normalize(grouping)

        val fresh = (grouping.filterNotNull().maxOrNull() ?: -1) + 1
        return normalize(
            grouping.mapIndexed { at, member -> if (at > index && member == group) fresh else member },
        )
    }

    /** The whole group the exercise at [index] belongs to, or just itself when it stands alone. */
    private fun membersAt(
        grouping: List<Int?>,
        index: Int,
    ): Set<Int> {
        val group = grouping[index] ?: return setOf(index)
        return groups(grouping)[group]?.toSet() ?: setOf(index)
    }

    /** Whether a rest belongs after the exercise at [index] of [grouping]. */
    fun isRestDueAfter(
        grouping: List<Int?>,
        index: Int,
    ): Boolean {
        val group = grouping.getOrNull(index) ?: return true
        return grouping.getOrNull(index + 1) != group
    }

    private fun failure(reason: String): Result<List<Int?>> = Result.failure(IllegalArgumentException(reason))
}
