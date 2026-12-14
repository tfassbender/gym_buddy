package com.tfassbender.gymbuddy.data.repo

import com.tfassbender.gymbuddy.data.db.PlanDao
import com.tfassbender.gymbuddy.data.db.toDomain
import com.tfassbender.gymbuddy.data.db.toRows
import com.tfassbender.gymbuddy.domain.Plan
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Plans are always loaded and saved as a whole aggregate (plan + items + sets). */
class PlanRepository(private val dao: PlanDao) {

    val activePlans: Flow<List<Plan>> = dao.observeActive().map { list -> list.map { it.toDomain() } }

    suspend fun get(id: String): Plan? = dao.getById(id)?.toDomain()

    suspend fun save(plan: Plan) {
        val rows = plan.toRows()
        dao.replace(rows.plan, rows.items, rows.sets)
    }

    /** Plans are archived instead of deleted, so history keeps its reference. */
    suspend fun archive(id: String) {
        val plan = get(id) ?: return
        save(plan.copy(archived = true))
    }

    /** Stores a new order of the active plans (ids in display order). */
    suspend fun reorder(planIdsInOrder: List<String>) {
        dao.updatePositions(planIdsInOrder.mapIndexed { index, id -> id to index })
    }
}
