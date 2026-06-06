package com.example.duriascan

import android.Manifest
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.tensorflow.lite.support.common.FileUtil
import org.tensorflow.lite.support.image.TensorImage
import org.tensorflow.lite.task.vision.classifier.ImageClassifier
import java.io.File
import java.io.IOException
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeafScanScreen() {
    val context = LocalContext.current
    val db = remember { RecommendationDatabase.getDatabase(context) }
    val dao = db.recommendationDao()

    var selectedImage by remember { mutableStateOf<Bitmap?>(null) }
    var predictionResult by remember { mutableStateOf("No scan yet") }
    var weatherInfo by remember { mutableStateOf("Fetching weather...") }
    val tempUri = remember { mutableStateOf<Uri?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var isScanned by remember { mutableStateOf(false) }

    var recommendationFromDb by remember { mutableStateOf("") }
    var tipsFromDb by remember { mutableStateOf("") }

    // 🌤 Weather
    LaunchedEffect(Unit) {
        CoroutineScope(Dispatchers.IO).launch {
            weatherInfo = fetchWeather() ?: "No internet (offline mode)"
        }
    }

    // Gallery launcher
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let {
            val bitmap = MediaStore.Images.Media.getBitmap(context.contentResolver, it)
            selectedImage = bitmap

            CoroutineScope(Dispatchers.Main).launch {
                isLoading = true
                isScanned = false
                predictionResult = "Analyzing image..."
                delay(3000)
                predictionResult = runModel(context, bitmap)
                isLoading = false
                isScanned = true

                val diseaseName = predictionResult.replace("Detected:", "").replace("Disease:", "").trim()
                val local = dao.getRecommendationByDisease(diseaseName)
                if (local != null) {
                    recommendationFromDb = local.recommendation
                    tipsFromDb = local.tips
                } else {
                    val firestore = FirebaseFirestore.getInstance()
                    firestore.collection("RecAndTips")
                        .whereEqualTo("diseaseName", diseaseName)
                        .get()
                        .addOnSuccessListener { snap ->
                            if (!snap.isEmpty) {
                                val doc = snap.documents.first()
                                recommendationFromDb =
                                    doc.getString("recommendation") ?: "No recommendation found."
                                tipsFromDb =
                                    doc.getString("tips") ?: "No tips available."
                            } else {
                                recommendationFromDb = "No recommendation found for $diseaseName."
                                tipsFromDb = "No tips available for this disease."
                            }
                        }
                        .addOnFailureListener {
                            recommendationFromDb = "Error fetching online data."
                            tipsFromDb = "Try again later."
                        }
                }
            }
        }
    }

    // Camera launcher
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && tempUri.value != null) {
            try {
                val bitmap = MediaStore.Images.Media.getBitmap(context.contentResolver, tempUri.value)
                selectedImage = bitmap

                CoroutineScope(Dispatchers.Main).launch {
                    isLoading = true
                    isScanned = false
                    predictionResult = "Analyzing image..."
                    delay(5000)
                    predictionResult = runModel(context, bitmap)
                    isLoading = false
                    isScanned = true

                    val diseaseName = predictionResult.replace("Detected:", "").replace("Disease:", "").trim()
                    val local = dao.getRecommendationByDisease(diseaseName)
                    if (local != null) {
                        recommendationFromDb = local.recommendation
                        tipsFromDb = local.tips
                    } else {
                        val firestore = FirebaseFirestore.getInstance()
                        firestore.collection("RecAndTips")
                            .whereEqualTo("diseaseName", diseaseName)
                            .get()
                            .addOnSuccessListener { snap ->
                                if (!snap.isEmpty) {
                                    val doc = snap.documents.first()
                                    recommendationFromDb =
                                        doc.getString("recommendation") ?: "No recommendation found."
                                    tipsFromDb =
                                        doc.getString("tips") ?: "No tips available."
                                } else {
                                    recommendationFromDb = "No recommendation found for $diseaseName."
                                    tipsFromDb = "No tips available for this disease."
                                }
                            }
                            .addOnFailureListener {
                                recommendationFromDb = "Error fetching online data."
                                tipsFromDb = "Try again later."
                            }
                    }
                }
            } catch (e: Exception) {
                Log.e("DuriaScan", "Error reading captured image", e)
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            tempUri.value?.let { uri -> cameraLauncher.launch(uri) }
        } else {
            Log.e("DuriaScan", "Camera permission denied")
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text("DuriaScan: Leaf Disease Detector") }) }) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(Color(0xFFFFFFFF))
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // ⚙️ BUTTONS
            Card(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(8.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFAFDD6))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Button(
                        onClick = {
                            try {
                                val photoFile = File.createTempFile("leaf_capture_", ".jpg", context.externalCacheDir)
                                tempUri.value = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.provider",
                                    photoFile
                                )
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            } catch (e: Exception) {
                                Log.e("DuriaScan", "Error creating temp file", e)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFA2B38B),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier.fillMaxWidth().height(55.dp)
                    ) {
                        Icon(painter = painterResource(id = R.drawable.cameravector), contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Captured Image")
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xFFE4E9BE),
                            contentColor = Color.Black
                        ),
                        border = BorderStroke(1.dp, Color.Black),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier.fillMaxWidth().height(55.dp)
                    ) {
                        Icon(painter = painterResource(id = R.drawable.imagevector), contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Upload Image")
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            selectedImage?.let {
                Image(bitmap = it.asImageBitmap(), contentDescription = null,
                    modifier = Modifier.fillMaxWidth().height(300.dp))
                Spacer(modifier = Modifier.height(20.dp))
            }

            if (isLoading) {
                CircularProgressIndicator()
                Spacer(modifier = Modifier.height(10.dp))
                Text("Analyzing... please wait ⏳")
                Spacer(modifier = Modifier.height(20.dp))
            }

            if (isScanned) {
                val currentDate = remember { Date(System.currentTimeMillis()) }

                // 👉 1st Card
                Card(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFAFDD6)) // ✅ New color
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(predictionResult)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Date: $currentDate")
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Weather: $weatherInfo")
                    }
                }

// 👉 2nd Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFAFDD6)) // ✅ New color
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Recommendation:", style = MaterialTheme.typography.titleMedium)
                        Text(recommendationFromDb)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

// 👉 3rd Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFAFDD6)) // ✅ New color
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Tips:", style = MaterialTheme.typography.titleMedium)
                        Text(tipsFromDb)
                    }
                }


                Spacer(modifier = Modifier.height(20.dp))

                // ✅ ADD HISTORY CONDITION FIXED HERE
                selectedImage?.let { bitmap ->
                    val isNotDurian = predictionResult.contains("Not Durian leaf", ignoreCase = true)
                    val isObject = predictionResult.contains("Object", ignoreCase = true)

                    when {
                        isNotDurian || isObject -> {
                            Text("🚫 Not a durian leaf or object — not saved to history.")
                        }
                        else -> {
                            Button(
                                onClick = {
                                    try {
                                        val path = saveBitmapToFile(context, bitmap)
                                        val newItem = ScanHistoryItem(
                                            result = predictionResult,
                                            timestamp = System.currentTimeMillis(),
                                            weather = weatherInfo,
                                            recommendation = recommendationFromDb,
                                            tips = tipsFromDb,
                                            imagePath = path
                                        )

                                        val newList = ScanHistoryStorage.load(context).toMutableList()
                                        newList.add(0, newItem)
                                        ScanHistoryStorage.save(context, newList)
                                        Log.d("DuriaScan", "✅ Added to history successfully")

                                        // ✅ Show alert to user
                                        android.widget.Toast.makeText(
                                            context,
                                            "✅ Scan added to history!",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    } catch (e: Exception) {
                                        Log.e("DuriaScan", "❌ Failed to add history", e)
                                        android.widget.Toast.makeText(
                                            context,
                                            "❌ Failed to add scan to history",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFE4E9BE),   // Button background
                                    contentColor = Color.Black             // Text color
                                )
                            ) {
                                Text("➕ Add to History")
                            }
                        }
                    }
                }

            }
        }
    }
}

// --- SAME FUNCTIONS BELOW ---
fun runModel(context: android.content.Context, bitmap: Bitmap): String {
    return try {
        val rawLabels = FileUtil.loadLabels(context, "labels.txt")
        val labels = rawLabels.map { it.split(" ", limit = 2).last() }
        val classifier = ImageClassifier.createFromFileAndOptions(
            context,
            "ml/durian_leaf_model_quantized (3).tflite",
            ImageClassifier.ImageClassifierOptions.builder().setMaxResults(1).build()
        )

        val image = TensorImage.fromBitmap(bitmap)
        val results = classifier.classify(image)
        if (results.isNotEmpty()) {
            val index = results[0].categories[0].index
            val label = if (index in labels.indices) labels[index] else "Unknown"
            "Disease: $label"
        } else "No disease detected"
    } catch (e: IOException) {
        Log.e("DuriaScan", "Error loading model", e)
        "Error loading model"
    } catch (e: Exception) {
        Log.e("DuriaScan", "Error during prediction", e)
        "Prediction failed: ${e.message}"
    }
}

fun fetchWeather(): String? {
    return try {
        val apiKey = BuildConfig.OWM_API_KEY
        val city = "Davao City"
        val client = OkHttpClient()
        val request = Request.Builder()
            .url("https://api.openweathermap.org/data/2.5/weather?q=$city&appid=$apiKey&units=metric")
            .build()
        val response = client.newCall(request).execute()
        val body = response.body?.string() ?: return null
        val json = JSONObject(body)
        val temp = json.getJSONObject("main").getDouble("temp")
        val desc = json.getJSONArray("weather").getJSONObject(0).getString("description")
        "${temp}°C, $desc"
    } catch (e: Exception) {
        Log.e("DuriaScan", "Weather fetch failed", e)
        null
    }
}
