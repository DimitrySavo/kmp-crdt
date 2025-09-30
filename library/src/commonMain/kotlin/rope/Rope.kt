package rope

import operations.DeleteOperation
import operations.InsertOperation
import operations.Operation
import operations.OperationId
import rope.RopeNode.Companion.makeNode
import kotlin.math.ln
import kotlin.text.compareTo

/**
 * Класс Rope является центральным во всей CRDT структуре.
 *  Представляет собой дерево, состоящее из RopeNode и RopeLeaf (Обобщенно - RopePiece).
 *  Отвечает за все операции вставки/удаления.
 *  Также является самобалансирующимся деревом - следовательно может перестраивать себя при перекосе.
 *  Это может приводить к просадкам производительности в таких моментах.
 * @param root Представляет собой корневой узел структуры. От него расходятся узлы дальше вниз.
 * @param indexMap Специальный словарь, который хранит пары OperationId - AtomPosition.
 *   Используется для быстрого доступа к символам по их id при вставках от удаленных источников
 * @param parentMap Словарь хранящий связь ChildRopePiece - ParentRopePiece. Используется для подъема вверх по дереву.
 *   Вероятно будет убран в будущих версиях напрямую в RopeNode/RopeLeaf для упрощения структуры.
 * **/
class Rope(
    var root: RopePiece
) {
    companion object {
        const val MAX_LEAF_SIZE = 256

        fun empty(): Rope = Rope(RopeLeaf(arrayListOf()))

        private fun buildBalanced(leaves: List<RopeLeaf>, start: Int, end: Int) : RopePiece {
            require(start < end) { "Empty range in buildBalanced" }
            if(start + 1 == end) return leaves[start]

            val mid = (start + end) / 2
            val left = buildBalanced(leaves, start, mid)
            val right = buildBalanced(leaves, mid, end)
            return makeNode(left, right)
        }
    }

    private val indexMap = mutableMapOf<OperationId, AtomPosition>()
    // Todo rewrite that to juts `parent` field in RopePiece that contains RopePiece?
    private val parentMap = mutableMapOf<RopePiece, RopePiece>()

    val length : Int
        get() = root.length

    val depth : Int
        get() = root.depth

    private fun rebuildMaps(root: RopePiece) {
        indexMap.clear()
        parentMap.clear()
        indexAndLink(root, null)
    }

    private fun indexAndLink(node: RopePiece, parent: RopePiece?) {
        if(parent != null) parentMap[node] = parent
        when(node) {
            is RopeLeaf -> {
                node.content.forEachIndexed { index, atom ->
                    indexMap[atom.id] = AtomPosition(leaf = node, indexInLeaf = index)
                }
            }
            is RopeNode -> {
                indexAndLink(node.left, node)
                indexAndLink(node.right, node)
            }
        }
    }

    private fun updateIndexAfterInsert(leaf: RopeLeaf, indexAt: Int, atom: RopeAtom) {
        for (i in indexAt until leaf.content.size) {
            val shifted = leaf.content[i]
            indexMap[shifted.id]?.indexInLeaf = i
        }

        indexMap[atom.id] = AtomPosition(leaf, indexAt)
    }

    private fun updateIndexAfterInsert(leaf: RopeLeaf) {
        leaf.content.forEachIndexed { index, atom ->
            indexMap[atom.id] = AtomPosition(leaf = leaf, indexInLeaf = index)
        }
    }

    fun getText() : String = buildString { appendNode(root) }

    private fun StringBuilder.appendNode(node : RopePiece) {
        when(node) {
            is RopeLeaf -> append(node.content.filter { !it.isDeleted }.joinToString("") { it.value.toString() })
            is RopeNode -> {
                appendNode(node.left)
                appendNode(node.right)
            }
        }
    }

    fun isUnbalanced() : Boolean {
        val ideal = (ln(root.length.toDouble()) / ln(2.0)).toInt() + 1
        return root.depth > ideal * 2
    }

    fun rebalance() {
        val leaves = mutableListOf<RopeLeaf>()
        collectLeaves(root, leaves)
        root = buildBalanced(leaves, 0, leaves.size)
        this.rebuildMaps(root)
    }

    //Collecting leaves into leaves mutable list. List in arguments mutable to make function easier to user in recursion
    private fun collectLeaves(node: RopePiece, leaves: MutableList<RopeLeaf>) {
        when(node) {
            is RopeLeaf -> leaves.add(node)
            is RopeNode -> {
                collectLeaves(node.left, leaves)
                collectLeaves(node.right, leaves)
            }
        }
    }

    private fun updateWeightsUpwards(start: RopePiece) {
        var current : RopePiece? = start
        while (current != null) {
            if (current is RopeNode) {
                current.liveWeight = current.left.liveLength
                current.weight = current.left.length
            }
            current = parentMap[current]
        }
    }

    fun insert(insertAt : Int, opId: OperationId, value: Char) : InsertOperation {
        val result = insertIntoPiece(root, insertAt, opId, value)
        if(result.second == null)
            throw IllegalStateException("Returned null as insert operation at: $insertAt opId: $opId value: $value")
        root = result.first
        if (isUnbalanced()) {
            rebalance()
        }

        return result.second as InsertOperation
    }

    fun delete(deleteAt : Int, operationId: OperationId) : DeleteOperation {
        val result = deleteAtGivenPosition(root, deleteAt, operationId)
        if(result.second == null)
            throw IllegalStateException("Returned null as delete operation at: $deleteAt id: $operationId")
        root = result.first
        if (isUnbalanced()) {
            rebalance()
        }

        return result.second as DeleteOperation
    }

    fun applyOperation(op : Operation) {
        root = when(op) {
            is InsertOperation -> insertAfterOpId(op)
            is DeleteOperation -> applyDeletionOperation(op)
        }
        if (isUnbalanced()) rebalance()
    }

    private fun RopeLeaf.convertLiveToPhysIndex(index: Int) : Int {
        var seenLiveChars = 0
        for(i in content.indices) {
            if(!content[i].isDeleted) {
                if(seenLiveChars == index) {
                    return i
                }
                seenLiveChars++
            }
        }
        return content.size
    }

    private fun RopeLeaf.split() : RopeNode {
        val oldParent = parentMap[this]
        val size = this.content.size
        val mid = size / 2
        val left = RopeLeaf(ArrayList(this.content.subList(0, mid)))
        val right = RopeLeaf(ArrayList(this.content.subList(mid, size)))

        updateIndexAfterInsert(left)
        updateIndexAfterInsert(right)

        val newNode = makeNode(left, right)

        parentMap.remove(this)
        parentMap[left] = newNode
        parentMap[right] = newNode
        if (oldParent != null) parentMap[newNode] = oldParent

        updateWeightsUpwards(newNode)

        return newNode
    }

    private fun rebuildPathUpwards(leaf : RopePiece) : RopePiece {
        var current : RopePiece = leaf
        var parent = parentMap[current]
        while (parent != null) {
            val parentNode = parent as? RopeNode
                ?: throw IllegalStateException("Parent expected to be RopeNode")

            val grandParent = parentMap[parent]
            current = if(parentNode.left === current) {
                mergeIfNeeded(current, parent.right)
            } else {
                mergeIfNeeded(parent.left, current)
            }
            parent = grandParent
        }
        return current
    }

    private fun findLeftNeighbor(leaf : RopeLeaf, index: Int) : RopeAtom? {
        if(index > 0) return leaf.content[index - 1]
        var current : RopePiece = leaf
        var parent = parentMap[current] as? RopeNode

        while (parent != null && parent.left === current) {
            current = parent
            parent = parentMap[current] as? RopeNode
        }

        if (parent == null) return null

        var candidate : RopePiece = parent.left
        while (candidate is RopeNode) {
            candidate = candidate.right
        }

        return (candidate as RopeLeaf).content.lastOrNull()
    }

    private fun insertIntoPiece(piece: RopePiece, index: Int, opId: OperationId, value: Char) : Pair<RopePiece, InsertOperation?> {
        return when(piece) {
            is RopeLeaf -> {
                val leftAtom = findLeftNeighbor(piece, index)
                val physIndex = piece.convertLiveToPhysIndex(index)
                val atom = RopeAtom(opId, value, leftAtom?.id)
                piece.content.add(physIndex, atom)
                val size = piece.content.size
                val op = InsertOperation(
                    atom.id,
                    leftAtom?.id,
                    atom.value
                )

                if (size <= MAX_LEAF_SIZE) {
                    updateIndexAfterInsert(piece, physIndex, atom)
                    updateWeightsUpwards(piece)
                    Pair( piece, op)
                } else {
                    Pair( piece.split() as RopePiece, op)
                }
            }
            is RopeNode -> {
                if (index < piece.liveWeight) {
                    val newLeft = insertIntoPiece(piece.left, index, opId, value)
                    Pair(mergeIfNeeded(newLeft.first, piece.right), newLeft.second)
                } else {
                    val newRight = insertIntoPiece(piece.right, index - piece.liveWeight, opId, value)
                    Pair(mergeIfNeeded(piece.left, newRight.first), newRight.second)
                }
            }

            else -> Pair(piece, null)
        }
    }

    private fun findMostLeftLeaf(node: RopePiece) : RopeLeaf {
        var current = node
        while (current is RopeNode) {
            current = current.left
        }
        return current as RopeLeaf
    }


    private fun insertAfterOpId(op: InsertOperation): RopePiece {
        val atomToInsert = RopeAtom(id = op.opId, value = op.insertedValue, leftId = op.leftId)

        val (leaf, baseIndex) = if(op.leftId == null) {
            val firstLeaf = findMostLeftLeaf(root)
            Pair(firstLeaf, 0)
        } else {
            val atomPosition = indexMap[op.leftId]
                ?: throw IllegalArgumentException("Can't find such Id")
            Pair(atomPosition.leaf, atomPosition.indexInLeaf + 1)
        }

        var insertPos = baseIndex

        if(op.leftId == null) {
            while (insertPos < leaf.content.size &&
                leaf.content[insertPos].leftId == null &&
                leaf.content[insertPos].id > op.opId) {
                insertPos++
            }
        } else {
            while(insertPos < leaf.content.size &&
                leaf.content[insertPos].id < op.opId) {
                insertPos++
            }
        }

        leaf.content.add(insertPos, atomToInsert)

        val size = leaf.content.size
        return if (size <= MAX_LEAF_SIZE) {
            updateIndexAfterInsert(leaf, insertPos, atomToInsert)
            updateWeightsUpwards(leaf)
            rebuildPathUpwards(leaf)
        } else {
            rebuildPathUpwards(leaf.split())
        }
    }


    private fun deleteAtGivenPosition(piece: RopePiece, index: Int, operationId : OperationId) : Pair<RopePiece, DeleteOperation?> {
        return when(piece) {
            is RopeLeaf -> {
                val physIndex = piece.convertLiveToPhysIndex(index)
                check(physIndex < piece.content.size) { "Physical index is out of bounds" }

                piece.apply {
                    content[physIndex].isDeleted = true
                    updateWeightsUpwards(this)
                }

                val op = DeleteOperation(
                    opId = operationId,
                    targetId = piece.content[physIndex].id
                )

                Pair(piece, op)
            }

            is RopeNode -> {
                if (index < piece.liveWeight) {
                    val newLeft = deleteAtGivenPosition(piece.left, index, operationId)
                    Pair(mergeIfNeeded(newLeft.first, piece.right), newLeft.second)
                } else {
                    val newRight = deleteAtGivenPosition(piece.right, index - piece.liveWeight, operationId)
                    Pair(mergeIfNeeded(piece.left, newRight.first), newRight.second)
                }
            }

            else -> Pair(piece, null)
        }
    }

    private fun applyDeletionOperation(op: DeleteOperation) : RopePiece {
        val atomPosition = indexMap[op.targetId]

        //Todo add isDeleted check for skipping rebuilding for already deleted characters
        atomPosition?.leaf?.apply {
            content[atomPosition.indexInLeaf].isDeleted = true
            updateWeightsUpwards(this)
        } ?: throw IllegalArgumentException("Can't find such id")

        return rebuildPathUpwards(atomPosition.leaf)
    }


    private fun mergeIfNeeded(left: RopePiece, right: RopePiece) : RopePiece {
        if (left is RopeLeaf && right is RopeLeaf &&
            left.length + right.length <= MAX_LEAF_SIZE) {
            val newContent = arrayListOf<RopeAtom>().apply {
                addAll(left.content)
                addAll(right.content)
            }

            val mergedLeaf = RopeLeaf(newContent)
            updateIndexAfterInsert(mergedLeaf)

            val parent = parentMap[left] ?: parentMap[right]
            parentMap.remove(left)
            parentMap.remove(right)

            if (parent != null) {
                parentMap[mergedLeaf] = parent
            }

            updateWeightsUpwards(mergedLeaf)
            return mergedLeaf
        } else {
            val node = makeNode(left, right)
            val parent = parentMap[left] ?: parentMap[right]
            parentMap[left] = node
            parentMap[right] = node

            parentMap.remove(left)
            parentMap.remove(right)

            if (parent != null) {
                parentMap[node] = parent
            }
            return node
        }
    }
}
