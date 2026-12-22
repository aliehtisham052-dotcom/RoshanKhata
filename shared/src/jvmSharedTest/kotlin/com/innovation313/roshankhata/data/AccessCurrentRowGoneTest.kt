package com.innovation313.roshankhata.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** H4-19 (22 Dec 2026): a person removed, or given another role or PIN, does not stay signed in with the old rights. */
class AccessCurrentRowGoneTest {

    private val hina = Staff(id = 4, name = "Hina", monthlySalary = 0.0, role = Role.MANAGER, pinHash = "h", pinSalt = "s", uid = "u4")

    @Before fun counter() {
        Access.resetForTest()
        Access.switchCounterMode(true)
        Access.signIn(hina)
    }

    @After fun clean() { Access.onSession = null; Access.resetForTest() }

    @Test fun `removed, demoted or given a new PIN is signed out`() {
        for (row in listOf(null, hina.copy(isActive = false), hina.copy(role = Role.CASHIER), hina.copy(role = null), hina.copy(pinHash = "h2"), hina.copy(pinSalt = "s2"))) {
            Access.signIn(hina)
            Access.staffChanged(4, row)
            assertNull("$row", Access.current)
            assertTrue(Access.locked)
        }
    }

    @Test fun `another change only refreshes the copy`() {
        Access.staffChanged(4, hina.copy(name = "Hina Kamran", monthlySalary = 100.0))
        assertEquals("Hina Kamran", Access.userName)
        assertTrue(Access.can(Access.Permission.EDIT_BOOK))
    }

    @Test fun `somebody else's row, or nobody signed in, changes nothing`() {
        Access.staffChanged(5, null)
        assertEquals("Hina", Access.userName)
        Access.signInOwner()
        Access.staffChanged(4, null)
        assertTrue(Access.ownerIn)
    }

    @Test fun `every sign-in and sign-out is told, a refresh is not`() {
        var told = 0
        Access.onSession = { told++ }
        Access.signInOwner(); Access.signIn(hina); Access.signOut(); Access.switchCounterMode(false)
        assertEquals(4, told)
        Access.signIn(hina)
        Access.staffChanged(4, hina.copy(phone = "0300 1234567"))
        assertEquals(5, told)
        Access.onSession = { error("a listener that fails") }
        Access.signOut()
        assertFalse(Access.locked)
        assertNull(Access.current)
    }
}
