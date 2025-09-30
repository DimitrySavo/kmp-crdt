package operations

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("insert")
data class InsertOperation(
    override val opId: OperationId,
    val leftId: OperationId?,
    val insertedValue: Char
) : Operation