package com.titan.core.domain.stats

/** This plus [other], held at `Long.MAX_VALUE` or `Long.MIN_VALUE` where the sum would leave a `Long`. */
fun Long.saturatingPlus(other: Long): Long =
    try {
        Math.addExact(this, other)
    } catch (_: ArithmeticException) {
        if (this < 0) Long.MIN_VALUE else Long.MAX_VALUE
    }

/** This times [other], held at the `Long` bound of the product's sign where it would leave a `Long`. */
fun Long.saturatingTimes(other: Long): Long =
    try {
        Math.multiplyExact(this, other)
    } catch (_: ArithmeticException) {
        if ((this < 0) == (other < 0)) Long.MAX_VALUE else Long.MIN_VALUE
    }

/**
 * The sum of [selector] over these elements, each addition by [saturatingPlus]; 0 when empty.
 *
 * Proof: `stats/saturating-sum-is-clamped`.
 */
inline fun <T> Iterable<T>.sumOfSaturating(selector: (T) -> Long): Long =
    fold(0L) { total, element -> total.saturatingPlus(selector(element)) }
