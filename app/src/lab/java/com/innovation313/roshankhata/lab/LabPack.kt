package com.innovation313.roshankhata.lab

import com.innovation313.roshankhata.R

/**
 * The one optional pack of the lab's page and its parts (the owner, 23 Dec 2026: everything works inside the phone, and the pack is never
 * required). Without it the assistant answers exactly as he does today. A part that is not [ready] yet is shown switched off and nothing
 * of the app asks it; the ears are plugged in here when their test is over. ONLY in the lab build.
 */
enum class LabPack(val title: Int, val ready: Boolean) {
    /** Reads what a sentence means: the model file ([LabReader]). */
    MIND(R.string.lab_part_mind, true),
    /** Hears Urdu without the internet: its place only. */
    EARS(R.string.lab_part_ears, false)
}
