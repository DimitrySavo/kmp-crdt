package rope

/**
 * Интерфейс представляющей абстракцию над Leaf и Node
 * @param length для leaf отображает размер array с атомами.
 *  Для node отображает суммарную длину левого и правого потомков
 * @param liveLength для leaf отображает длину array включая только атомы с isDeleted = false.
 *  Для node отображает сумму liveLength левого и правого потомков
 * @param depth указывает на глубину вложенности после этого узла. Для leaf всегда 1.
 * **/
interface RopePiece {
    val length: Int
    val liveLength: Int
    val depth: Int
}