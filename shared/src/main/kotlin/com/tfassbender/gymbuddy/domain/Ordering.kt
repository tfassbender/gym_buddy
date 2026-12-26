package com.tfassbender.gymbuddy.domain

/**
 * The elements in the order of [ids], e.g. after drag and drop. Ids without an element are ignored; elements
 * that are not in [ids] (added in the meantime) come last, in their old order.
 */
fun <T> List<T>.inOrderOf(ids: List<String>, id: (T) -> String): List<T> {
    val places = ids.withIndex().associate { (index, value) -> value to index }
    return sortedBy { places[id(it)] ?: Int.MAX_VALUE }
}
