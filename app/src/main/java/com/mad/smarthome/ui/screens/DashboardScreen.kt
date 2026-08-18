package com.mad.smarthome.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Home
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.mad.smarthome.data.model.Device
import com.mad.smarthome.data.model.DeviceStatus
import com.mad.smarthome.data.model.DeviceType
import com.mad.smarthome.ui.components.DeviceControlCard
import com.mad.smarthome.ui.components.FloorPlanCanvas
import com.mad.smarthome.ui.viewmodel.HomeViewModel

@Composable
fun DashboardScreen(viewModel: HomeViewModel) {
  val floors by viewModel.floors.collectAsState()
  val selectedFloorId by viewModel.selectedFloorId.collectAsState()
  val devices by viewModel.filteredDevices.collectAsState(initial = emptyList())

  var showAddFloorDialog by remember { mutableStateOf(false) }
  var showAddDeviceDialog by remember { mutableStateOf(false) }
  var isPlacingDevice by remember { mutableStateOf(false) }
  var fabExpanded by remember { mutableStateOf(false) }
  var pendingPlacement by remember { mutableStateOf<androidx.compose.ui.geometry.Offset?>(null) }
  val scope = rememberCoroutineScope()

  Scaffold(
    floatingActionButton = {
      Column(horizontalAlignment = Alignment.End) {
        AnimatedVisibility(
          visible = fabExpanded,
          enter = fadeIn() + expandVertically(),
          exit = fadeOut() + shrinkVertically()
        ) {
          Column(horizontalAlignment = Alignment.End) {
            ExtendedFloatingActionButton(
              onClick = {
                showAddFloorDialog = true
                fabExpanded = false
              },
              containerColor = MaterialTheme.colorScheme.secondaryContainer,
              icon = { Icon(Icons.Default.Home, contentDescription = null) },
              text = { Text("Add Floor") }
            )
            Spacer(modifier = Modifier.height(8.dp))
            ExtendedFloatingActionButton(
              onClick = {
                isPlacingDevice = true
                fabExpanded = false
              },
              containerColor = MaterialTheme.colorScheme.secondaryContainer,
              icon = { Icon(Icons.Default.Devices, contentDescription = null) },
              text = { Text("Add Device") }
            )
            Spacer(modifier = Modifier.height(16.dp))
          }
        }
        FloatingActionButton(
          onClick = { fabExpanded = !fabExpanded },
          containerColor = if (fabExpanded) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
        ) {
          Icon(if (fabExpanded) Icons.Default.Close else Icons.Default.Add, contentDescription = "Manage")
        }
      }
    }
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .padding(16.dp)
    ) {
      Text(text = "Smart Home Dashboard", style = MaterialTheme.typography.headlineMedium)
      Spacer(modifier = Modifier.height(16.dp))

      // Floor Selector
      if (floors.isNotEmpty()) {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(2.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
            ScrollableTabRow(
              selectedTabIndex = floors.indexOfFirst { it.id == selectedFloorId }.coerceAtLeast(0),
              edgePadding = 0.dp,
              containerColor = Color.Transparent,
              divider = {},
              modifier = Modifier.weight(1f)
            ) {
              floors.forEach { floor ->
                Tab(
                  selected = selectedFloorId == floor.id,
                  onClick = { viewModel.selectFloor(floor.id) },
                  text = { Text(floor.name) }
                )
              }
            }
            IconButton(onClick = { viewModel.removeFloor(selectedFloorId) }) {
              Icon(Icons.Default.Delete, contentDescription = "Delete Floor", tint = MaterialTheme.colorScheme.error)
            }
          }
        }
        Spacer(modifier = Modifier.height(16.dp))
      }

      AnimatedContent(
        targetState = selectedFloorId,
        transitionSpec = {
          (fadeIn() + scaleIn(initialScale = 0.95f)).togetherWith(fadeOut() + scaleOut(targetScale = 0.95f))
        },
        label = "FloorTransition"
      ) { targetFloorId ->
        val currentFloor = floors.find { it.id == targetFloorId }
        
        LazyColumn(
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.fillMaxSize()
        ) {
          item {
            if (isPlacingDevice) {
              Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                  Icon(Icons.Default.Devices, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = "Tap on the map to set device location",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.weight(1f)
                  )
                  IconButton(onClick = { isPlacingDevice = false }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Cancel", modifier = Modifier.size(16.dp))
                  }
                }
              }
            }

            // Interactive Canvas
            FloorPlanCanvas(
              floor = currentFloor,
              devices = devices,
              onDeviceClick = { viewModel.toggleDevice(it) },
              onMapClick = { 
                if (isPlacingDevice) {
                  pendingPlacement = it
                  isPlacingDevice = false
                  showAddDeviceDialog = true 
                }
              },
              modifier = Modifier
                .fillMaxWidth()
                .height(350.dp) // Increased height slightly for better visibility
            )

            Spacer(modifier = Modifier.height(24.dp))
            Text(text = "Quick Controls", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(4.dp))
          }

          items(devices, key = { it.id }) { device ->
            DeviceControlCard(
              device = device,
              onToggle = { viewModel.toggleDevice(device) },
              onStatusChange = { viewModel.setDeviceStatus(device, it) },
              onMultiSwitchUpdate = { name, value -> viewModel.updateMultiSwitch(device, name, value) },
              onMaxDurationUpdate = { viewModel.updateMaxDuration(device, it) },
              onScheduleUpdate = { enabled, on, off -> viewModel.updateSchedule(device, enabled, on, off) },
              onDelete = { viewModel.removeDevice(device.id) }
            )
          }
          
          item {
             Spacer(modifier = Modifier.height(80.dp)) // Extra padding for FAB
          }
        }
      }
    }
  }

  if (showAddFloorDialog) {
    AddFloorDialog(
      onDismiss = { showAddFloorDialog = false },
      onConfirm = { name, localUri ->
        scope.launch {
          val finalPath = if (localUri != null) {
            viewModel.saveImageToCloud(localUri) ?: ""
          } else {
            ""
          }
          if (finalPath.isNotEmpty()) {
            viewModel.addFloor(name, finalPath)
            showAddFloorDialog = false
          }
        }
      }
    )
  }

  if (showAddDeviceDialog) {
    AddDeviceDialog(
      floorId = selectedFloorId,
      initialPlacement = pendingPlacement,
      onDismiss = { 
        showAddDeviceDialog = false
        pendingPlacement = null
      },
      onConfirm = { device ->
        viewModel.addDevice(device)
        showAddDeviceDialog = false
        pendingPlacement = null
      }
    )
  }
}

@Composable
fun AddFloorDialog(onDismiss: () -> Unit, onConfirm: (String, Uri?) -> Unit) {
  var name by remember { mutableStateOf("") }
  var localUri by remember { mutableStateOf<Uri?>(null) }

  val launcher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.GetContent()
  ) { uri: Uri? ->
    localUri = uri
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Add New Floor") },
    text = {
      Column {
        TextField(
          value = name, 
          onValueChange = { name = it }, 
          label = { Text("Floor Name") },
          modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(16.dp))
        
        Text("Floor Plan Image", style = MaterialTheme.typography.labelMedium)
        Spacer(modifier = Modifier.height(8.dp))
        
        if (localUri != null) {
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(8.dp)
            ) {
              Icon(Icons.Default.Home, contentDescription = null)
              Spacer(modifier = Modifier.width(8.dp))
              Text("Image Selected", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
              IconButton(onClick = { localUri = null }) {
                Icon(Icons.Default.Close, contentDescription = "Clear")
              }
            }
          }
        } else {
          Button(
            onClick = { launcher.launch("image/*") },
            modifier = Modifier.fillMaxWidth()
          ) {
            Text("Select Image")
          }
        }
      }
    },
    confirmButton = {
      Button(onClick = { onConfirm(name, localUri) }, enabled = name.isNotBlank() && localUri != null) { 
        Text("Add") 
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    }
  )
}

@Composable
fun AddDeviceDialog(
  floorId: String, 
  initialPlacement: androidx.compose.ui.geometry.Offset?,
  onDismiss: () -> Unit, 
  onConfirm: (Device) -> Unit
) {
  var name by remember { mutableStateOf("") }
  var type by remember { mutableStateOf(DeviceType.LIGHT) }
  var switchCount by remember { mutableIntStateOf(2) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Add New Device") },
    text = {
      Column {
        if (initialPlacement != null) {
          Text("Placing at: ${"%.2f".format(initialPlacement.x)}, ${"%.2f".format(initialPlacement.y)}", style = MaterialTheme.typography.labelSmall)
          Spacer(modifier = Modifier.height(8.dp))
        }
        TextField(value = name, onValueChange = { name = it }, label = { Text("Device Name") })
        Spacer(modifier = Modifier.height(8.dp))
        Text("Device Type:", style = MaterialTheme.typography.labelMedium)
        DeviceType.entries.filter { it != DeviceType.CAMERA }.forEach { deviceType ->
          Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = type == deviceType, onClick = { type = deviceType })
            Text(deviceType.name)
          }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          RadioButton(selected = type == DeviceType.CAMERA, onClick = { type = DeviceType.CAMERA })
          Text(DeviceType.CAMERA.name)
        }

        if (type == DeviceType.MULTI_SWITCH) {
          Spacer(modifier = Modifier.height(16.dp))
          Text("Number of Switches:", style = MaterialTheme.typography.labelMedium)
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            (2..5).forEach { count ->
              Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = switchCount == count, onClick = { switchCount = count })
                Text(count.toString(), style = MaterialTheme.typography.bodySmall)
              }
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val switches = if (type == DeviceType.MULTI_SWITCH) {
            (1..switchCount).associate { "Switch $it" to false }
          } else null

          onConfirm(
            Device(
              name = name,
              type = type,
              floorId = floorId,
              posX = initialPlacement?.x ?: 0.5f,
              posY = initialPlacement?.y ?: 0.5f,
              status = if (type == DeviceType.CAMERA) DeviceStatus.ON else DeviceStatus.OFF,
              switches = switches
            )
          )
        },
        enabled = name.isNotBlank() && floorId.isNotEmpty()
      ) { Text("Add") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    }
  )
}
