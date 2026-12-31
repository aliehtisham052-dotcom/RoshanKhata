package com.innovation313.roshankhata.data

import com.innovation313.roshankhata.data.HudhudActing.Act
import com.innovation313.roshankhata.data.HudhudActing.Doing
import com.innovation313.roshankhata.data.HudhudActing.Thought
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** What Hudhud does (31 Dec 2026, the owner's approved film): his movements, and that nothing of him ever jumps, doubles or comes off. */
class HudhudActingTest {
    private val pack = HudhudFigureTest.pack
    private fun him(seed: Int = 3) = HudhudActing(seed).also { it.pack = pack }
    private fun HudhudActing.go(ms: Int, each: (HudhudFigure.Pose) -> Unit = {}) { var left = ms; while (left > 0) { step(16f); each(pose); left -= 16 } }

    @Test fun `every act is a movement of the film, is over in time and he stands again`() {
        for (act in Act.entries) {
            val a = him()
            a.go(200)
            a.play(act)
            var moved = false
            a.go(400) { moved = moved || !it.straight || abs(it.nod) > 0.5f }
            a.go(1_600) { moved = moved || !it.straight || abs(it.nod) > 0.5f }
            assertTrue("$act: he did not move", act == Act.PLAIN || moved)
            if (act == Act.SIT) { a.go(6_000); assertTrue("he sits on", a.pose.dip > 20f); a.play(Act.SIT) }
            a.go(9_500)
            assertTrue("$act: he does not stand again", a.pose.straight)
            assertEquals(0f, a.pose.rise, 0.5f)
        }
        for (takes in HudhudActing.SCRIPTS.values + HudhudActing.THOUGHTS.values.flatten()) for (t in takes) assertTrue(t.track, pack.frames(t.track) > 10 && t.to < pack.frames(t.track))
        for ((act, look) in HudhudActing.MEANT) assertTrue("$act", look.second < pack.frames(look.first))
    }

    @Test fun `nothing of him jumps, whatever comes in the middle of whatever`() {
        // ARRIVE begins beside the page, where nobody sees him
        val acts = Act.entries.filter { it != Act.PLAIN && it != Act.ARRIVE }
        for (seed in 1..40) {
            val a = him(seed)
            var n = seed * 7
            val before = HudhudFigure.Pose()
            a.go(100)
            repeat(8) {
                n = (n * 31 + 17) % 1009
                when (n % 5) { 0 -> a.doing(Doing.LISTEN); 1 -> a.doing(Doing.THINK); 2 -> { a.doing(Doing.SPEAK); a.play(acts[n % acts.size]) }; else -> { a.doing(Doing.REST); a.play(acts[n % acts.size]) } }
                before.set(a.pose)
                a.go(300 + n) { p ->
                    val wing = if (p.nearChain == before.nearChain || p.near < 0.3f && before.near < 0.3f) abs(p.near - before.near) else maxOf(p.near, before.near)
                    assertTrue("near wing ${before.nearChain}/${before.near} to ${p.nearChain}/${p.near}", wing < 0.75f)
                    val far = if (p.farChain == before.farChain || p.far < 0.3f && before.far < 0.3f) abs(p.far - before.far) else maxOf(p.far, before.far)
                    assertTrue("far wing ${before.farChain}/${before.far} to ${p.farChain}/${p.far}", far < 0.75f)
                    val head = if (p.head == before.head) abs(p.headWay - before.headWay) else maxOf(p.headWay, before.headWay)
                    assertTrue("head ${before.head}/${before.headWay} to ${p.head}/${p.headWay}", head < 0.3f)
                    assertTrue("lean ${before.lean} to ${p.lean}", abs(p.lean - before.lean) < 2.5f)
                    assertTrue("dip ${before.dip} to ${p.dip}", abs(p.dip - before.dip) < 9f)
                    before.set(p)
                }
            }
        }
    }

    @Test fun `he listens with a wing at his ear for as long as he is told, then stands`() {
        val a = him()
        a.doing(Doing.LISTEN)
        a.go(1_600)
        repeat(20) { a.go(500); assertTrue("${a.pose.near}", a.pose.nearChain == 1 && a.pose.near > 4.5f) }
        a.doing(Doing.REST)
        a.go(1_200)
        assertTrue(a.pose.straight)
    }

    @Test fun `a sad owner is never given a hop, a laugh or raised wings`() {
        for (act in listOf(Act.DOWN, Act.SOFT, Act.WARN, Act.DUE, Act.SORRY)) {
            val a = him(); a.doing(Doing.SPEAK); a.play(act)
            a.go(9_000) { assertTrue("$act", it.rise < 1f && (it.nearChain != 0 || it.near < 3f) && it.far < 3f) }
        }
    }

    @Test fun `his thinking is never the same twice running, and an answer ends it at once`() {
        for (about in Thought.entries) {
            val a = him()
            var last = ""
            repeat(6) {
                a.doing(Doing.THINK); a.go(300); a.think(about); a.go(900)
                val now = a.track
                assertTrue(now.isNotEmpty())
                last = now
                a.doing(Doing.SPEAK); a.play(Act.SHOW); a.go(700)
                assertNotEquals("he thinks on after the answer", "think", a.track)
                a.doing(Doing.REST); a.go(6_000)
            }
            assertTrue(last.isNotEmpty())
        }
        for (ways in HudhudActing.THOUGHTS.values) assertTrue(ways.size >= 2)
    }

    @Test fun `while he speaks his wing rests between phrases`() {
        val a = him()
        a.doing(Doing.SPEAK); a.play(Act.PLAIN)
        var out = 0; var was = false
        var ms = 0
        a.go(30_000) { ms += 16; a.say(if (ms / 400 % 4 == 3) 0f else 0.6f); val open = it.far > 1f; if (open && !was) out++; was = open }
        assertTrue("$out gestures in half a minute", out in 2..8)
    }

    @Test fun `left alone he is still after a minute, and between breaths the phone may sleep`() {
        val a = him()
        var slept = false; var t = 0f
        while (t < HudhudActing.STILL_AFTER_MS + 12_000f) { val n = a.step(100f); t += 100f; if (n > 0f) slept = true }
        assertTrue(slept)
        assertEquals(HudhudActing.STILL, a.step(100f), 0f)
    }

    @Test fun `a slow phone's long steps end in the same place`() {
        for (act in listOf(Act.JOY, Act.LEDGER, Act.BYE)) {
            val slow = him(); val fast = him()
            slow.play(act); fast.play(act)
            repeat(20) { slow.step(80f) }; repeat(100) { fast.step(16f) }
            assertEquals("$act", fast.pose.near, slow.pose.near, 0.35f)
            assertEquals("$act", fast.pose.far, slow.pose.far, 0.35f)
        }
    }

    @Test fun `animations off, he looks what he means and does not move`() {
        val a = him()
        a.play(Act.WARN); a.settle()
        assertEquals("WARN", pack.heads[a.pose.head]); assertTrue(a.pose.headWay > 0.9f)
        assertTrue(a.pose.rise == 0f && a.pose.breath == 0f && a.pose.lid == 0f)
        a.play(Act.PLAIN); a.settle()
        assertTrue(a.pose.straight)
    }

    @Test fun `he waits for pieces that are not read yet, and lets it be when they never come`() {
        val a = him()
        var there = false
        a.ready = { there }
        a.play(Act.JOY)
        a.go(500) { assertTrue(it.straight) }
        there = true
        a.go(600)
        assertFalse(a.pose.straight)
        val b = him(); b.ready = { false }
        b.play(Act.JOY)
        b.go(6_000) { assertTrue(it.straight) }
        assertEquals("", b.track)
    }

    @Test fun `the beak follows the sound and is shut in silence`() {
        val a = him(); a.doing(Doing.SPEAK)
        a.say(0.9f); a.go(200); assertEquals(2, a.pose.beak)
        a.say(0f); a.go(200); assertEquals(0, a.pose.beak)
        // the film's own talk is not his voice
        a.play(Act.SHOW); a.go(1_200) { assertEquals(0, it.beak) }
    }
}
