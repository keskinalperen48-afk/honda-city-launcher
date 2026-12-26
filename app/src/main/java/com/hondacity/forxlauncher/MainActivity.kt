package com.hondacity.forxlauncher

import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.database.ContentObserver
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.KeyEvent
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var tvGreeting: TextView
    private lateinit var tvClock: TextView
    private lateinit var tvDate: TextView
    private lateinit var ivCar: ImageView
    private lateinit var btnHeadlights: TextView

    private val handler = Handler(Looper.getMainLooper())

    // 0 = Ön Çapraz, 1 = Yan Profil, 2 = Arka Görünüm
    private var carAngleIndex = 0
    // 0 = Otomatik (ILL kablosu / parlaklık değişimi / gece modu), 1 = Açık, 2 = Kapalı
    private var headlightMode = 0
    private var hardwareIllState: Boolean? = null
    private var brightnessIllState: Boolean? = null
    private var lastBrightness: Int = -1

    private val prefs by lazy { getSharedPreferences("honda_city_prefs", Context.MODE_PRIVATE) }

    private val clockRunnable = object : Runnable {
        override fun run() {
            updateClock()
            handler.postDelayed(this, 1000L)
        }
    }

    // For-X / Topway / TS10 / FYT ILL (far) yayınlarını dinler
    private val illReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                "com.android.intent.action.ILL_ON" -> hardwareIllState = true
                "com.android.intent.action.ILL_OFF" -> hardwareIllState = false
                else -> {
                    val extras = intent.extras
                    if (extras != null) {
                        for (key in listOf("ill", "state", "status", "light", "value", "ILL", "bIll")) {
                            if (extras.containsKey(key)) {
                                val v = extras.get(key)
                                hardwareIllState = when (v) {
                                    is Boolean -> v
                                    is Int -> v != 0
                                    is String -> v == "1" || v.equals("true", true) || v.equals("on", true)
                                    else -> hardwareIllState
                                }
                                break
                            }
                        }
                    }
                }
            }
            if (headlightMode == 0 && carAngleIndex == 0) {
                updateCarVisual()
            }
        }
    }

    // ILL kablosu bağlı For-X cihazlarda far açıldığında ekran parlaklığı anında düşer, kapanınca yükselir
    private val brightnessObserver = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) {
            super.onChange(selfChange)
            val current = readScreenBrightness()
            if (current >= 0) {
                if (lastBrightness >= 0) {
                    if (current <= lastBrightness - 12) {
                        brightnessIllState = true
                    } else if (current >= lastBrightness + 12) {
                        brightnessIllState = false
                    }
                }
                lastBrightness = current
            }
            if (headlightMode == 0 && carAngleIndex == 0) {
                updateCarVisual()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvGreeting = findViewById(R.id.tvGreeting)
        tvClock = findViewById(R.id.tvClock)
        tvDate = findViewById(R.id.tvDate)
        ivCar = findViewById(R.id.ivCar)
        btnHeadlights = findViewById(R.id.btnHeadlights)

        lastBrightness = readScreenBrightness()
        loadDriverName()
        setupListeners()
        registerHeadlightSensors()
        updateCarVisual()
    }

    override fun onResume() {
        super.onResume()
        handler.post(clockRunnable)
        updateCarVisual()
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(clockRunnable)
    }

    override fun onDestroy() {
        super.onDestroy()
        try { unregisterReceiver(illReceiver) } catch (_: Exception) {}
        try { contentResolver.unregisterContentObserver(brightnessObserver) } catch (_: Exception) {}
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (headlightMode == 0 && carAngleIndex == 0) {
            updateCarVisual()
        }
    }

    private fun readScreenBrightness(): Int {
        return try {
            Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        } catch (_: Exception) {
            -1
        }
    }

    private fun registerHeadlightSensors() {
        val filter = IntentFilter().apply {
            addAction("com.tw.ill")
            addAction("com.tw.car.ill")
            addAction("com.topway.ill")
            addAction("com.ts.ill")
            addAction("com.syu.ms.ill")
            addAction("com.qf.ill")
            addAction("com.forx.ill")
            addAction("com.autochips.ill")
            addAction("android.intent.action.ILL_STATUS")
            addAction("com.android.intent.action.ILL_ON")
            addAction("com.android.intent.action.ILL_OFF")
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(illReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                registerReceiver(illReceiver, filter)
            }
        } catch (_: Exception) {}

        try {
            contentResolver.registerContentObserver(
                Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS),
                false,
                brightnessObserver
            )
        } catch (_: Exception) {}
    }

    private fun loadDriverName() {
        val name = prefs.getString("driver_name", "")?.trim().orEmpty()
        tvGreeting.text = if (name.isEmpty()) "Hoşgeldin" else "Hoşgeldin $name"
    }

    private fun setupListeners() {
        ivCar.setOnClickListener {
            carAngleIndex = (carAngleIndex + 1) % 3
            updateCarVisual()
        }

        btnHeadlights.setOnClickListener {
            headlightMode = (headlightMode + 1) % 3
            btnHeadlights.text = when (headlightMode) {
                1 -> "Farlar: Açık"
                2 -> "Farlar: Kapalı"
                else -> "Farlar: Oto"
            }
            carAngleIndex = 0
            updateCarVisual()
        }

        findViewById<TextView>(R.id.btnCarLink).setOnClickListener {
            launchFirstAvailable(
                listOf(
                    "com.zjinnova.zlink",
                    "com.zjinnova.zlink5",
                    "com.carletter.car",
                    "com.syu.carlink",
                    "com.ts.carplay"
                ),
                "CarPlay / Android Auto uygulaması (ZLink/CarLink) bulunamadı"
            )
        }

        findViewById<TextView>(R.id.btnPrev).setOnClickListener { sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) }
        findViewById<TextView>(R.id.btnPlayPause).setOnClickListener { sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }
        findViewById<TextView>(R.id.btnNext).setOnClickListener { sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) }

        findViewById<LinearLayout>(R.id.tileRadio).setOnClickListener {
            launchFirstAvailable(
                listOf(
                    "com.ts.MainUI",
                    "com.syu.radio",
                    "com.tw.radio",
                    "com.qf.radio",
                    "com.microntek.radio",
                    "com.android.fmradio"
                ),
                "Radyo uygulaması bulunamadı, Uygulamalar menüsünden açabilirsiniz"
            )
        }

        findViewById<LinearLayout>(R.id.tilePhone).setOnClickListener {
            launchFirstAvailable(
                listOf(
                    "com.syu.bt",
                    "com.tw.bt",
                    "com.ts.bt",
                    "com.qf.bt",
                    "com.android.dialer"
                ),
                "Bluetooth Telefon uygulaması bulunamadı"
            )
        }

        findViewById<LinearLayout>(R.id.tileNav).setOnClickListener {
            launchFirstAvailable(
                listOf(
                    "com.google.android.apps.maps",
                    "ru.yandex.yandexnavi",
                    "com.waze",
                    "com.nng.igoprimoisr.javaclient"
                ),
                "Navigasyon uygulaması bulunamadı"
            )
        }

        findViewById<LinearLayout>(R.id.tileMusic).setOnClickListener {
            launchFirstAvailable(
                listOf(
                    "com.spotify.music",
                    "com.google.android.apps.youtube.music",
                    "com.syu.music",
                    "com.tw.music",
                    "com.android.music"
                ),
                "Müzik uygulaması bulunamadı"
            )
        }

        findViewById<LinearLayout>(R.id.tileApps).setOnClickListener {
            showAppDrawerDialog()
        }

        findViewById<LinearLayout>(R.id.tileSettings).setOnClickListener {
            showSettingsDialog()
        }
    }

    private fun updateClock() {
        val now = Date()
        val tr = Locale("tr", "TR")
        tvClock.text = SimpleDateFormat("HH:mm", tr).format(now)
        tvDate.text = SimpleDateFormat("dd.MM.yyyy EEEE", tr).format(now)
    }

    private fun isHeadlightsOn(): Boolean {
        return when (headlightMode) {
            1 -> true
            2 -> false
            else -> {
                // 1) For-X ILL donanım yayını
                hardwareIllState?.let { return it }
                // 2) For-X ILL parlaklık düşüşü / yükselişi
                brightnessIllState?.let { return it }
                // 3) Android sistem Gece Modu
                val nightFlags = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                if (nightFlags == Configuration.UI_MODE_NIGHT_YES) return true
                // 4) Başlangıçta ekran zaten kısık parlaklıktaysa (< 115)
                val b = readScreenBrightness()
                b in 1..114
            }
        }
    }

    private fun updateCarVisual() {
        val resId = when {
            carAngleIndex == 0 && isHeadlightsOn() -> R.drawable.car_front_night
            carAngleIndex == 0 -> R.drawable.car_front_day
            carAngleIndex == 1 -> R.drawable.car_side
            else -> R.drawable.car_rear
        }
        ivCar.setImageResource(resId)
    }

    private fun sendMediaKey(keyCode: Int) {
        val down = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
            putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        }
        val up = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
            putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_UP, keyCode))
        }
        sendOrderedBroadcast(down, null)
        sendOrderedBroadcast(up, null)
    }

    private fun launchFirstAvailable(packages: List<String>, fallbackMessage: String) {
        for (pkg in packages) {
            val intent = packageManager.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                startActivity(intent)
                return
            }
        }
        Toast.makeText(this, fallbackMessage, Toast.LENGTH_SHORT).show()
    }

    private fun showAppDrawerDialog() {
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = packageManager.queryIntentActivities(mainIntent, 0)
            .sortedBy { it.loadLabel(packageManager).toString().lowercase(Locale("tr", "TR")) }

        val labels = apps.map { it.loadLabel(packageManager).toString() }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Yüklü Uygulamalar")
            .setItems(labels) { _, which ->
                val pkg = apps[which].activityInfo.packageName
                packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it) }
            }
            .setNegativeButton("Kapat", null)
            .show()
    }

    private fun showSettingsDialog() {
        val options = arrayOf("Sürücü Adını Değiştir", "Android Sistem Ayarları")
        AlertDialog.Builder(this)
            .setTitle("Honda City Launcher Ayarları")
            .setItems(options) { _, which ->
                if (which == 0) {
                    val input = EditText(this).apply {
                        hint = "Örn: Ahmet"
                        setText(prefs.getString("driver_name", ""))
                    }
                    AlertDialog.Builder(this)
                        .setTitle("Karşılama Adı")
                        .setView(input)
                        .setPositiveButton("Kaydet") { _, _ ->
                            prefs.edit().putString("driver_name", input.text.toString().trim()).apply()
                            loadDriverName()
                        }
                        .setNegativeButton("İptal", null)
                        .show()
                } else {
                    startActivity(Intent(Settings.ACTION_SETTINGS))
                }
            }
            .show()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // Ana ekran launcher olduğu için geri tuşuyla çıkmayı engelle
    }
}
