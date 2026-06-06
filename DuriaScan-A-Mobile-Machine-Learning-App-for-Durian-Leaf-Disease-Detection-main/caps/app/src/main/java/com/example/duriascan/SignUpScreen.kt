package com.example.duriascan

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.IntentSender
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import androidx.compose.ui.res.painterResource // 👈 para sa drawable mo

fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun SignUpScreen(navController: NavController) {
    val context = LocalContext.current
    val activity = context.findActivity()

    var fullName by remember { mutableStateOf("") }
    var contactNumber by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) } // 👈 toggle state

    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (!granted) {
                Toast.makeText(context, "⚠️ Location permission is required", Toast.LENGTH_LONG).show()
            }
        }
    )

    val resolutionForResult = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) {
            Toast.makeText(context, "⚠️ GPS must be enabled", Toast.LENGTH_LONG).show()
        }
    }

    fun checkGPS() {
        val locationRequest = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY, 1000
        ).build()

        val builder = LocationSettingsRequest.Builder()
            .addLocationRequest(locationRequest)
            .setAlwaysShow(true)

        val client = LocationServices.getSettingsClient(context)
        val task = client.checkLocationSettings(builder.build())

        task.addOnFailureListener { e ->
            if (e is ResolvableApiException && activity != null) {
                try {
                    resolutionForResult.launch(
                        IntentSenderRequest.Builder(e.resolution).build()
                    )
                } catch (_: IntentSender.SendIntentException) { }
            }
        }
    }

    LaunchedEffect(Unit) {
        locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        checkGPS()
    }

    // --- DESIGN PART ---
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF8FA31E), Color(0xFF8FA31E))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 60.dp)
                .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                .background(Color.White)
                .padding(24.dp),
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Create your account", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("Join us and start your journey today", color = Color.Gray, fontSize = 14.sp)
            Spacer(Modifier.height(20.dp))

            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text("Full Name") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = contactNumber,
                onValueChange = { contactNumber = it },
                label = { Text("Contact Number") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))

            // 👇 Password Field with Show/Hide
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            painter = painterResource(
                                id = if (passwordVisible)
                                    R.drawable.visibility_on
                                else
                                    R.drawable.visibility_off
                            ),
                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                            tint = Color.Gray
                        )
                    }
                }
            )

            Spacer(Modifier.height(20.dp))

            Button(
                onClick = {
                    if (email.isNotEmpty() && password.isNotEmpty()) {
                        auth.createUserWithEmailAndPassword(email, password)
                            .addOnCompleteListener { task ->
                                if (task.isSuccessful) {
                                    val uid = auth.currentUser?.uid ?: return@addOnCompleteListener
                                    if (ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.ACCESS_FINE_LOCATION
                                        ) == PackageManager.PERMISSION_GRANTED
                                    ) {
                                        val locationRequest = LocationRequest.Builder(
                                            Priority.PRIORITY_HIGH_ACCURACY, 1000
                                        ).setMaxUpdates(1).build()
                                        fusedLocationClient.requestLocationUpdates(
                                            locationRequest,
                                            object : LocationCallback() {
                                                override fun onLocationResult(result: LocationResult) {
                                                    val location = result.lastLocation
                                                    if (location != null) {
                                                        val userData = hashMapOf(
                                                            "fullName" to fullName,
                                                            "contactNumber" to contactNumber,
                                                            "email" to email,
                                                            "latitude" to location.latitude,
                                                            "longitude" to location.longitude
                                                        )
                                                        if (email.endsWith("@admin.com")) {
                                                            db.collection("admin").document(uid).set(userData)
                                                                .addOnSuccessListener {
                                                                    Toast.makeText(context, "🎉 Admin Account Created!", Toast.LENGTH_SHORT).show()
                                                                    navController.navigate("admin") {
                                                                        popUpTo("signup") { inclusive = true }
                                                                    }
                                                                }
                                                        } else {
                                                            db.collection("users").document(uid).set(userData)
                                                                .addOnSuccessListener {
                                                                    Toast.makeText(context, "🎉 User Account Created!", Toast.LENGTH_SHORT).show()
                                                                    navController.navigate("dashboard") {
                                                                        popUpTo("signup") { inclusive = true }
                                                                    }
                                                                }
                                                        }
                                                        fusedLocationClient.removeLocationUpdates(this)
                                                    }
                                                }
                                            },
                                            context.mainLooper
                                        )
                                    }
                                }
                            }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF556B2F),
                    contentColor = Color.White
                )
            ) {
                Text("Sign Up", fontSize = 18.sp)
            }

            Spacer(Modifier.height(10.dp))

            TextButton(onClick = { navController.popBackStack() }) {
                Text("Already have an account? Sign In")
            }
        }
    }
}
