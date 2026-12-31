package com.innovation313.roshankhata.data

/**
 * Where Hudhud comes by himself, and how often (31 Dec 2026, the owner's plan). Each place has one work: help, news or thanks. He never comes while an
 * entry is written, after every Save, on a bill or a receipt, on a lock, on a delete or an error, and never over a customer's debt. He says
 * nothing aloud by himself, he never holds anything up, and a tap on him or on the screen ends it. One rule for the phone and the computer.
 */
object HudhudMoments {
    enum class Place(
        /** What he does there. */ val act: HudhudActing.Act,
        /** He comes once a day at most. */ val daily: Boolean = false,
        /** He comes though the owner asked for less of him: he is part of the screen there, not a guest. */ val stays: Boolean = false
    ) {
        /** A list with nothing in it yet: he shows the first button, once, and stands by it. */ EMPTY(HudhudActing.Act.SHOW, stays = true),
        /** A customer's balance has just become nought by a payment. */ CLEARED(HudhudActing.Act.JOY),
        /** The first opening of the day on Home: he walks in and greets. */ MORNING(HudhudActing.Act.SALAAM, daily = true),
        /** Asked where somebody is: he flies to the row and shows it. */ GUIDE(HudhudActing.Act.SHOW, stays = true),
        /** Goods about to expire, or a cheque about to fall due. */ DUE(HudhudActing.Act.WARN, daily = true),
        /** A backup or a restore has come to its end. */ BACKUP(HudhudActing.Act.NOD),
        /** The help screen: he sits and waits for a question. */ HELP(HudhudActing.Act.SIT, stays = true)
    }

    /** How long he stays where he is only a guest. */
    const val GUEST_MS = 4_200L

    /**
     * Whether he comes to [place] now. [on]: he is wanted in the app at all; [less]: the owner asked to see less of him; [today] and [last]: the
     * day it is and the day he last came there, as [day] gives them (0: never).
     */
    fun comes(place: Place, on: Boolean, less: Boolean, today: Long, last: Long): Boolean =
        on && (place.stays || !less) && !(place.daily && last == today)

    /** The day [now] falls on by the clock of the shop. */
    fun day(now: Long, zone: java.util.TimeZone): Long = DayMath.dayNumber(now, zone)

    /** Whether a balance became nought by this: it was owed, it is not any more, and nobody took an entry back. Money in whole paisa. */
    fun cleared(before: Long, after: Long, undone: Boolean): Boolean = before != 0L && after == 0L && !undone
}
