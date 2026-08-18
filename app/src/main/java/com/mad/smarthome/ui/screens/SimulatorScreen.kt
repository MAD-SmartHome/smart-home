package com.mad.smarthome.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.mad.smarthome.data.model.Device
import com.mad.smarthome.data.model.DeviceStatus
import com.mad.smarthome.ui.components.getIconForType
import com.mad.smarthome.ui.viewmodel.HomeViewModel

@Composable
fun SimulatorScreen(viewModel: HomeViewModel) {
  val devices by viewModel.devices.collectAsState()

  Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
    Text(text = "Hardware Simulator", style = MaterialTheme.typography.headlineMedium)
    Text(
      text = "Simulating physical appliance states and hardware faults.",
      style = MaterialTheme.typography.bodySmall
    )
    Spacer(modifier = Modifier.height(16.dp))

    LazyVerticalGrid(
      columns = GridCells.Fixed(2),
      verticalArrangement = Arrangement.spacedBy(8.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.weight(1f)
    ) {
      items(devices) { device ->
        HardwareDeviceCard(device, onInjectFault = { status ->
          viewModel.setDeviceStatus(device, status)
        })
      }
    }
  }
}

@Composable
fun HardwareDeviceCard(device: Device, onInjectFault: (DeviceStatus) -> Unit) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(
      containerColor = if (device.status == DeviceStatus.ON) 
        MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
    )
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(getIconForType(device.type), contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = device.name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
      }
      
      Spacer(modifier = Modifier.height(8.dp))
      
      // Virtual LED
      Box(
        modifier = Modifier
          .size(16.dp)
          .background(
            when(device.status) {
              DeviceStatus.ON -> Color.Green
              DeviceStatus.OFF -> Color.DarkGray
              DeviceStatus.ERROR -> Color.Red
              DeviceStatus.DISCONNECTED -> Color.Yellow
            },
            shape = MaterialTheme.shapes.extraSmall
          )
      )
      
      Spacer(modifier = Modifier.height(12.dp))
      Text(text = "Fault Injection", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        IconButton(onClick = { onInjectFault(DeviceStatus.ERROR) }) {
          Icon(Icons.Default.BugReport, contentDescription = "Error", tint = Color.Red, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = { onInjectFault(DeviceStatus.DISCONNECTED) }) {
          Icon(Icons.Default.WifiOff, contentDescription = "Disconnect", tint = Color.Gray, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = { onInjectFault(DeviceStatus.OFF) }) {
          Icon(Icons.Default.FlashOn, contentDescription = "Reset", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
      }
    }
  }
}
