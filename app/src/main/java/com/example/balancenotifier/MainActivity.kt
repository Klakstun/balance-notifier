package com.example.balancenotifier

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var urlInput: EditText
    private lateinit var pathInput: EditText
    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = getSharedPreferences("balance_prefs", Context.MODE_PRIVATE)

        urlInput = findViewById(R.id.urlInput)
        pathInput = findViewById(R.id.pathInput)
        statusText = findViewById(R.id.statusText)

        urlInput.setText(prefs.getString("url", ""))
        pathInput.setText(prefs.getString("path", ""))

        createChannel()

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        findViewById<Button>(R.id.refreshBtn).setOnClickListener { refresh() }
        findViewById<Button>(R.id.clearBtn).setOnClickListener {
            getSystemService(NotificationManager::class.java).cancel(NOTIF_ID)
            statusText.text = "已清除通知"
        }
    }

    private fun refresh() {
        val url = urlInput.text.toString().trim()
        val path = pathInput.text.toString().trim()

        if (url.isEmpty()) {
            Toast.makeText(this, "请先填写查询地址", Toast.LENGTH_SHORT).show()
            return
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            Toast.makeText(this, "地址需以 http:// 或 https:// 开头", Toast.LENGTH_SHORT).show()
            return
        }
        if (path.isEmpty()) {
            Toast.makeText(this, "请填写余额字段路径", Toast.LENGTH_SHORT).show()
            return
        }

        prefs.edit().putString("url", url).putString("path", path).apply()
        statusText.text = "正在查询…"

        thread {
            try {
                val value = fetchAndResolve(url, path)
                if (value == null || value === JSONObject.NULL) {
                    throw RuntimeException("未找到字段 $path")
                }
                val text = value.toString()
                runOnUiThread {
                    statusText.text = "余额: $text"
                    updateNotification(text)
                }
            } catch (e: Exception) {
                val msg = e.message ?: e.javaClass.simpleName
                runOnUiThread {
                    statusText.text = "查询失败: $msg"
                    updateNotification("查询失败")
                }
            }
        }
    }

    private fun fetchAndResolve(urlStr: String, path: String): Any? {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = 10000
        conn.readTimeout = 10000
        conn.setRequestProperty("Accept", "application/json")
        try {
            val code = conn.responseCode
            val body = if (code in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
            }
            if (code !in 200..299) {
                throw RuntimeException("HTTP $code ${body.take(120)}")
            }
            val trimmed = body.trimStart()
            val root: Any = when {
                trimmed.startsWith("{") -> JSONObject(body)
                trimmed.startsWith("[") -> JSONArray(body)
                else -> throw RuntimeException("响应不是 JSON")
            }
            return resolvePath(root, path)
        } finally {
            conn.disconnect()
        }
    }

    private fun resolvePath(root: Any, path: String): Any? {
        var cur: Any? = root
        for (seg in path.split('.')) {
            val s = seg.trim()
            if (s.isEmpty()) continue
            cur = when (cur) {
                is JSONObject -> if (cur.has(s)) cur.get(s) else null
                is JSONArray -> {
                    val idx = s.toIntOrNull() ?: return null
                    if (idx in 0 until cur.length()) cur.get(idx) else null
                }
                else -> null
            } ?: return null
        }
        return cur
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(NotificationManager::class.java)
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder: Notification.Builder = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        val notif = builder
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("API 余额")
            .setContentText("余额: $text")
            .setContentIntent(pi)
            .setOngoing(true)
            .setShowWhen(false)
            .build()
        nm.notify(NOTIF_ID, notif)
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "余额通知", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    companion object {
        private const val CHANNEL_ID = "balance"
        private const val NOTIF_ID = 1001
    }
}
