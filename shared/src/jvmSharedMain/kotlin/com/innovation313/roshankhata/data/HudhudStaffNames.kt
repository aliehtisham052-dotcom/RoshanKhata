package com.innovation313.roshankhata.data

/**
 * The workers the reader knows by name (R8c-13): those at work, and one who left unless a word of his name is also a word of a
 * worker's at work (the name then means the one who is here). Left out, his name was not known at all and his page answered nothing.
 */
fun Hudhud.staffNames(cards: List<KhataDao.StaffCard>): List<Hudhud.Name> {
    fun words(n: String) = n.lowercase().split(' ').filter { it.isNotBlank() }
    val here = cards.filter { it.isActive }.flatMap { words(it.name) }.toSet()
    return cards.filter { c -> c.isActive || words(c.name).none { it in here } }.map { Hudhud.Name(it.id, it.name) }
}
