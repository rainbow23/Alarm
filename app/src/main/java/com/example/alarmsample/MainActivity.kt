package com.example.alarmsample

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var tvSelectedTime: TextView
    private lateinit var tvAlarmStatus: TextView
    private lateinit var btnPickTime: Button
    private lateinit var btnSetAlarm: Button
    private lateinit var btnCancelAlarm: Button

    private lateinit var alarmScheduler: AlarmScheduler
    private var selectedCalendar: Calendar? = null

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                Toast.makeText(this, "通知が許可されました", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "通知が拒否されました。設定から許可してください。", Toast.LENGTH_LONG).show()
            }
        }

    private val requestExactAlarmSettings =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            updateAlarmStatus()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        alarmScheduler = AlarmScheduler(this)

        tvSelectedTime = findViewById(R.id.tvSelectedTime)
        tvAlarmStatus = findViewById(R.id.tvAlarmStatus)
        btnPickTime = findViewById(R.id.btnPickTime)
        btnSetAlarm = findViewById(R.id.btnSetAlarm)
        btnCancelAlarm = findViewById(R.id.btnCancelAlarm)

        btnPickTime.setOnClickListener { showTimePicker() }
        btnSetAlarm.setOnClickListener { setAlarm() }
        btnCancelAlarm.setOnClickListener { cancelAlarm() }

        requestNotificationPermissionIfNeeded()
        updateAlarmStatus()
    }

    private fun showTimePicker() {
        val now = Calendar.getInstance()
        val picker = MaterialTimePicker.Builder()
            .setTimeFormat(TimeFormat.CLOCK_24H)
            .setHour(now.get(Calendar.HOUR_OF_DAY))
            .setMinute(now.get(Calendar.MINUTE))
            .setTitleText("アラーム時刻を選択")
            .build()

        picker.addOnPositiveButtonClickListener {
            val calendar = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, picker.hour)
                set(Calendar.MINUTE, picker.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                // 選択時刻が現在より過去なら翌日に設定
                if (timeInMillis <= System.currentTimeMillis()) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            selectedCalendar = calendar

            val sdf = SimpleDateFormat("MM/dd HH:mm", Locale.JAPAN)
            tvSelectedTime.text = "設定時刻: ${sdf.format(calendar.time)}"
            btnSetAlarm.isEnabled = true
        }

        picker.show(supportFragmentManager, "time_picker")
    }

    private fun setAlarm() {
        val calendar = selectedCalendar ?: return

        if (!alarmScheduler.canScheduleExactAlarms()) {
            Toast.makeText(this, "正確なアラームの設定を許可してください", Toast.LENGTH_LONG).show()
            alarmScheduler.buildExactAlarmSettingsIntent()?.let {
                requestExactAlarmSettings.launch(it)
            }
            return
        }

        val success = alarmScheduler.schedule(
            triggerAtMillis = calendar.timeInMillis,
            label = "アラーム"
        )

        if (success) {
            getSharedPreferences(BootReceiver.PREFS_NAME, MODE_PRIVATE).edit()
                .putLong(BootReceiver.KEY_ALARM_TIME, calendar.timeInMillis)
                .putString(BootReceiver.KEY_ALARM_LABEL, "アラーム")
                .apply()
            updateAlarmStatus()
            Toast.makeText(this, "アラームをセットしました", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "アラームのセットに失敗しました", Toast.LENGTH_SHORT).show()
        }
    }

    private fun cancelAlarm() {
        alarmScheduler.cancel()
        getSharedPreferences(BootReceiver.PREFS_NAME, MODE_PRIVATE).edit()
            .remove(BootReceiver.KEY_ALARM_TIME)
            .remove(BootReceiver.KEY_ALARM_LABEL)
            .apply()
        selectedCalendar = null
        tvSelectedTime.text = "時刻を選択してください"
        btnSetAlarm.isEnabled = false
        updateAlarmStatus()
        Toast.makeText(this, "アラームをキャンセルしました", Toast.LENGTH_SHORT).show()
    }

    private fun updateAlarmStatus() {
        val prefs = getSharedPreferences(BootReceiver.PREFS_NAME, MODE_PRIVATE)
        val alarmTimeMillis = prefs.getLong(BootReceiver.KEY_ALARM_TIME, -1L)

        if (alarmTimeMillis != -1L && alarmTimeMillis > System.currentTimeMillis()) {
            val sdf = SimpleDateFormat("MM/dd HH:mm", Locale.JAPAN)
            tvAlarmStatus.text = "アラーム: セット済み (${sdf.format(alarmTimeMillis)})"
            tvAlarmStatus.setTextColor(ContextCompat.getColor(this, android.R.color.holo_green_dark))
        } else {
            tvAlarmStatus.text = "アラーム: 未設定"
            tvAlarmStatus.setTextColor(ContextCompat.getColor(this, android.R.color.darker_gray))
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
