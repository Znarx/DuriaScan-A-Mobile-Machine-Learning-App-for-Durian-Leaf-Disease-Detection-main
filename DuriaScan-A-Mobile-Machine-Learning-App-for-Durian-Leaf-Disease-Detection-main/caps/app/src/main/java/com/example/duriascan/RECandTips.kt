package com.example.duriascan

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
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
fun RecAndTipsScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember { RecommendationDatabase.getDatabase(context) }
    val dao = db.recommendationDao()
    val firestore = FirebaseFirestore.getInstance()

    val diseases = listOf(
        "Algal spot",
        "Healthy Durian Leaf",
        "Leaf Blight (phytophthora)",
        "Leaf spot",
        "Yellow leaf"
    )

    var expanded by remember { mutableStateOf(false) }
    var selectedDisease by remember { mutableStateOf(diseases[0]) }
    var recommendation by remember { mutableStateOf("") }
    var tips by remember { mutableStateOf("") }

    val fieldShape = RoundedCornerShape(20.dp)
    val buttonGreen = Color(0xFF9CAF8A)

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        "🧠 Recommendations & Tips",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        // ✅ Make the column scrollable
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp)
                .verticalScroll(rememberScrollState()), // <-- enables scrolling
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 🔽 Dropdown
            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = !expanded }
            ) {
                OutlinedTextField(
                    value = selectedDisease,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Select Disease") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth(),
                    shape = fieldShape
                )

                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    diseases.forEach { disease ->
                        DropdownMenuItem(
                            text = { Text(disease) },
                            onClick = {
                                selectedDisease = disease
                                expanded = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = recommendation,
                onValueChange = { recommendation = it },
                label = { Text("Enter Recommendation") },
                modifier = Modifier.fillMaxWidth(),
                shape = fieldShape
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = tips,
                onValueChange = { tips = it },
                label = { Text("Enter Tips") },
                modifier = Modifier.fillMaxWidth(),
                shape = fieldShape
            )

            Spacer(modifier = Modifier.height(20.dp))

            // 💾 Save Button
            Button(
                onClick = {
                    if (recommendation.isNotBlank() && tips.isNotBlank()) {
                        scope.launch {
                            val entity = RecommendationEntity(
                                diseaseName = selectedDisease,
                                recommendation = recommendation,
                                tips = tips
                            )
                            dao.insertRecommendation(entity)
                            firestore.collection("RecAndTips").add(
                                hashMapOf(
                                    "diseaseName" to selectedDisease,
                                    "recommendation" to recommendation,
                                    "tips" to tips
                                )
                            )
                            recommendation = ""
                            tips = ""
                            Toast.makeText(context, "✅ Saved successfully!", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        Toast.makeText(context, "⚠️ Please fill all fields", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = fieldShape,
                colors = ButtonDefaults.buttonColors(containerColor = buttonGreen)
            ) {
                Text("💾 Save Recommendation", style = MaterialTheme.typography.bodyLarge)
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 📋 Navigate to Saved Recommendations
            Button(
                onClick = { navController.navigate("savedRecTips") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = fieldShape,
                colors = ButtonDefaults.buttonColors(containerColor = buttonGreen)
            ) {
                Text("📘 View Saved Recommendations", style = MaterialTheme.typography.bodyLarge)
            }

            Spacer(modifier = Modifier.height(20.dp))

            // ⬅️ Back to Admin
            Button(
                onClick = { navController.popBackStack() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.secondary)
            ) {
                Text("⬅️ Back to Admin")
            }

            Spacer(modifier = Modifier.height(20.dp)) // optional extra padding at bottom
        }
    }
}
