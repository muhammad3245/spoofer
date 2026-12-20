package com.spooferpro.data.repository

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.spooferpro.data.db.SavedRoutineDao
import com.spooferpro.data.db.SpoofRoutineEntity
import com.spooferpro.service.MockLocationService
import com.spooferpro.service.ScheduledSpoofReceiver
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

data class RoutineStop(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val transportMode: String = "WALK",
    val speedKmh: Float = 5f,
    val dwellSeconds: Int = 15,
)

@Singleton
class RoutineRepository
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val dao: SavedRoutineDao,
        private val gson: Gson,
    ) {
        fun getAll(): Flow<List<SpoofRoutineEntity>> = dao.getAll()

        suspend fun getById(id: Long): SpoofRoutineEntity? = dao.getById(id)

        fun decodeStops(stopsJson: String): List<RoutineStop> {
            return runCatching {
                val type = object : TypeToken<List<RoutineStop>>() {}.type
                gson.fromJson<List<RoutineStop>>(stopsJson, type) ?: emptyList()
            }.getOrDefault(emptyList())
        }

        fun encodeStops(stops: List<RoutineStop>): String = gson.toJson(stops)

        suspend fun saveRoutine(
            name: String,
            stops: List<RoutineStop>,
            scheduledHour: Int? = null,
            scheduledMinute: Int? = null,
            loopRoutine: Boolean = false,
        ): Long {
            val entity =
                SpoofRoutineEntity(
                    name = name,
                    stopsJson = encodeStops(stops),
                    scheduledHour = scheduledHour,
                    scheduledMinute = scheduledMinute,
                    loopRoutine = loopRoutine,
                )
            val id = dao.insert(entity)
            if (scheduledHour != null && scheduledMinute != null) {
                scheduleAlarm(id, name, scheduledHour, scheduledMinute)
            }
            return id
        }

        suspend fun updateSchedule(
            routine: SpoofRoutineEntity,
            hour: Int?,
            minute: Int?,
        ) {
            dao.insert(routine.copy(scheduledHour = hour, scheduledMinute = minute))
            if (hour != null && minute != null) {
                scheduleAlarm(routine.id, routine.name, hour, minute)
            } else {
                cancelAlarm(routine.id)
            }
        }

        suspend fun deleteRoutine(routine: SpoofRoutineEntity) {
            cancelAlarm(routine.id)
            dao.delete(routine)
        }

        fun scheduleAlarm(
            routineId: Long,
            routineName: String,
            hour: Int,
            minute: Int,
        ): Long {
            val safeHour = hour.coerceIn(0, 23)
            val safeMinute = minute.coerceIn(0, 59)
            val cal =
                Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, safeHour)
                    set(Calendar.MINUTE, safeMinute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    if (timeInMillis <= System.currentTimeMillis()) {
                        add(Calendar.DAY_OF_YEAR, 1)
                    }
                }
            val intent =
                Intent(context, ScheduledSpoofReceiver::class.java).apply {
                    action = MockLocationService.ACTION_START_ROUTINE
                    putExtra(MockLocationService.EXTRA_ROUTINE_ID, routineId)
                    putExtra(MockLocationService.EXTRA_LABEL, routineName)
                }
            val pi =
                PendingIntent.getBroadcast(
                    context,
                    routineId.toInt(),
                    intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            runCatching {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            }
            return cal.timeInMillis
        }

        fun cancelAlarm(routineId: Long) {
            val intent =
                Intent(context, ScheduledSpoofReceiver::class.java).apply {
                    action = MockLocationService.ACTION_START_ROUTINE
                }
            val pi =
                PendingIntent.getBroadcast(
                    context,
                    routineId.toInt(),
                    intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
                ) ?: return
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }
