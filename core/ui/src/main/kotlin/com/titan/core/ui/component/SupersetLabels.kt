package com.titan.core.ui.component

import com.titan.core.domain.superset.Supersets

/**
 * The `A1`, `A2`, `B1` marker for each position of [grouping], or null where the exercise stands alone.
 *
 * @param grouping must already be normalised, per [Supersets.normalize]: the letters are read off dense ids numbered
 *   from 0.
 * @return one entry per position of [grouping], in the same order.
 */
fun supersetLabels(grouping: List<Int?>): List<String?> {
    val labels = arrayOfNulls<String>(grouping.size)

    Supersets.groups(grouping).forEach { (group, indices) ->
        val name = groupName(group)
        indices.forEachIndexed { member, index -> labels[index] = "$name${member + 1}" }
    }

    return labels.toList()
}

/**
 * The name of the group at each position of [grouping] — the `A` of `A1` — or null where the exercise stands alone.
 *
 * @param grouping normalised, on the same terms as [supersetLabels].
 * @return one entry per position of [grouping], in the same order.
 */
fun supersetGroupNames(grouping: List<Int?>): List<String?> {
    val names = arrayOfNulls<String>(grouping.size)

    Supersets.groups(grouping).forEach { (group, indices) ->
        val name = groupName(group)
        indices.forEach { index -> names[index] = name }
    }

    return names.toList()
}

/** What one group is called. */
private fun groupName(group: Int): String =
    if (group < ALPHABET_SIZE) ('A' + group).toString() else (group + 1).toString()

private const val ALPHABET_SIZE = 26
