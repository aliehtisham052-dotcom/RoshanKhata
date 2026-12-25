package com.innovation313.roshankhata.data

import org.junit.Assume.assumeTrue
import org.junit.Test

/** Runs [MindDump] with the arguments in RK_MIND_DUMP (absolute paths, space apart): the first stage's trainer on a runner. Skipped otherwise. */
class MindDumpRunTest {
    @Test fun dump() {
        val a = System.getenv("RK_MIND_DUMP").orEmpty().split(' ').filter { it.isNotEmpty() }
        assumeTrue(a.isNotEmpty())
        MindDump.main(a.toTypedArray())
    }
}
