package com.innovation313.roshankhata.data

import android.content.Context
import java.util.Locale

/** The language [this] gives its words in; a sheet drawn from it takes its dates and units from here too ([DateWords.inLanguageOf]). */
fun Context.sheetLanguage(): Locale = resources.configuration.locales[0]
