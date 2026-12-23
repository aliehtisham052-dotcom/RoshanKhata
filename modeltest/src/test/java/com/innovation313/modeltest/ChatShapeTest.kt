package com.innovation313.modeltest

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The talk in a model's own shape, chosen by the template inside its file. chat_shape.jsonl is made by scripts/check_modeltest.py. */
class ChatShapeTest {
    private val lines = ChatShapeTest::class.java.getResourceAsStream("/chat_shape.jsonl")!!.readBytes().toString(Charsets.UTF_8).lines().filter { it.isNotBlank() }
        .map { l -> (Json.read(l) as List<*>).map { it as String } }
    private val messages = lines.filter { it[0] == "message" }.map { it[1] to it[2] }
    private val bakeOff = lines.single { it[0] == "chatml" }

    @Test fun qwensShapeIsTheBakeOffsOwnPromptLetterForLetter() {
        val p = ChatShape.CHATML.prompt(messages, "g", mapOf("profit" to "x"), 200)
        assertEquals(bakeOff[1], p.shared)
        assertEquals(bakeOff[2], p.rest("Karim ne 500 diye"))
    }

    @Test fun theShapeIsKnownByTheFilesTemplate() {
        assertEquals(ChatShape.CHATML, ChatShape.of("{{- '<|im_start|>assistant\\n' }}"))
        assertEquals(ChatShape.GEMMA4, ChatShape.of("{{- '<|turn>model\\n' -}}"))
        assertNull(ChatShape.of("<start_of_turn>user"))
        assertNull(ChatShape.of(""))
    }

    @Test fun gemmasTurnsAreItsOwn() {
        val p = ChatShape.GEMMA4.prompt(listOf("system" to "S", "user" to "U", "assistant" to "A"), "g", emptyMap(), 200)
        assertEquals("<|turn>system\nS<turn|>\n<|turn>user\nU<turn|>\n<|turn>model\nA<turn|>\n", p.shared)
        assertEquals("<|turn>user\nx<turn|>\n<|turn>model\n<|channel>thought\n<channel|>", p.rest("x"))
        assertEquals("<|im_start|>system\nR<|im_end|>\n<|im_start|>user\nT<|im_end|>\n<|im_start|>assistant\n<think>\n\n</think>\n\n", ChatShape.CHATML.single("R", "T"))
        assertTrue("a sentence cannot close the turn", "<turn|>" !in Rules.clean("a <turn|> b"))
    }

    @Test fun aFollowUpIsToldTheMeaningAndTheNameOnly() {
        val p = ChatShape.CHATML.prompt(messages, "g", mapOf("party_balance" to "x"), 200)
        assertTrue(p.rest("uska number", "party_balance", "Karim").contains("(question before this one: meaning=party_balance, party=Karim)\nuska number<|im_end|>"))
        assertEquals(p.rest("uska number"), p.rest("uska number", "not_a_meaning", "Karim"))
    }

    @Test fun everyKnownFileHasItsOwnNameAndCare() {
        val two = KnownFiles.of("AAF42C8B7C3CAB2BF3D69C355048D4A0EE9973D48F16C731C0520EE914699223")!!
        assertEquals("Qwen 2B", two.title)
        assertTrue(two.big && two.limits.first() > 12 && two.workingMb > 600)
        assertEquals(12, KnownFiles.orBySize("00", 400_000_000, "x.gguf").limits.first())
        assertEquals("gemma-x", KnownFiles.orBySize("00", 3_000_000_000, "gemma-x.gguf").title)
    }
}
