package operations

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("delete")
data class DeleteOperation(
    override val opId: OperationId,
    val targetId: OperationId
) : Operation