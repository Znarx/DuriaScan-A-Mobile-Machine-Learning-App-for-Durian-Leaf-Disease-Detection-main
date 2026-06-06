package com.example.duriascan

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.compose.ui.window.Dialog
import coil.compose.rememberAsyncImagePainter
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await
import java.io.ByteArrayOutputStream

data class UserModel(
    val profilePic: String = "",
    val fullName: String = "",
    val contactNumber: String = "",
    val latestDisease: String = "Healthy",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    var status: String = "",
    var evidencePic: String = ""
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageUsersScreen(navController: NavController) {
    var users by remember { mutableStateOf<List<UserModel>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(true) {
        val db = FirebaseFirestore.getInstance()
        try {
            val snapshot = db.collection("users").get().await()
            val userList = mutableListOf<UserModel>()

            for (doc in snapshot.documents) {
                val profilePic = doc.getString("profilePic") ?: ""
                val fullName = doc.getString("fullName") ?: ""
                val contactNumber = doc.getString("contactNumber") ?: ""
                val lat = doc.getDouble("latitude") ?: 0.0
                val lng = doc.getDouble("longitude") ?: 0.0

                val scansSnapshot = doc.reference
                    .collection("scans")
                    .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                    .limit(1)
                    .get()
                    .await()

                var latestDisease = "Healthy"
                var status = ""
                var evidencePic = ""

                if (scansSnapshot.documents.isNotEmpty()) {
                    val scanDoc = scansSnapshot.documents[0]
                    latestDisease = scanDoc.getString("result") ?: "Unknown"
                    status = scanDoc.getString("status") ?: ""
                    evidencePic = scanDoc.getString("evidencePic") ?: ""
                }

                userList.add(
                    UserModel(
                        profilePic = profilePic,
                        fullName = fullName,
                        contactNumber = contactNumber,
                        latestDisease = latestDisease,
                        latitude = lat,
                        longitude = lng,
                        status = status,
                        evidencePic = evidencePic
                    )
                )
            }

            users = userList.sortedBy { it.fullName.lowercase() }
        } catch (_: Exception) {
        } finally {
            isLoading = false
        }
    }

    val filteredUsers =
        if (searchQuery.isEmpty()) users
        else users.filter { it.fullName.contains(searchQuery, true) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("👥 Manage Users") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search by name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Spacer(Modifier.height(14.dp))

            when {
                isLoading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    CircularProgressIndicator()
                }

                filteredUsers.isEmpty() -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Text("No users found")
                }

                else -> LazyColumn {
                    items(filteredUsers) { user ->
                        UserItemCard(user, navController) {
                            users = users.filter { it.fullName != user.fullName }
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun UserItemCard(user: UserModel, navController: NavController, onUpdate: (UserModel) -> Unit) {
    val context = LocalContext.current
    val isDiseased = !user.latestDisease.equals("Healthy", true)

    val cardColor = when {
        user.status.equals("Helped", true) -> Color(0xFFADD8E6)
        !isDiseased -> Color(0xFFD0F0C0)
        else -> Color(0xFFFFC0C0)
    }

    var showCamera by remember { mutableStateOf(false) }
    var showFullImage by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val cameraPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) showCamera = true
            else Toast.makeText(context, "Camera permission required", Toast.LENGTH_SHORT).show()
        }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        elevation = CardDefaults.cardElevation(4.dp)
    ) {
        Column(Modifier.padding(16.dp)) {

            // 🗑️ DELETE ICON (ONLY IF DISEASED AND NOT HELPED)
            if (isDiseased && !user.status.equals("Helped", true)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Delete User",
                        tint = Color.Red,
                        modifier = Modifier
                            .size(28.dp)
                            .clickable { showDeleteDialog = true }
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {

                if (user.profilePic.isNotEmpty()) {
                    Image(
                        painter = rememberAsyncImagePainter(user.profilePic),
                        contentDescription = "Profile",
                        modifier = Modifier.size(50.dp)
                    )
                }

                Spacer(Modifier.width(16.dp))

                Column {
                    Text(user.fullName, style = MaterialTheme.typography.titleMedium)
                    Text("📞 ${user.contactNumber}")
                    Text("🌿 ${user.latestDisease}")
                }

                if (user.evidencePic.isNotEmpty()) {
                    Spacer(Modifier.width(12.dp))
                    Image(
                        painter = rememberAsyncImagePainter(user.evidencePic),
                        contentDescription = "Evidence",
                        modifier = Modifier
                            .size(70.dp)
                            .clickable { showFullImage = true }
                    )
                }
            }

            if (isDiseased) {
                Spacer(Modifier.height(12.dp))

                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {

                    Button(
                        onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor =
                                if (user.status.equals("Helped", true))
                                    Color(0xFF1976D2)
                                else Color(0xFF4CAF50)
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (user.status.equals("Helped", true)) "✅ Helped" else "🆘 Helped")
                    }

                    Spacer(Modifier.width(8.dp))

                    Button(
                        onClick = {
                            navController.navigate(
                                "mapScreen/${user.fullName}/${user.latitude}/${user.longitude}"
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB45050)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("📍 View Map")
                    }
                }

                if (showCamera) {
                    CaptureEvidence(
                        user,
                        onPhotoCaptured = { photoUrl ->
                            val db = FirebaseFirestore.getInstance()
                            db.collection("users")
                                .whereEqualTo("fullName", user.fullName)
                                .get()
                                .addOnSuccessListener { docs ->
                                    for (doc in docs) {
                                        doc.reference.collection("scans")
                                            .orderBy(
                                                "timestamp",
                                                com.google.firebase.firestore.Query.Direction.DESCENDING
                                            )
                                            .limit(1)
                                            .get()
                                            .addOnSuccessListener { scans ->
                                                if (scans.documents.isNotEmpty()) {
                                                    scans.documents[0].reference.update(
                                                        mapOf(
                                                            "status" to "Helped",
                                                            "evidencePic" to photoUrl
                                                        )
                                                    )
                                                }
                                            }
                                    }
                                }
                            onUpdate(user)
                        },
                        onClose = { showCamera = false }
                    )
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete User?") },
            text = { Text("Are you sure you want to delete this user?\nThis action cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    val db = FirebaseFirestore.getInstance()
                    db.collection("users")
                        .whereEqualTo("fullName", user.fullName)
                        .get()
                        .addOnSuccessListener { docs ->
                            for (doc in docs) doc.reference.delete()
                            Toast.makeText(context, "User deleted", Toast.LENGTH_SHORT).show()
                            onUpdate(user)
                        }
                }) { Text("YES") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("NO") }
            }
        )
    }

    if (showFullImage) {
        Dialog(onDismissRequest = { showFullImage = false }) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clickable { showFullImage = false }
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = rememberAsyncImagePainter(user.evidencePic),
                    contentDescription = "Fullscreen Evidence",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            }
        }
    }
}

@Composable
fun CaptureEvidence(
    user: UserModel,
    onPhotoCaptured: (String) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val storage = FirebaseStorage.getInstance("gs://duriascan-caps-92ebf.firebasestorage.app")

    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
            if (bitmap == null) return@rememberLauncherForActivityResult onClose()

            val storageRef =
                storage.reference.child("evidence/${user.fullName}_${System.currentTimeMillis()}.jpg")

            val baos = ByteArrayOutputStream()
            bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, baos)

            storageRef.putBytes(baos.toByteArray()).addOnSuccessListener {
                storageRef.downloadUrl.addOnSuccessListener { uri ->
                    onPhotoCaptured(uri.toString())
                    onClose()
                }
            }.addOnFailureListener {
                Toast.makeText(context, "Upload failed", Toast.LENGTH_SHORT).show()
                onClose()
            }
        }

    LaunchedEffect(Unit) { launcher.launch(null) }
}
