package com.innovation313.roshankhata.data

/**
 * The last answer a screen keeps for "phir se batao" (say it again), with the book and the person it was given to (22 Dec 2026, BC-1612:
 * the owner asked for the profit, a cashier signed in, and "phir se batao" gave him the owner's card). Asked by anyone else, or in
 * another book, there is nothing kept: the question goes to the book, whose gates answer the one asking. In memory only.
 */
class HudhudKept<T : Any> {
    private var answer: T? = null
    private var book: Long? = null
    private var who: String? = null

    /** Keeps [answer], given in [book] to [who] ([HudhudDialogue.who]: the person and what he may see). */
    fun keep(answer: T, book: Long, who: String) {
        this.answer = answer
        this.book = book
        this.who = who
    }

    /** What was kept, for the same person in the same book; else null, and what another person was given is forgotten. */
    fun of(book: Long, who: String): T? {
        if (this.book != book || this.who != who) forget()
        return answer
    }

    fun forget() {
        answer = null
        book = null
        who = null
    }
}
