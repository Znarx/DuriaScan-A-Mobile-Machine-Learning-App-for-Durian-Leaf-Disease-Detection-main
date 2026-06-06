package com.example.duriascan

import android.content.SharedPreferences
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController

@Composable
fun GetStartedScreen(navController: NavController, sharedPref: SharedPreferences) {
    Box(
        modifier = Modifier
            .fillMaxSize()
    ) {
        // 🔹 Fullscreen Background Image (fill to bounds)
        Image(
            painter = painterResource(id = R.drawable.image),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds
        )

        // 🔹 Button sa pinakababa
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(
                onClick = {
                    // Save state para next launch ay dashboard na agad
                    with(sharedPref.edit()) {
                        putBoolean("isFirstLaunch", false)
                        apply()
                    }
                    // Navigate to dashboard at alisin ang GetStarted sa back stack
                    navController.navigate("dashboard") {
                        popUpTo("getStarted") { inclusive = true }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = MaterialTheme.shapes.large,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFA2B38B), // ✅ Custom green color
                    contentColor = Color.White          // ✅ White text para readable
                )
            ) {
                Text("Get Started", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
