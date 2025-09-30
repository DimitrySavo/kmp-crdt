import operations.InsertOperation
import operations.Operation
import operations.OperationId
import rope.Rope
import kotlin.test.Test
import kotlin.test.assertEquals

class RopeTest {
    @Test
    fun insertLocalHelloWorld() {
        val rope = Rope.empty()
        val remoteRope = Rope.empty()
        val text = "Hello world!"
        val operationsLog = mutableListOf<Operation>()

        for (i in text.indices) {
            val op = rope.insert(i, opId = OperationId(timestamp = i.toLong(), userId = "A"), value = text[i])
            operationsLog.add(op)
        }

        println("Text in local rope: ${rope.getText()}")
        println("Operations Log: $operationsLog")

        for (operation in operationsLog) {
            remoteRope.applyOperation(operation)
        }

        println("Text in remote rope: ${remoteRope.getText()}")

        assertEquals(remoteRope.getText(), rope.getText())
        assertEquals(text, remoteRope.getText())
        assertEquals(text, rope.getText())
    }

    @Test
    fun insertLocalHelloWorldInverted() {
        val rope = Rope.empty()
        val remoteRope = Rope.empty()
        val text = "Hello world!"
        val operationsLog = mutableListOf<Operation>()

        for (i in text.indices) {
            val op = rope.insert(0, opId = OperationId(timestamp = i.toLong(), userId = "A"), value = text[i])
            operationsLog.add(op)
        }
        println("Text in local rope: ${rope.getText()}")
        println("Operations Log: $operationsLog")

        for (operation in operationsLog) {
            remoteRope.applyOperation(operation)
        }
        println("Text in remote rope: ${remoteRope.getText()}")

        assertEquals(remoteRope.getText(), rope.getText())
        assertEquals(text.reversed(), remoteRope.getText())
        assertEquals(text.reversed(), rope.getText())
    }

    @Test
    fun insetThousandChars() {
        val rope = Rope.empty()

        for(i in 0 until 1000) {
            rope.insert(i, opId = OperationId(timestamp = i.toLong(), userId = "A"), value = 'A')
        }

        println("Text in rope: ${rope.getText()}")
        assertEquals(1000, rope.length)
    }

    @Test
    fun combineInsertionHelloWorld() {
        val rope = Rope.empty()
        val remoteRope = Rope.empty()
        val firstString = "Hello"
        val secondString = "World"
        val firstOpLog = mutableListOf<Operation>()
        val secondOpLog = mutableListOf<Operation>()

        for (i in firstString.indices) {
            val op = rope.insert(i, OperationId(timestamp = i.toLong(), userId = "A"), value = firstString[i])
            firstOpLog.add(op)
        }

        for (i in secondString.indices) {
            val op = remoteRope.insert(i, OperationId(timestamp = i.toLong(), userId = "B"), value = secondString[i])
            secondOpLog.add(op)
        }

        println("Text in rope: ${rope.getText()}")
        println("Operations Log: $firstOpLog")
        println("Text in second rope: ${remoteRope.getText()}")
        println("Operations Log: $secondOpLog")

        for (operation in firstOpLog) {
            remoteRope.applyOperation(operation)
        }

        for (operation in secondOpLog) {
            rope.applyOperation(operation)
        }

        println("Text in rope: ${rope.getText()}")
        println("Text in second rope: ${remoteRope.getText()}")

        assertEquals(rope.getText(), remoteRope.getText())
    }

    @Test
    fun deleteCharsAndCheckText() {
        val rope = Rope.empty()
        val text = "Hello World!"

        for(i in text.indices) {
            rope.insert(i, OperationId(timestamp = i.toLong(), userId = "A"), value = text[i])
        }

        for(i in 0..4) {
            println("Index to delete: $i")
            rope.delete(0, OperationId(timestamp = (text.lastIndex + 1 + i).toLong(), userId = "A"))
        }

        println("Text in rope: ${rope.getText()}")

        assertEquals(text.slice(5..text.lastIndex), rope.getText())
    }

    @Test
    fun applyDeletionOperations() {
        val rope = Rope.empty()
        val remoteRope = Rope.empty()
        val text = "Hello World!"
        val operationsLog = mutableListOf<Operation>()

        for (i in text.indices) {
            val op = rope.insert(i, OperationId(timestamp = i.toLong(), userId = "A"), value = text[i])
            operationsLog.add(op)
        }

        for (operation in operationsLog) {
            remoteRope.applyOperation(operation)
        }
        operationsLog.clear()

        println("Text in rope: ${rope.getText()}")
        println("Text in remote rope: ${remoteRope.getText()}")

        for (i in 0..4) {
            val op = rope.delete(0, OperationId(timestamp = (text.lastIndex + 1 + i).toLong(), userId = "A"))
            operationsLog.add(op)
        }

        for (operation in operationsLog) {
            remoteRope.applyOperation(operation)
        }

        println("Text in rope: ${remoteRope.getText()}")
        println("Text in remote rope: ${remoteRope.getText()}")

        assertEquals(rope.getText(), remoteRope.getText())
        assertEquals(text.slice(5..text.lastIndex), remoteRope.getText())
        assertEquals(text.slice(5..text.lastIndex), rope.getText())
    }

    @Test
    fun insertAfterDeletedChar() {
        val rope = Rope.empty()
        val remoteRope = Rope.empty()
        val text = "HelloA"
        val operationsLog = mutableListOf<Operation>()

        for (i in text.indices) {
            val op = rope.insert(i, OperationId(timestamp = i.toLong(), userId = "A"), value = text[i])
            operationsLog.add(op)
        }

        for (operation in operationsLog) {
            remoteRope.applyOperation(operation)
        }

        val insertOperation = InsertOperation(
            opId = OperationId((text.lastIndex + 2).toLong(), userId = "A"),
            leftId = operationsLog.last().opId,
            insertedValue = 'B'
        )

        val deleteOperation = rope.delete(text.lastIndex, OperationId((text.lastIndex + 1).toLong(), userId = "A"))
        remoteRope.applyOperation(deleteOperation)
        remoteRope.applyOperation(insertOperation)

        println("Text in rope: ${rope.getText()}")
        println("Text in remote rope : ${remoteRope.getText()}")

        assertEquals("HelloB", remoteRope.getText())
    }
}