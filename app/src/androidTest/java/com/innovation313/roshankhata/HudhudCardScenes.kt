package com.innovation313.roshankhata

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import android.view.ViewGroup
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.innovation313.roshankhata.data.AnswerBook
import com.innovation313.roshankhata.data.AnswerCard
import com.innovation313.roshankhata.data.BookRecords.Picture
import com.innovation313.roshankhata.data.BookRecords.PictureOf
import com.innovation313.roshankhata.data.Hudhud
import com.innovation313.roshankhata.ui.HudhudSheet
import java.io.File

/**
 * Hudhud's option rows and the pictures on his card (2 Jan 2027), on his real sheet with made-up cards ([HudhudSheet.proof]): for the screen
 * proofs, in whatever look they are in, and for the test that taps them. Made-up people; the pictures are drawn here, no photograph.
 */
internal object HudhudCardScenes {

    private const val NOBODY = 9_999_001L
    private const val WHO = "Zarnab Traders"
    private val GET = Hudhud.Ask.Parties(listOf(NOBODY))
    private val LAST = Hudhud.Ask.Person(listOf(NOBODY), Hudhud.Facet.LAST_PAYMENT)
    private val GOODS = Hudhud.Ask.Took(listOf(NOBODY), emptyList())

    enum class Scene(val picture: String) {
        CHOICES("61-hudhud-choices"), CHOSEN("62-hudhud-choice-open"), FACE("63-hudhud-face"), BILLS("64-hudhud-bill-pictures"), ELSEWHERE("65-hudhud-picture-elsewhere")
    }

    /** The sheet over [a] with the card of [scene]. */
    fun open(a: Activity, scene: Scene): BottomSheetDialog? {
        val paths = drawn(a)
        // The card, the tap and the answer in its row.
        ScreenProofKit.afterMs = if (scene == Scene.CHOSEN) 5000L else 2500L
        HudhudSheet.proof = { ask -> if (ask == GET) owes(a) else card(a, scene, paths) }
        val sheet = HudhudSheet.open(a, ask = a.getString(R.string.vq_who_owes_most), speak = false)
        if (scene == Scene.CHOSEN) tapFirst(sheet)
        return sheet
    }

    fun done() { HudhudSheet.proof = null; ScreenProofKit.afterMs = 1500L }

    /** Once the rows are there the first of them is tapped. */
    private fun tapFirst(sheet: BottomSheetDialog?, tries: Int = 20) {
        val rows = sheet?.findViewById<ViewGroup>(R.id.hudOptions) ?: return
        rows.postDelayed({ if (rows.childCount > 1) rows.getChildAt(1).performClick() else if (tries > 0) tapFirst(sheet, tries - 1) }, 200)
    }

    private fun owes(c: Context) = AnswerCard(
        AnswerCard.Mood.CALM, label = WHO, figure = AnswerBook.money(12_500.0), money = true,
        lines = listOf(c.getString(R.string.cash_photo) + " 118"), openParty = NOBODY, ask = GET
    )

    private fun card(c: Context, scene: Scene, paths: List<String>): AnswerCard {
        val now = System.currentTimeMillis()
        fun bill(kind: PictureOf, i: Int, amount: Double) = Picture(kind, i.toLong(), paths[i % paths.size], NOBODY, WHO, now - i * 9 * 86_400_000L, amount)
        return when (scene) {
            Scene.CHOICES, Scene.CHOSEN -> AnswerCard(
                AnswerCard.Mood.CALM, options = listOf(GET, LAST, GOODS), optionCard = true, quiet = true,
                optionLabels = mapOf(GET to "$WHO se kitna lena hai", LAST to "$WHO ne aakhri dafa kitna diya", GOODS to "$WHO ne kitna maal liya")
            )
            Scene.FACE, Scene.ELSEWHERE -> AnswerCard(
                AnswerCard.Mood.CALM, label = WHO, figure = AnswerBook.money(12_500.0), money = true, lines = listOf("Chak 12"), openParty = NOBODY,
                pictures = listOf(Picture(PictureOf.PERSON, NOBODY, if (scene == Scene.FACE) paths[0] else "/not/on/this/phone.jpg", NOBODY, WHO, null, null))
            )
            Scene.BILLS -> AnswerCard(
                AnswerCard.Mood.CALM, label = "$WHO: 3",
                pictures = listOf(
                    bill(PictureOf.BILL, 1, 4_500.0), bill(PictureOf.CHEQUE, 2, 1_234_567.0),
                    Picture(PictureOf.CASH, 3, "/not/on/this/phone.jpg", null, null, now - 30 * 86_400_000L, 1_800.0)
                )
            )
        }
    }

    /** Three made-up pictures: a plain face and two papers. */
    private fun drawn(c: Context): List<String> = (0..2).map { n ->
        val file = File(File(c.filesDir, "bills").apply { mkdirs() }, "proof_card_$n.png")
        if (!file.exists()) {
            val bmp = Bitmap.createBitmap(480, if (n == 0) 480 else 640, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            canvas.drawColor(if (n == 0) Color.rgb(207, 232, 204) else Color.rgb(246, 241, 226))
            paint.color = Color.rgb(15, 92, 46)
            if (n == 0) { canvas.drawCircle(240f, 180f, 84f, paint); canvas.drawCircle(240f, 470f, 170f, paint) }
            else {
                canvas.drawRect(50f, 60f, 300f, 96f, paint)
                paint.color = Color.rgb(170, 164, 148)
                for (i in 0..6) canvas.drawRect(50f, 160f + i * 54f, 430f, 168f + i * 54f, paint)
                paint.color = Color.rgb(142, 34, 38)
                canvas.drawRect(270f, 560f, 430f, 596f, paint)
            }
            file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bmp.recycle()
        }
        file.absolutePath
    }

    fun rows(sheet: BottomSheetDialog): List<View> = sheet.findViewById<ViewGroup>(R.id.hudOptions)!!.let { g -> (0 until g.childCount).map { g.getChildAt(it) } }
}
