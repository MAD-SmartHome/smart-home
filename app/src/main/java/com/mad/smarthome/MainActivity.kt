package com.mad.smarthome

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.InsertChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.mad.smarthome.ui.screens.DashboardScreen
import com.mad.smarthome.ui.screens.ReportingScreen
import com.mad.smarthome.ui.theme.SmartHomeTheme
import com.mad.smarthome.ui.viewmodel.HomeViewModel

sealed class Screen(val route: String, val label: String, val icon: ImageVector) {
  object Dashboard : Screen("dashboard", "Dashboard", Icons.Default.Dashboard)
  object Reporting : Screen("reporting", "Reporting", Icons.Default.InsertChart)
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    Log.d("SmartHome", "MainActivity onCreate started")
    
    try {
      if (FirebaseApp.getApps(this).isEmpty()) {
        FirebaseApp.initializeApp(this)
        Log.d("SmartHome", "FirebaseApp initialized manually")
      } else {
        Log.d("SmartHome", "FirebaseApp already initialized automatically")
      }
      FirebaseAuth.getInstance().signInAnonymously()
        .addOnCompleteListener { task ->
          if (task.isSuccessful) {
            Log.d("SmartHome", "Firebase Anonymous Auth: SUCCESS")
          } else {
            Log.e("SmartHome", "Firebase Anonymous Auth: FAILED", task.exception)
          }
        }
    } catch (e: Exception) {
      Log.e("SmartHome", "Firebase Initialization Error", e)
    }

    try {
      enableEdgeToEdge()
      Log.d("SmartHome", "EdgeToEdge enabled")
      setContent {
        Log.d("SmartHome", "setContent started")
        SmartHomeTheme {
          val navController = rememberNavController()
          val homeViewModel: HomeViewModel = viewModel()
          val alerts by homeViewModel.alerts.collectAsState()
          Log.d("SmartHome", "Theme/ViewModel setup done")

          Scaffold(
            modifier = Modifier.fillMaxSize(),
            bottomBar = {
              NavigationBar {
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentDestination = navBackStackEntry?.destination
                val items = listOf(Screen.Dashboard, Screen.Reporting)
                
                items.forEach { screen ->
                  NavigationBarItem(
                    icon = { Icon(screen.icon, contentDescription = null) },
                    label = { Text(screen.label) },
                    selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true,
                    onClick = {
                      navController.navigate(screen.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                          saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                      }
                    }
                  )
                }
              }
            }
          ) { innerPadding ->
            NavHost(
              navController = navController,
              startDestination = Screen.Dashboard.route,
              modifier = Modifier.padding(innerPadding)
            ) {
              composable(Screen.Dashboard.route) { DashboardScreen(homeViewModel) }
              composable(Screen.Reporting.route) { ReportingScreen(homeViewModel) }
            }

            // Safety Alert Dialog
            alerts.firstOrNull()?.let { currentAlert ->
              AlertDialog(
                onDismissRequest = { homeViewModel.dismissAlert(currentAlert) },
                confirmButton = {
                  TextButton(onClick = { homeViewModel.dismissAlert(currentAlert) }) {
                    Text("Acknowledged")
                  }
                },
                title = { Text("Safety Alert") },
                text = { Text(currentAlert) }
              )
            }
          }
        }
      }
    } catch (e: Exception) {
      Log.e("SmartHome", "MainActivity Exception in onCreate/setContent", e)
    }
  }
}
