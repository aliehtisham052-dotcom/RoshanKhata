package com.innovation313.roshankhata.data

import android.content.Context
import com.innovation313.roshankhata.AndroidAutomationSettings

/**
 * "Aaj ka kaam" on the phone (24 Dec 2026): [Routine] with what only this phone knows (who is signed in, whose reminder was
 * opened today, the Radar's switch, the closing hour), for the bell's page and Home's strip alike. Reads only; off the main thread.
 */
object HomeRoutine {

    fun viewer(context: Context): Routine.Viewer = Routine.Viewer.now(ViewerMode.isOn(context))

    suspend fun day(context: Context, dao: KhataDao): Routine.Day = Routine.read(
        dao, viewer(context), ReminderLog.openedToday(context),
        radar = com.innovation313.roshankhata.ui.RadarUi.on(context),
        closingHour = AndroidAutomationSettings(context).hour(Automations.Kind.DAY_END),
        onFailed = { _, e -> CrashLog.record(context, e) }
    )

    /** The bell's rows the day's list does not already say: "Also worth a look". */
    fun also(day: Routine.Day, alerts: List<HomeAlerts.Alert>): List<HomeAlerts.Alert> = alerts.filter { a ->
        when (a.kind) {
            HomeAlerts.Kind.CHEQUE -> RoutineWords.also(day, LedgerAlerts.Kind.CHEQUE)
            // The shelf's row that could not be read stays: its step failed too, and says() keeps it.
            HomeAlerts.Kind.STOCK -> RoutineWords.also(day, LedgerAlerts.Kind.STOCK)
            HomeAlerts.Kind.EXPIRING -> RoutineWords.also(day, LedgerAlerts.Kind.EXPIRING)
            HomeAlerts.Kind.DRAWER -> RoutineWords.also(day, LedgerAlerts.Kind.DRAWER)
            HomeAlerts.Kind.LATE -> !Routine.saysLate(day)
            else -> true
        }
    }
}
