package rope

import operations.OperationId

/**
 * Класс хранящий данные о позиции конкретного символа в leaf и ссылку на leaf.
 * Используется для индексации операций вставки
 *
 * @param leaf хранит ссылку на лист, в котором хранится определенный RopeAtom
 * @param indexInLeaf указывает на индекс атома в массиве leaf
 * */
data class AtomPosition(
    val leaf: RopeLeaf,
    var indexInLeaf: Int
)


/**
 * Класс для хранения символов в поле content у leaf
 * @param id отображает OperationId InsertOperation с помощью которой был вставлен этот символ в текст
 * @param value отображает символ, который был вставлен
 * @param leftId отображает id левой операции, относительно которой был вставлен символ.
 *  Используется для упорядочивания символов в тексте. В случае вставки в начало текста поле будет равно null
 * @param isDeleted отображает - был ли удален этот символ с помощью DeleteOperation.
 *  Влияет на отображение текста с помощью метода getText()
 * **/
data class RopeAtom(
    val id: OperationId,
    val value: Char,
    val leftId: OperationId?,
    var isDeleted: Boolean = false
)