package com.hondacity.forxlauncher

import android.Manifest
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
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
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity(), LocationListener {

    private lateinit var tvGreeting: TextView
    private lateinit var tvClock: TextView
    private lateinit var tvDate: TextView
    private lateinit var tvSpeed: TextView
    private lateinit var tvDriveStatus: TextView
    private lateinit var ivCar: ImageView
    private lateinit var btnHeadlights: TextView

    private val handler = Handler(Looper.getMainLooper())
    private var locationManager: LocationManager? = null

    // 0 = Ön Çapraz, 1 = Yan Profil, 2 = Arka Görünüm
    private var carAngleIndex = 0
    // 0 = Otomatik (18:30-06:30), 1 = Açık, 2 = Kapalı
    private var headlightMode = 0
    private var isDrivingMode = false

    private val prefs by lazy { getSharedPreferences("honda_city_prefs", Context.MODE_PRIVATE) }

    private val clockRunnable = object : Runnable {
        override fun run() {
            updateClockAndHeadlights()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvGreeting = findViewById(R.id.tvGreeting)
        tvClock = findViewById(R.id.tvClock)
        tvDate = findViewById(R.id.tvDate)
        tvSpeed = findViewById(R.id.tvSpeed)
        tvDriveStatus = findViewById(R.id.tvDriveStatus)
        ivCar = findViewById(R.id.ivCar)
        btnHeadlights = findViewById(R.id.btnHeadlights)

        loadDriverName()
        setupListeners()
        updateCarVisual()
        requestGpsSpeed()
    }

    override fun onResume() {
        super.onResume()
        handler.post(clockRunnable)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(clockRunnable)
    }

    private fun loadDriverName() {
        val name = prefs.getString("driver_name", "")?.trim().orEmpty()
        tvGreeting.text = if (name.isEmpty()) "Hoşgeldin" else "Hoşgeldin $name"
    }

    private fun setupListeners() {
        // Araca dokununca açı değiştir
        ivCar.setOnClickListener {
            if (!isDrivingMode) {
                carAngleIndex = (carAngleIndex + 1) % 3
                updateCarVisual()
            }
        }

        // Far modu değiştir (Oto -> Açık -> Kapalı)
        btnHeadlights.setOnClickListener {
            headlightMode = (headlightMode + 1) % 3
            btnHeadlights.text = when (headlightMode) {
                1 -> "Farlar: Açık"
                2 -> "Farlar: Kapalı"
                else -> "Farlar: Oto"
            }
            updateCarVisual()
        }

        // CarPlay / Android Auto (ZLink / CarLink / TLink)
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

        // Medya kontrolleri (sistem medya tuşları gönderir)
        findViewById<TextView>(R.id.btnPrev).setOnClickListener { sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) }
        findViewById<TextView>(R.id.btnPlayPause).setOnClickListener { sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }
        findViewById<TextView>(R.id.btnNext).setOnClickListener { sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) }

        // 1. Radyo (For-X / TS10 / TS18 / FYT / Allwinner radyo paketleri)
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

        // 2. Telefon / Bluetooth Arama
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

        // 3. Navigasyon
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

        // 4. Müzik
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

        // 5. Tüm Uygulamalar (App Drawer)
        findViewById<LinearLayout>(R.id.tileApps).setOnClickListener {
            showAppDrawerDialog()
        }

        // 6. Ayarlar (Sürücü adı düzenleme veya Android sistem ayarları)
        findViewById<LinearLayout>(R.id.tileSettings).setOnClickListener {
            showSettingsDialog()
        }
    }

    private fun updateClockAndHeadlights() {
        val now = Date()
        val tr = Locale("tr", "TR")
        tvClock.text = SimpleDateFormat("HH:mm", tr).format(now)
        tvDate.text = SimpleDateFormat("dd.MM.yyyy EEEE", tr).format(now)
        if (headlightMode == 0 && carAngleIndex == 0 && !isDrivingMode) {
            updateCarVisual()
        }
    }

    private fun isHeadlightsOn(): Boolean {
        return when (headlightMode) {
            1 -> true
            2 -> false
            else -> {
                val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                hour >= 18 || hour < 6
            }
        }
    }

    private fun updateCarVisual() {
        val resId = when {
            isDrivingMode -> R.drawable.car_rear
            carAngleIndex == 0 && isHeadlightsOn() -> R.drawable.car_front_night
            carAngleIndex == 0 -> R.drawable.car_front_day
            carAngleIndex == 1 -> R.drawable.car_side
            else -> R.drawable.car_rear
        }
        ivCar.setImageResource(resId)
    }

    private fun requestGpsSpeed() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),
                1001
            )
            return
        }
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        try {
            locationManager?.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 1f, this)
        } catch (_: Exception) {
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1001 && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            requestGpsSpeed()
        }
    }

    override fun onLocationChanged(location: Location) {
        val speedKmh = (location.speed * 3.6f).toInt().coerceAtLeast(0)
        tvSpeed.text = "$speedKmh km/sa"
        val moving = speedKmh >= 5
        if (moving != isDrivingMode) {
            isDrivingMode = moving
            tvDriveStatus.text = if (moving) "Sürüş Modu" else "Park Halinde"
            updateCarVisual()
        }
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
