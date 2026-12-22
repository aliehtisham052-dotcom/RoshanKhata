package com.innovation313.roshankhata

import android.view.View
import android.widget.ScrollView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** RK-188: on a phone on its side the band and the titles scroll with the nine languages; Continue stays. */
@RunWith(AndroidJUnit4::class)
class LanguageLandscapeTest {

    @Test @Config(qualifiers = "w640dp-h330dp-land")
    fun `the head scrolls on a low screen`() {
        ActivityScenario.launch(LanguageActivity::class.java).use { s ->
            s.onActivity { a ->
                assertTrue(inScroll(a.findViewById(R.id.langHeader)))
                assertTrue(inScroll(a.findViewById(R.id.langTitles)))
                assertTrue(inScroll(a.findViewById(R.id.langUrdu)))
                assertFalse(inScroll(a.findViewById(R.id.btnLangContinue)))
            }
        }
    }

    @Test @Config(qualifiers = "w360dp-h640dp-port")
    fun `the head stays fixed on an upright phone`() {
        ActivityScenario.launch(LanguageActivity::class.java).use { s ->
            s.onActivity { a -> assertFalse(inScroll(a.findViewById(R.id.langHeader))) }
        }
    }

    private fun inScroll(v: View): Boolean = generateSequence(v.parent) { it.parent }.any { it is ScrollView }

}
