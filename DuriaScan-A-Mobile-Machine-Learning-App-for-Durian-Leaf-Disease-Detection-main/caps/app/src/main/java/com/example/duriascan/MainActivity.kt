package com.example.duriascan

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.google.firebase.auth.FirebaseAuth
import androidx.navigation.NavType
import androidx.navigation.navArgument

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sharedPref = getSharedPreferences("DuriaScanPrefs", Context.MODE_PRIVATE)
        val isFirstLaunch = sharedPref.getBoolean("isFirstLaunch", true)

        setContent {
            val navController = rememberNavController()
            val currentUser = FirebaseAuth.getInstance().currentUser
            val email = currentUser?.email ?: ""

            MaterialTheme {
                NavHost(
                    navController = navController,
                    startDestination = when {
                        isFirstLaunch -> "getStarted"
                        email.endsWith("@admin.com") -> "admin"
                        else -> "dashboard"
                    }
                ) {
                    composable("getStarted") { GetStartedScreen(navController, sharedPref) }
                    composable("dashboard") { DashboardScreen(navController) }
                    composable("scanLeaf") { LeafScanScreen () }
                    composable("historyScreen") { ScanHistoryScreen(navController) }
                    composable("mapScreen") { MapScreen(navController) }
                    composable("profile") { ProfileScreen(navController) }
                    composable("signin") { SignInScreen(navController) }
                    composable("signup") { SignUpScreen(navController) }
                    composable("admin") { AdminScreen(navController) }
                    composable("manageUsers") { ManageUsersScreen(navController) }
                    composable("manageTips") { RecAndTipsScreen(navController) }
                    composable("savedRecTips") { SavedRecAndTipsScreen(navController) }


                    // ✅ Inserted route for auto-zoom map
                    composable(
                        "mapScreen/{fullName}/{latitude}/{longitude}",
                        arguments = listOf(
                            navArgument("fullName") { type = NavType.StringType },
                            navArgument("latitude") { type = NavType.FloatType },
                            navArgument("longitude") { type = NavType.FloatType }
                        )
                    ) { backStackEntry ->
                        val fullName = backStackEntry.arguments?.getString("fullName")
                        val lat = backStackEntry.arguments?.getFloat("latitude")?.toDouble()
                        val lng = backStackEntry.arguments?.getFloat("longitude")?.toDouble()
                        MapScreen(navController, fullName, lat, lng)
                    }
                }
            }
        }
    }
}
