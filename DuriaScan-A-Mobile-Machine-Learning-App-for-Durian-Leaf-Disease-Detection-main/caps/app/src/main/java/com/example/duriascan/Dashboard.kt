package com.example.duriascan

import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.*
import kotlin.random.Random

@Composable
fun DashboardScreen(navController: NavController) {
    val apiKey = BuildConfig.OWM_API_KEY
    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser
    val db = FirebaseFirestore.getInstance()

    var profilePicUrl by remember { mutableStateOf<String?>(null) }
    var fullName by remember { mutableStateOf<String?>(null) }

    // Load user info
    LaunchedEffect(currentUser) {
        currentUser?.uid?.let { uid ->
            db.collection("users").document(uid).get()
                .addOnSuccessListener { doc ->
                    if (doc.exists()) {
                        profilePicUrl = doc.getString("profilePic")
                        fullName = doc.getString("fullName")
                    }
                }
                .addOnFailureListener { e ->
                    Log.e("Dashboard", "Failed to fetch profile", e)
                }
        }
    }

    var city by remember { mutableStateOf("Davao City") }
    var isLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var weather by remember { mutableStateOf<WeatherUI?>(null) }
    var seasonStatus by remember { mutableStateOf("") }

    suspend fun reloadWeather() {
        isLoading = true
        error = null
        try {
            weather = fetchWeather(city, apiKey)
            seasonStatus = determineDurianSeason()
        } catch (e: Exception) {
            Log.e("Dashboard", "fetchWeather failed", e)
            error = if (e.message?.contains("Unable to resolve host") == true) "offline" else e.message
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(city) {
        reloadWeather()
    }

    val scrollState = rememberScrollState()

    val pageBg = Color(0xFFFFFFFF)
    val headerGreen = Color(0xFFA2B38B)
    val lightCard = Color(0xFFE4E9BE)
    val displayName = fullName ?: currentUser?.displayName ?: currentUser?.email ?: "Farmer"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBg)
            .verticalScroll(scrollState)
    ) {
        // Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp)
                .clip(RoundedCornerShape(bottomStart = 100.dp, bottomEnd = 90.dp))
                .background(headerGreen)
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.06f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (profilePicUrl != null) {
                        AsyncImage(
                            model = profilePicUrl,
                            contentDescription = "Profile Picture",
                            contentScale = ContentScale.Crop, // <-- ensure it fills the circle
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .clickable { navController.navigate("profile") }
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.user),
                            contentDescription = "Profile",
                            contentScale = ContentScale.Crop, // <-- ensure default image fills the circle
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .clickable { navController.navigate("profile") }
                        )
                    }
                }


                Spacer(modifier = Modifier.width(14.dp))

                Column {
                    Text("Welcome:", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.Black.copy(alpha = 0.9f))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(displayName, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                }
            }
        }

// Weather card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .offset(y = (-25).dp)
        ) {
            when {
                isLoading -> {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = lightCard)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(20.dp)
                        ) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Fetching weather...", fontSize = 14.sp)
                        }
                    }
                }

                error != null -> {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = lightCard)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("⚠️ Unable to fetch weather", fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(error ?: "Unknown error", fontSize = 13.sp)
                        }
                    }
                }

                weather != null -> {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = lightCard),
                        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(weather!!.city, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("${weather!!.temp}°C", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                                    Text(weather!!.condition, fontSize = 13.sp)
                                }

                                val currentHour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
                                val isDayTime = currentHour in 6..17
                                val weatherIcon = if (isDayTime) R.drawable.sun else R.drawable.moon

                                Image(
                                    painter = painterResource(weatherIcon),
                                    contentDescription = if (isDayTime) "Daytime" else "Nighttime",
                                    modifier = Modifier.size(64.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Humidity, Wind, Feels Like - icon on top, label + value below
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                // Humidity
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_humidity),
                                        contentDescription = "Humidity",
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Humidity", fontSize = 12.sp)
                                    Text("${weather!!.humidity}%", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }

                                // Wind
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_air),
                                        contentDescription = "Wind",
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Wind", fontSize = 12.sp)
                                    Text("${weather!!.windSpeed} m/s", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }

                                // Feels Like
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_calendar),
                                        contentDescription = "Feels like",
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text("Feels Like", fontSize = 12.sp)
                                    Text("${weather!!.feelsLike}°C", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }


                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Last update: ${weather!!.updatedAt}", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(0.dp))



        // Quick icons
        Column(modifier = Modifier.padding(horizontal = 0.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconWithLabel(R.drawable.camera, "Leaf Scan") { navController.navigate("scanLeaf") }
                IconWithLabel(R.drawable.history, "History") { navController.navigate("historyScreen") }
                IconWithLabel(R.drawable.map, "Map") { navController.navigate("mapScreen") }
                IconWithLabel(R.drawable.user, "Profile") { navController.navigate("profile") }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Durian Season & Soil Condition
        Column(modifier = Modifier.padding(horizontal = 18.dp)) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = headerGreen)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Durian Season Status", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(seasonStatus.ifBlank { "Loading..." }, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Note:", fontWeight = FontWeight.SemiBold)
                    Text("Season ranges vary regionally. Philippines peak: Jun–Sep.", fontSize = 13.sp)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = headerGreen)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Soil Condition", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Spacer(modifier = Modifier.height(8.dp))

                    // LIVE Soil Data from weather API
                    val soilTemp = weather?.temp ?: 28.0
                    val soilMoisture = weather?.humidity?.toDouble() ?: 55.0

                    val soilStatus = when {
                        soilMoisture < 40 -> "Too dry — needs watering 💧"
                        soilMoisture in 40.0..70.0 -> "Good moisture level 🌱"
                        else -> "Too wet — risk of root rot ⚠️"
                    }

                    Text("Temperature: ${"%.1f".format(soilTemp)}°C")
                    Text("Moisture: ${"%.1f".format(soilMoisture)}%")
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Condition: $soilStatus")

                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
fun IconWithLabel(icon: Int, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Card(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.size(72.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent) // Fully transparent
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onClick() }
                    .border(
                        width = 1.dp,
                        color = Color.Black,
                        shape = RoundedCornerShape(16.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = icon),
                    contentDescription = label,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = label, fontSize = 12.sp)
    }
}

// ---------------------------
// Data + helpers
// ---------------------------

data class WeatherUI(
    val city: String,
    val temp: Double,
    val feelsLike: Double,
    val condition: String,
    val humidity: Int,
    val windSpeed: Double,
    val updatedAt: String
)

suspend fun fetchWeather(city: String, apiKey: String): WeatherUI = withContext(Dispatchers.IO) {
    val client = OkHttpClient()
    val encodedCity = URLEncoder.encode(city.ifBlank { "Davao City" }, "UTF-8")
    val url = "https://api.openweathermap.org/data/2.5/weather?q=$encodedCity&appid=$apiKey&units=metric"

    val request = Request.Builder().url(url).build()
    client.newCall(request).execute().use { response ->
        if (!response.isSuccessful) throw Exception("HTTP ${response.code}")
        val body = response.body?.string() ?: throw Exception("Empty body")
        val json = JSONObject(body)
        val main = json.getJSONObject("main")
        val weatherArr = json.getJSONArray("weather").getJSONObject(0)
        val wind = json.optJSONObject("wind")
        val dt = json.optLong("dt", 0L)

        WeatherUI(
            city = json.optString("name", city),
            temp = main.optDouble("temp"),
            feelsLike = main.optDouble("feels_like"),
            condition = weatherArr.optString("description", "Unknown").replaceFirstChar { it.uppercase() },
            humidity = main.optInt("humidity", 0),
            windSpeed = wind?.optDouble("speed", 0.0) ?: 0.0,
            updatedAt = if (dt > 0) {
                val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                sdf.format(Date(dt * 1000))
            } else ""
        )
    }
}

fun determineDurianSeason(now: Date = Date()): String {
    val month = Calendar.getInstance().apply { time = now }.get(Calendar.MONTH) + 1
    return when (month) {
        in 6..8 -> "Peak durian season (likely abundant). Typical Peak: June–August."
        5, 9 -> "Durian season (start/end). You may find fruit in markets."
        4, 10 -> "Early/Late season — limited availability."
        else -> "Off-season. Fresh local durian unlikely."
    }
}
