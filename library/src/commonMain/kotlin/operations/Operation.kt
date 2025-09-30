package operations

import kotlinx.serialization.Serializable

@Serializable
data class OperationId(
    val timestamp: Long,
    val userId: String
) : Comparable<OperationId> {
    override fun compareTo(other: OperationId): Int {
        val timeCmp = timestamp.compareTo(other.timestamp)
        if (timeCmp != 0) return timeCmp
        return userId.compareTo(other.userId)
    }
}

@Serializable
sealed interface Operation{
    val opId: OperationId
}