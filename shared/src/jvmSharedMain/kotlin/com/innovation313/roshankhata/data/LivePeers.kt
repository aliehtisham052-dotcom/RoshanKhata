package com.innovation313.roshankhata.data

/** How a joined device stands, by when it was last heard. */
enum class PeerState { LIVE, QUIET, STALE, NEVER }

/**
 * What may be said of the other devices. A relay that answers is not the other device answering (23 Dec 2026, BC-3012): the
 * phone's card said "Live with the shop's computer" by the relay's own good word while that computer had been off for days.
 */
object LivePeers {

    /** While changes wait: a device silent for this long has not taken them. */
    const val WAIT_MS = 15 * 60_000L

    /**
     * Live within a day and two hours (a device says something at least daily, [LiveCloud.HEARTBEAT_MS]); quiet up to a
     * week; stale past [LiveCloud.STALE_MS], when the others stop holding their changes for it. A word dated in the future
     * (that day's clock ran ahead) proves nothing, so it is never "live" ([DeviceClock.since]).
     */
    fun standing(seen: Long?, now: Long): PeerState = when {
        seen == null -> PeerState.NEVER
        DeviceClock.since(seen, now) <= LiveCloud.HEARTBEAT_MS + 2 * 3_600_000L -> PeerState.LIVE
        DeviceClock.since(seen, now) <= LiveCloud.STALE_MS -> PeerState.QUIET
        else -> PeerState.STALE
    }

    /** The devices that cannot be called live now. */
    fun silent(peers: List<LiveSync.Peer>, now: Long): List<LiveSync.Peer> = peers.filter { standing(it.seen, now) != PeerState.LIVE }

    /** Whether the owner is told that his changes wait although the relay answers: some device has not been heard since. */
    fun changesWait(waiting: Long, peers: List<LiveSync.Peer>, now: Long): Boolean =
        waiting > 0L && peers.any { it.seen == null || DeviceClock.since(it.seen, now) > WAIT_MS }
}
