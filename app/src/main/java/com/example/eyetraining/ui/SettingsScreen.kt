package com.example.eyetraining.ui

import android.app.TimePickerDialog
import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.example.eyetraining.ui.timer.canScheduleExactAlarms
import com.example.eyetraining.ui.timer.promptScheduleExactAlarmPermission
import com.example.eyetraining.ui.timer.startTimer
import com.example.eyetraining.ui.timer.stopTimer

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }

    var frequency by rememberSaveable { mutableStateOf(prefs.getInt("frequency", 20).toString()) }
    var breakDuration by rememberSaveable {
        mutableStateOf(
            prefs.getInt("break_duration", 20).toString()
        )
    }
    var startHour by rememberSaveable { mutableIntStateOf(prefs.getInt("start_hour", 9)) }
    var startMinute by rememberSaveable { mutableIntStateOf(prefs.getInt("start_minute", 0)) }
    var endHour by rememberSaveable { mutableIntStateOf(prefs.getInt("end_hour", 22)) }
    var endMinute by rememberSaveable { mutableIntStateOf(prefs.getInt("end_minute", 0)) }
    var isActive by rememberSaveable { mutableStateOf(prefs.getBoolean("timer_active", false)) }

    fun applyTimerSettings(active: Boolean) {
        Log.d("SettingsScreen", "Starting timer at ${frequency.toIntOrNull()} minutes")
        prefs.edit {
            putBoolean("timer_active", active)
                .putInt("frequency", frequency.toIntOrNull() ?: 20)
            // ... остальные настройки
        }

        if (active) {
            if (canScheduleExactAlarms(context)) {
                startTimer(context, frequency.toIntOrNull() ?: 20)
                Toast.makeText(context, "Timer started", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(
                    context,
                    "Enable exact alarms in settings for reliable reminders.",
                    Toast.LENGTH_LONG
                ).show()
                promptScheduleExactAlarmPermission(context)
            }
        } else {
            stopTimer(context)
            Toast.makeText(context, "Timer stopped", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        if (isActive) {
            applyTimerSettings(true)
        }
    }

    Column(
        modifier = modifier.padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(
                checked = isActive,
                onCheckedChange = {
                    isActive = it
                    // сохранение в настройки и запуск/остановка таймера
                    prefs.edit {
                        putInt("frequency", frequency.toIntOrNull() ?: 20)
                            .putInt("break_duration", breakDuration.toIntOrNull() ?: 20)
                            .putInt("start_hour", startHour)
                            .putInt("start_minute", startMinute)
                            .putInt("end_hour", endHour)
                            .putInt("end_minute", endMinute)
                            .putBoolean("timer_active", isActive)
                    }

                    applyTimerSettings(isActive)
                })
            Spacer(Modifier.width(8.dp))
            Text(if (isActive) "Timer is active" else "Timer is inactive")
        }
        OutlinedTextField(
            enabled = !isActive,
            value = frequency,
            onValueChange = { frequency = it },
            label = { Text("Frequency (minutes)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            enabled = false,
            value = breakDuration,
            onValueChange = { breakDuration = it },
            label = { Text("Break duration (seconds)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        val timePickerDialog = TimePickerDialog(
            context,
            { _, hour: Int, minute: Int ->
                startHour = hour
                startMinute = minute
            },
            startHour,
            startMinute,
            true
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Active from: %02d:%02d".format(startHour, startMinute))
            Spacer(Modifier.width(8.dp))
            Button(enabled = !isActive, onClick = { timePickerDialog.show() }) { Text("Pick Start") }
        }
        val endTimePickerDialog = TimePickerDialog(
            context,
            { _, hour: Int, minute: Int ->
                endHour = hour
                endMinute = minute
            },
            endHour,
            endMinute,
            true
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("to: %02d:%02d".format(endHour, endMinute))
            Spacer(Modifier.width(8.dp))
            Button(enabled = !isActive, onClick = { endTimePickerDialog.show() }) { Text("Pick End") }
        }
    }
}
