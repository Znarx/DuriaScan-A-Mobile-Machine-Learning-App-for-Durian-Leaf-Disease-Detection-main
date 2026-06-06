package com.example.duriascan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

// ==========================
// Data Model
// ==========================
data class ScanHistoryItem(
    val result: String,
    val timestamp: Long,
    val weather: String,
    val recommendation: String,
    val tips: String,
    val imagePath: String?,
    var status: String = "Normal" // Normal / Help / Rescue
)

// ==========================
// SharedPreferences Storage
// ==========================
object ScanHistoryStorage {
    private const val PREF_NAME = "scan_history"

    private fun getKeyForUser(userId: String?): String = "history_${userId ?: "guest"}"

    fun save(context: Context, history: List<ScanHistoryItem>) {
        val user = FirebaseAuth.getInstance().currentUser
        val key = getKeyForUser(user?.uid)
        try {
            val arr = JSONArray()
            history.forEach {
                val obj = JSONObject()
                obj.put("result", it.result)
                obj.put("timestamp", it.timestamp)
                obj.put("weather", it.weather)
                obj.put("recommendation", it.recommendation)
                obj.put("tips", it.tips) // ✅ Save tips
                obj.put("imagePath", it.imagePath ?: JSONObject.NULL)
                obj.put("status", it.status)
                arr.put(obj)
            }

            context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(key, arr.toString())
                .apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun load(context: Context): List<ScanHistoryItem> {
        val user = FirebaseAuth.getInstance().currentUser
        val key = getKeyForUser(user?.uid)
        return try {
            val str = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .getString(key, null) ?: return emptyList()
            val arr = JSONArray(str)
            val list = mutableListOf<ScanHistoryItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    ScanHistoryItem(
                        result = obj.optString("result", "Unknown"),
                        timestamp = obj.optLong("timestamp", 0L),
                        weather = obj.optString("weather", "Unknown"),
                        recommendation = obj.optString("recommendation", "N/A"),
                        tips = obj.optString("tips", "No tips available"), // ✅ Load tips
                        imagePath = if (obj.isNull("imagePath")) null else obj.optString("imagePath"),
                        status = obj.optString("status", "Normal")
                    )
                )
            }
            list
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }
}

// ==========================
// Helpers
// ==========================
fun saveBitmapToFile(context: Context, bitmap: Bitmap): String {
    val file = File(context.filesDir, "scan_${System.currentTimeMillis()}.jpg")
    FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out) }
    return file.absolutePath
}

fun isInternetAvailable(context: Context): Boolean {
    val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val capabilities = connectivityManager.getNetworkCapabilities(connectivityManager.activeNetwork)
    return capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
}

fun uploadHelpToFirebase(item: ScanHistoryItem, onResult: (Boolean) -> Unit) {
    val user = FirebaseAuth.getInstance().currentUser ?: return onResult(false)
    val db = FirebaseFirestore.getInstance()
    val data = hashMapOf(
        "result" to item.result,
        "timestamp" to item.timestamp,
        "weather" to item.weather,
        "recommendation" to item.recommendation,
        "tips" to item.tips, // ✅ Upload tips
        "imagePath" to (item.imagePath ?: ""),
        "status" to "Help"
    )
    db.collection("users")
        .document(user.uid)
        .collection("scans")
        .document(item.timestamp.toString())
        .set(data)
        .addOnSuccessListener { onResult(true) }
        .addOnFailureListener { onResult(false) }
}

fun deleteHelpFromFirebase(item: ScanHistoryItem, onResult: (Boolean) -> Unit) {
    val user = FirebaseAuth.getInstance().currentUser ?: return onResult(false)
    val db = FirebaseFirestore.getInstance()
    db.collection("users")
        .document(user.uid)
        .collection("scans")
        .document(item.timestamp.toString())
        .delete()
        .addOnSuccessListener { onResult(true) }
        .addOnFailureListener { onResult(false) }
}

// ==========================
// 🧩 MAIN UI - Scan History Screen
// ==========================
@Composable
fun ScanHistoryScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var scanHistory by remember { mutableStateOf(ScanHistoryStorage.load(context)) }
    var isRescued by remember { mutableStateOf(false) }

    // 🔹 Fetch user rescue status from Firestore (latest scan)
    LaunchedEffect(true) {
        val user = FirebaseAuth.getInstance().currentUser ?: return@LaunchedEffect
        val db = FirebaseFirestore.getInstance()
        try {
            val snapshot = db.collection("users")
                .document(user.uid)
                .collection("scans")
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(1)
                .get()
                .await()

            if (snapshot.documents.isNotEmpty()) {
                val latestStatus = snapshot.documents[0].getString("status") ?: ""
                isRescued = latestStatus.equals("Helped", true)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // 🔹 Error dialog
    var showError by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFFAF8F0))
            .padding(16.dp)
    ) {
        Text(
            text = "Scan History",
            color = Color(0xFF4A7C2C),
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
        )
        Spacer(modifier = Modifier.height(16.dp))

        if (scanHistory.isEmpty()) {
            EmptyHistoryPlaceholder()
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(scanHistory) { item ->
                    HistoryCard(
                        item = item,
                        isRescued = isRescued,
                        onDelete = {
                            scope.launch(Dispatchers.IO) {
                                val newList = scanHistory.toMutableList().apply { remove(item) }
                                ScanHistoryStorage.save(context, newList)
                                scanHistory = newList
                                if (item.status == "Help") deleteHelpFromFirebase(item) {}
                            }
                        },
                        onHelpToggle = { updatedItem ->
                            scope.launch(Dispatchers.IO) {
                                val user = FirebaseAuth.getInstance().currentUser
                                val hasInternet = isInternetAvailable(context)
                                if (user == null) {
                                    errorMessage = "No account logged in."
                                    showError = true
                                    return@launch
                                }
                                if (!hasInternet) {
                                    errorMessage = "No internet connection."
                                    showError = true
                                    return@launch
                                }

                                val newList = scanHistory.map {
                                    if (it.timestamp == updatedItem.timestamp) updatedItem else it
                                }
                                ScanHistoryStorage.save(context, newList)
                                scanHistory = newList

                                if (updatedItem.status == "Help") uploadHelpToFirebase(updatedItem) {}
                                else deleteHelpFromFirebase(updatedItem) {}
                            }
                        }
                    )
                }
            }
        }

        if (showError) {
            AlertDialog(
                onDismissRequest = { showError = false },
                confirmButton = { Button(onClick = { showError = false }) { Text("OK") } },
                title = { Text("⚠️ Error") },
                text = { Text(errorMessage) }
            )
        }
    }
}

@Composable
fun EmptyHistoryPlaceholder() {
    Box(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFFF4EBC3), shape = RoundedCornerShape(12.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "NO SCAN HISTORY AVAILABLE",
                color = Color(0xFF8C6E3C),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center
            )
        }
    }
}

// ==========================
// 🧩 History Card (with Recommendation + Tips)
// ==========================
@Composable
fun HistoryCard(
    item: ScanHistoryItem,
    isRescued: Boolean,
    onDelete: () -> Unit,
    onHelpToggle: (ScanHistoryItem) -> Unit
) {
    var isHelp by remember { mutableStateOf(item.status == "Help") }
    var showFullRecommendation by remember { mutableStateOf(false) }

    val cardColor = when {
        isRescued -> Color(0xFFADD8E6)
        isHelp -> Color(0xFFBC4749)
        else -> Color(0xFF6A994E)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Image
            item.imagePath?.let { path ->
                val file = File(path)
                if (file.exists()) {
                    val bitmap = BitmapFactory.decodeFile(file.absolutePath)
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Scanned Leaf",
                        modifier = Modifier.fillMaxWidth().height(180.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            Text(
                item.result,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(item.timestamp)),
                color = Color(0xFFD9F0C7),
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text("🌤 ${item.weather}", color = Color(0xFFD9F0C7))
            Spacer(modifier = Modifier.height(8.dp))

            // 💡 Recommendation + Tips with See more
            val fullText = "💡 ${item.recommendation}\n\n📝 Tips:\n${item.tips}"
            if (fullText.length > 80) {
                Text(
                    text = if (showFullRecommendation) fullText else fullText.take(80) + "...",
                    color = Color(0xFFFFF3B0)
                )
                Text(
                    text = if (showFullRecommendation) "See less" else "See more",
                    color = Color(0xFFFFF3B0),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable { showFullRecommendation = !showFullRecommendation }
                        .padding(top = 2.dp)
                )
            } else {
                Text(fullText, color = Color(0xFFFFF3B0))
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (!isRescued) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            isHelp = !isHelp
                            val updated = item.copy(status = if (isHelp) "Help" else "Normal")
                            onHelpToggle(updated)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isHelp) Color(0xFF6A994E) else Color(0xFFBC4749)
                        )
                    ) {
                        Text(if (isHelp) "Cancel Help" else "Help", color = Color.White)
                    }

                    Button(
                        onClick = onDelete,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF333333))
                    ) {
                        Text("Delete", color = Color.White)
                    }
                }
            } else {
                Text(
                    "✅ Helped - Posting Disabled",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}
