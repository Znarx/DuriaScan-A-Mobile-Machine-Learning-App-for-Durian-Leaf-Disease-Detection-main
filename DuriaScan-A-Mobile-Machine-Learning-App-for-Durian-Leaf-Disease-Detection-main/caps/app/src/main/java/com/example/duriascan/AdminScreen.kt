package com.example.duriascan

import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.launch
import java.util.*

@Composable
fun AdminScreen(navController: NavController) {

    // --------------------------
    // Original logic kept intact
    // --------------------------
    val apiKey = BuildConfig.OWM_API_KEY
    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser
    val db = FirebaseFirestore.getInstance()
    val storage = FirebaseStorage.getInstance("gs://duriascan-caps-92ebf.firebasestorage.app")
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var profilePicUrl by remember { mutableStateOf<String?>(null) }
    var fullName by remember { mutableStateOf<String?>(null) }

    var city by remember { mutableStateOf("Davao City") }
    var isLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var weather by remember { mutableStateOf<WeatherUI?>(null) }
    var isUploading by remember { mutableStateOf(false) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            val uid = currentUser?.uid ?: return@let
            val ref = storage.reference.child("admin_prof/$uid.jpg")
            isUploading = true

            ref.putFile(uri)
                .addOnSuccessListener {
                    ref.downloadUrl.addOnSuccessListener { downloadUrl ->
                        profilePicUrl = downloadUrl.toString()
                        db.collection("admin").document(uid)
                            .set(mapOf("profilePic" to downloadUrl.toString()), SetOptions.merge())
                            .addOnSuccessListener { isUploading = false
                                Toast.makeText(context, "✅ Profile updated successfully", Toast.LENGTH_SHORT).show()
                            }
                            .addOnFailureListener { e -> isUploading = false
                                Log.e("FirestoreError", "Firestore update failed", e)
                            }
                    }
                }
                .addOnFailureListener { e -> isUploading = false
                    Log.e("UploadError", "Upload failed", e)
                }
        }
    }

    LaunchedEffect(currentUser) {
        currentUser?.uid?.let { uid ->
            db.collection("admin").document(uid).get()
                .addOnSuccessListener { doc ->
                    if (doc.exists()) {
                        profilePicUrl = doc.getString("profilePic")
                        fullName = doc.getString("fullName")
                    }
                }
        }
    }

    LaunchedEffect(city) {
        scope.launch {
            try {
                isLoading = true
                weather = fetchWeather(city, apiKey)
            } catch (_: Exception) { error = "Unable to fetch weather" }
            finally { isLoading = false }
        }
    }

    BackHandler { }

    val scroll = rememberScrollState()
    val headerGradient = Brush.verticalGradient(colors = listOf(Color(0xFFA2B38B), Color(0xFFE4E9BE)))
    val lightCard = Color(0xFFE4E9BE)
    val displayName = fullName ?: currentUser?.displayName ?: currentUser?.email ?: "Admin"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .verticalScroll(scroll)
    ) {

        // --------------------------
        // Header section (original)
        // --------------------------
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .clip(RoundedCornerShape(bottomStart = 100.dp, bottomEnd = 90.dp))
                .background(brush = headerGradient)
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {

                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.06f))
                        .clickable { imagePickerLauncher.launch("image/*") },
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isUploading -> CircularProgressIndicator(color = Color(0xFFA2B38B), modifier = Modifier.size(36.dp))
                        profilePicUrl != null -> AsyncImage(model = profilePicUrl, contentDescription = "Admin Profile",
                            contentScale = ContentScale.Crop, modifier = Modifier.size(80.dp).clip(CircleShape))
                        else -> Image(painter = painterResource(id = R.drawable.user), contentDescription = "Default Profile",
                            contentScale = ContentScale.Crop, modifier = Modifier.size(80.dp).clip(CircleShape))
                    }
                }

                Spacer(Modifier.width(14.dp))

                Column {
                    Text("Admin Panel:", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(5.dp))
                    Text(displayName, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // --------------------------
        // Weather card (original)
        // --------------------------
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .offset(y = (-25).dp)
        ) {
            when {
                isLoading -> WeatherLoadingCard(lightCard)
                error != null -> WeatherErrorCard(lightCard, error)
                weather != null -> WeatherInfoCard(lightCard, weather!!)
            }
        }

        Spacer(Modifier.height(20.dp))

        // --------------------------
        // Updated buttons UI only
        // --------------------------
        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Transparent buttons with black text + border
            TransparentAdminButton("👥 Manage Users") { navController.navigate("manageUsers") }
            TransparentAdminButton("📊 View Affected Area Map") { navController.navigate("mapScreen") }
            TransparentAdminButton("🧠 Manage Recommendations & Tips") { navController.navigate("manageTips") }

            // Logout button shorter width, centered, custom color
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                AdminButton(
                    text = "🚪 Logout",
                    color = Color(0xFFFF2C2C),  // Updated color
                    width = 180.dp,              // Shorter width
                    onClick = {
                        auth.signOut()
                        navController.navigate("signin") { popUpTo("admin") { inclusive = true } }
                    }
                )
            }
        }

        Spacer(Modifier.height(30.dp))
    }
}

// --------------------------
// Transparent button composable
// --------------------------
@Composable
fun TransparentAdminButton(text: String, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color.Black),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(Modifier.padding(20.dp), contentAlignment = Alignment.Center) {
            Text(text, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Color.Black)
        }
    }
}

// --------------------------
// Updated AdminButton for custom width (Logout)
// --------------------------
@Composable
fun AdminButton(
    text: String,
    color: Color = Color(0xFFA2B38B),
    width: Dp? = null,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        modifier = if (width != null) Modifier.width(width).clickable { onClick() }
        else Modifier.fillMaxWidth().clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = color)
    ) {
        Box(
            Modifier
                .padding(20.dp)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center // Center the text
        ) {
            Text(text, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Color.White)
        }
    }
}


// --------------------------
// Weather Composables (original)
// --------------------------
@Composable
fun WeatherLoadingCard(lightCard: Color) {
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

@Composable
fun WeatherErrorCard(lightCard: Color, error: String?) {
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

@Composable
fun WeatherInfoCard(lightCard: Color, weather: WeatherUI) {
    Card(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = lightCard),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(weather.city, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("${weather.temp}°C", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text(weather.condition, fontSize = 13.sp)
                }

                val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                val icon = if (hour in 6..17) R.drawable.sun else R.drawable.moon
                Image(painter = painterResource(id = icon), contentDescription = null, modifier = Modifier.size(64.dp))
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                WeatherDetailItem(R.drawable.ic_humidity, "Humidity", "${weather.humidity}%")
                WeatherDetailItem(R.drawable.ic_air, "Wind", "${weather.windSpeed} m/s")
                WeatherDetailItem(R.drawable.ic_calendar, "Feels Like", "${weather.feelsLike}°C")
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text("Last update: ${weather.updatedAt}", fontSize = 12.sp)
        }
    }
}

@Composable
fun WeatherDetailItem(iconRes: Int, label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painter = painterResource(id = iconRes), contentDescription = label, modifier = Modifier.size(24.dp))
        Spacer(modifier = Modifier.height(4.dp))
        Text(label, fontSize = 12.sp)
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}
