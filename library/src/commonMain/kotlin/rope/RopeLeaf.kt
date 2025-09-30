package rope

/**
 * Самый нижний уровень дерева состоит из листьев(leaf).
 * Они отвечают за правильный порядок текста и из них составляется итоговая строка
 * @param content ArrayList который хранит в себе RopeAtom. Используется для хранения символов
 *  в правильном порядке. Размер ограничен константой MAX_LEAF_SIZE и по умолчанию равен 256.
 * **/
class RopeLeaf(
    val content: ArrayList<RopeAtom>
) : RopePiece {
    override val length : Int
        get() = content.size

    override val liveLength: Int
        get() = content.count { !it.isDeleted }

    override val depth: Int
        get() = 1
}