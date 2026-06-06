package com.example.duriascan

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedRecAndTipsScreen(navController: NavController) {
    val context = LocalContext.current
    val firestore = FirebaseFirestore.getInstance()
    val db = RecommendationDatabase.getDatabase(context)
    val dao = db.recommendationDao()
    val scope = rememberCoroutineScope()

    var localList by remember { mutableStateOf(listOf<RecommendationEntity>()) }
    var showDialog by remember { mutableStateOf(false) }
    var selectedItem by remember { mutableStateOf<RecommendationEntity?>(null) }
    var isEditing by remember { mutableStateOf(false) }
    var editedRecommendation by remember { mutableStateOf("") }
    var editedTips by remember { mutableStateOf("") }

    val lightGreen = Color(0xFFEAEEC1)
    val buttonGreen = Color(0xFF9CAF8A)
    val fieldShape = RoundedCornerShape(20.dp)

    // Load data from Firebase → sync with RoomDB
    LaunchedEffect(Unit) {
        firestore.collection("RecAndTips").get().addOnSuccessListener { docs ->
            val remoteList = docs.mapNotNull { doc ->
                val diseaseName = doc.getString("diseaseName") ?: return@mapNotNull null
                val recommendation = doc.getString("recommendation") ?: ""
                val tips = doc.getString("tips") ?: ""
                RecommendationEntity(0, diseaseName, recommendation, tips)
            }
            scope.launch {
                dao.clearAll()
                dao.insertAll(remoteList)
                localList = dao.getAllStatic()
            }
        }
    }

    Scaffold(containerColor = Color.White) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "SAVED RECOMMENDATION",
                fontWeight = FontWeight.SemiBold,
                color = Color.Black
            )
            Spacer(modifier = Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                items(localList) { item ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .clickable {
                                selectedItem = item
                                editedRecommendation = item.recommendation
                                editedTips = item.tips
                                isEditing = false
                                showDialog = true
                            },
                        colors = CardDefaults.cardColors(containerColor = lightGreen),
                        shape = fieldShape
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                item.diseaseName.uppercase(),
                                fontWeight = FontWeight.Bold,
                                color = Color.Black
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Tap to view, edit, or delete...",
                                fontWeight = FontWeight.Light,
                                color = Color.DarkGray
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = { navController.popBackStack() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(45.dp),
                colors = ButtonDefaults.buttonColors(containerColor = buttonGreen),
                shape = fieldShape
            ) {
                Text("BACK TO ADMIN", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        }

        // Dialog
        if (showDialog && selectedItem != null) {
            val scrollState = rememberScrollState()

            AlertDialog(
                onDismissRequest = { showDialog = false },
                title = {
                    Text(
                        selectedItem!!.diseaseName.uppercase(),
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 400.dp)
                            .verticalScroll(scrollState)
                    ) {
                        Text("RECOMMENDATION:", fontWeight = FontWeight.SemiBold, color = Color.Black)
                        if (isEditing) {
                            TextField(
                                value = editedRecommendation,
                                onValueChange = { editedRecommendation = it },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Text(selectedItem!!.recommendation, color = Color.DarkGray)
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text("TIPS:", fontWeight = FontWeight.SemiBold, color = Color.Black)
                        if (isEditing) {
                            TextField(
                                value = editedTips,
                                onValueChange = { editedTips = it },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Text(selectedItem!!.tips, color = Color.DarkGray)
                        }
                    }
                },
                confirmButton = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // DELETE
                        TextButton(onClick = {
                            showDialog = false
                            selectedItem?.let { item ->
                                scope.launch {
                                    try {
                                        firestore.collection("RecAndTips")
                                            .whereEqualTo("diseaseName", item.diseaseName)
                                            .get().addOnSuccessListener { snapshot ->
                                                for (doc in snapshot.documents) {
                                                    firestore.collection("RecAndTips").document(doc.id).delete()
                                                }
                                            }
                                        dao.deleteRecommendation(item)
                                        localList = dao.getAllStatic()
                                        Toast.makeText(context, "Deleted successfully", Toast.LENGTH_SHORT).show()
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Error deleting: ${e.message}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        }) { Text("DELETE", color = Color.Red, fontWeight = FontWeight.Bold) }

                        // EDIT / UPDATE
                        if (!isEditing) {
                            TextButton(onClick = { isEditing = true }) {
                                Text("EDIT", color = Color.Blue, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            TextButton(onClick = {
                                selectedItem?.let { item ->
                                    scope.launch {
                                        try {
                                            val updatedItem = item.copy(
                                                recommendation = editedRecommendation,
                                                tips = editedTips
                                            )
                                            firestore.collection("RecAndTips")
                                                .whereEqualTo("diseaseName", item.diseaseName)
                                                .get().addOnSuccessListener { snapshot ->
                                                    for (doc in snapshot.documents) {
                                                        firestore.collection("RecAndTips").document(doc.id)
                                                            .update(
                                                                mapOf(
                                                                    "recommendation" to editedRecommendation,
                                                                    "tips" to editedTips
                                                                )
                                                            )
                                                    }
                                                }
                                            dao.updateRecommendation(updatedItem)
                                            localList = dao.getAllStatic()
                                            selectedItem = updatedItem
                                            isEditing = false
                                            Toast.makeText(context, "Updated successfully", Toast.LENGTH_SHORT).show()
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "Error updating: ${e.message}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            }) { Text("UPDATE", color = Color.Green, fontWeight = FontWeight.Bold) }
                        }

                        // CLOSE
                        TextButton(onClick = { showDialog = false }) { Text("CLOSE", color = Color.Black) }
                    }
                },
                containerColor = Color.White,
                shape = fieldShape
            )
        }
    }
}
