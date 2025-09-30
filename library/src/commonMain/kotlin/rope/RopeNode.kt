package rope

/**
 * Более высокий уровень составляющий дерева чем leaf. Используется для связи leaf между собой.
 * @param left Представляет собой ссылку на левый нижний узел относительно текущего узла.
 *  Может быть как leaf, так и node.
 * @param right Представляет собой ссылку на правый нижний узел относительно текущего узла.
 *  Может быть как leaf, так и node.
 * **/
class RopeNode private constructor(
    var left: RopePiece,
    var right: RopePiece,
    var weight: Int,
    var liveWeight: Int,
    override val depth: Int
) : RopePiece {
    override val length : Int
        get() = weight + right.length

    override val liveLength : Int
        get() = liveWeight + right.liveLength

    companion object{
        fun makeNode(left: RopePiece, right: RopePiece): RopeNode {
            val newDepth = maxOf(left.depth, right.depth) + 1
            return RopeNode(left, right, left.length, left.liveLength, newDepth)
        }
    }
}