package com.tfassbender.gymbuddy.domain

import java.util.UUID

/** Creates ids for new domain objects. A function type so tests can use predictable ids. */
fun interface IdGenerator {
    fun newId(): String

    companion object {
        val Random = IdGenerator { UUID.randomUUID().toString() }
    }
}
