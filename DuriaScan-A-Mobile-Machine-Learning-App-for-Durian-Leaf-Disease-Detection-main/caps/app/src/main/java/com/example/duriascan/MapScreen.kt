package com.example.duriascan

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation.NavController
import androidx.core.content.ContextCompat
import com.google.firebase.firestore.FirebaseFirestore
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    navController: NavController,
    fullName: String? = null,
    latitude: Double? = null,
    longitude: Double? = null
) {
    val context = LocalContext.current
    val db = FirebaseFirestore.getInstance()
    var mapView by remember { mutableStateOf<MapView?>(null) }

    Configuration.getInstance().userAgentValue = context.packageName

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Affected Area") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = {
                    MapView(context).apply {
                        setTileSource(TileSourceFactory.MAPNIK)
                        controller.setZoom(10.0)
                        controller.setCenter(GeoPoint(7.1907, 125.4553))
                        setMultiTouchControls(true)
                        mapView = this
                    }
                }
            )
        }
    }

    LaunchedEffect(mapView) {
        if (mapView != null) {
            db.collection("users").get()
                .addOnSuccessListener { users ->
                    for (userDoc in users) {
                        val lat = userDoc.getDouble("latitude") ?: 0.0
                        val lng = userDoc.getDouble("longitude") ?: 0.0
                        val fullNameDoc = userDoc.getString("fullName") ?: "Unknown"

                        userDoc.reference.collection("scans")
                            .get()
                            .addOnSuccessListener { scans ->
                                if (!scans.isEmpty) {
                                    val results = mutableListOf<String>()
                                    for (scan in scans) {
                                        val result = scan.getString("result") ?: "No Result"
                                        val status = scan.getString("status") ?: "Normal"
                                        results.add("🍃 $result ($status)")
                                    }

                                    val latestStatus = scans.documents[0].getString("status") ?: "Normal"
                                    val iconRes = if (latestStatus == "Helped") {
                                        R.drawable.ic_marker_green
                                    } else {
                                        R.drawable.ic_marker_red
                                    }

                                    val marker = Marker(mapView)
                                    marker.position = GeoPoint(lat, lng)
                                    marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                    marker.title = """
                                        👤 $fullNameDoc
                                        ${results.joinToString("\n")}
                                    """.trimIndent()

                                    val markerIcon = ContextCompat.getDrawable(context, iconRes)
                                    marker.icon = markerIcon
                                    mapView?.overlays?.add(marker)
                                    mapView?.invalidate()

                                    // ✅ Auto focus to clicked user
                                    if (fullNameDoc == fullName) {
                                        mapView?.controller?.setZoom(16.0)
                                        mapView?.controller?.animateTo(GeoPoint(lat, lng))
                                    }
                                }
                            }
                    }
                }
        }
    }
}
