package com.mad.smarthome.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mad.smarthome.data.model.Device
import com.mad.smarthome.data.model.DeviceStatus
import com.mad.smarthome.data.model.DeviceType
import kotlinx.coroutines.delay

@Composable
fun DeviceControlCard(
  device: Device,
  onToggle: () -> Unit,
  onStatusChange: (DeviceStatus) -> Unit,
  onMultiSwitchUpdate: (String, Boolean) -> Unit,
  onMaxDurationUpdate: (Int) -> Unit,
  onScheduleUpdate: (Boolean, String, String) -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    elevation = CardDefaults.cardElevation(4.dp)
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = getIconForType(device.type),
          contentDescription = null,
          tint = if (device.status == DeviceStatus.ON) MaterialTheme.colorScheme.primary else Color.Gray
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(text = device.name, style = MaterialTheme.typography.titleMedium)
          Text(
            text = device.status.name,
            style = MaterialTheme.typography.bodySmall,
            color = if (device.status == DeviceStatus.ON) Color.Green else Color.Gray
          )
        }
        if (device.type != DeviceType.CAMERA) {
          Switch(
            checked = device.status == DeviceStatus.ON,
            onCheckedChange = { onToggle() },
            enabled = device.status != DeviceStatus.DISCONNECTED && device.status != DeviceStatus.ERROR
          )
        }
        IconButton(onClick = onDelete) {
          Icon(
            imageVector = Icons.Default.Delete,
            contentDescription = "Delete Device",
            tint = MaterialTheme.colorScheme.error
          )
        }
      }

      // Specialized sections
      when (device.type) {
        DeviceType.MULTI_SWITCH -> {
          MultiSwitchSection(device, onMultiSwitchUpdate)
        }
        DeviceType.LIGHT -> {
          LightScheduleSection(device, onScheduleUpdate)
        }
        DeviceType.CAMERA -> {
          CameraPreviewSection(device)
        }
        DeviceType.OUTLET -> {
          OutletPowerSection(device)
        }
      }

      // Universal Auto-Off Timer for all devices except Camera (usually always on)
      if (device.type != DeviceType.CAMERA) {
        AutoOffTimerSection(device, onMaxDurationUpdate)
      }
    }
  }
}

@Composable
fun OutletPowerSection(device: Device) {
  if (device.status == DeviceStatus.ON) {
    val basePower = remember(device.id) {
        when {
            device.name.contains("AC", true) -> 1200
            device.name.contains("Coffee", true) -> 800
            else -> 60
        }
    }
    
    var fluctuation by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while(true) {
            fluctuation = (Math.random() * 10 - 5).toFloat() // Subtle realistic fluctuation
            delay(1500)
        }
    }

    Spacer(modifier = Modifier.height(8.dp))
    Surface(
      color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
      shape = MaterialTheme.shapes.small,
      modifier = Modifier.fillMaxWidth()
    ) {
      Row(
        modifier = Modifier.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Icon(Icons.Default.FlashOn, contentDescription = null, tint = Color.Yellow, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Column {
          Text("Continuous Power Supply Active", style = MaterialTheme.typography.labelSmall)
          Text(
            text = "Current Load: ${"%.1f".format(basePower + fluctuation)} W",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
          )
        }
      }
    }
  }
}

@Composable
fun MultiSwitchSection(device: Device, onUpdate: (String, Boolean) -> Unit) {
  val switches = device.switches ?: emptyMap()
  Spacer(modifier = Modifier.height(8.dp))
  Text(text = "Unit Switches", style = MaterialTheme.typography.labelMedium)
  Spacer(modifier = Modifier.height(4.dp))
  
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    switches.entries.sortedBy { it.key }.chunked(2).forEach { rowItems ->
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        rowItems.forEach { (name, value) ->
          Row(
            verticalAlignment = Alignment.CenterVertically, 
            modifier = Modifier
              .weight(1f)
              .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.extraSmall)
              .padding(start = 8.dp, end = 2.dp)
          ) {
            Text(
              text = name, 
              style = MaterialTheme.typography.labelSmall, 
              modifier = Modifier.weight(1f),
              maxLines = 1
            )
            Switch(
              checked = value, 
              onCheckedChange = { onUpdate(name, it) },
              modifier = Modifier.scale(0.7f)
            )
          }
        }
        if (rowItems.size == 1) {
          Spacer(modifier = Modifier.weight(1f))
        }
      }
    }
  }
}

@Composable
fun AutoOffTimerSection(device: Device, onUpdate: (Int) -> Unit) {
  var textValue by remember(device.id) { 
    mutableStateOf(if ((device.maxOnDuration ?: 0) > 0) device.maxOnDuration.toString() else "") 
  }

  Spacer(modifier = Modifier.height(8.dp))
  Text(text = "Auto-Off Timer", style = MaterialTheme.typography.labelMedium)
  Spacer(modifier = Modifier.height(4.dp))
  
  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
    OutlinedTextField(
      value = textValue,
      onValueChange = { newValue ->
        if (newValue.isEmpty() || newValue.all { it.isDigit() }) {
          textValue = newValue
          val minutes = newValue.toIntOrNull() ?: 0
          onUpdate(minutes)
        }
      },
      label = { Text("Minutes", style = MaterialTheme.typography.labelSmall) },
      modifier = Modifier.weight(1f).height(56.dp),
      singleLine = true,
      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
      textStyle = MaterialTheme.typography.bodyMedium
    )
    
    Spacer(modifier = Modifier.width(12.dp))
    
    Column(horizontalAlignment = Alignment.End) {
      Text(
        text = if ((device.maxOnDuration ?: 0) > 0) "Status: ACTIVE" else "Status: OFF",
        style = MaterialTheme.typography.labelSmall,
        color = if ((device.maxOnDuration ?: 0) > 0) Color.Green else Color.Gray,
        fontWeight = FontWeight.Bold
      )
      if (textValue.isNotEmpty() && textValue != "0") {
        TextButton(onClick = { 
          textValue = ""
          onUpdate(0)
        }) {
          Text("Clear", fontSize = 10.sp)
        }
      }
    }
  }

  if (device.status == DeviceStatus.ON && (device.maxOnDuration ?: 0) > 0) {
    var currentTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
    
    LaunchedEffect(device.status, device.lastTurnedOn) {
      while (device.status == DeviceStatus.ON) {
        currentTime = System.currentTimeMillis()
        delay(1000)
      }
    }

    val elapsedMs = currentTime - (device.lastTurnedOn ?: currentTime)
    val totalMs = (device.maxOnDuration ?: 0).toLong() * 60 * 1000
    val remainingMs = totalMs - elapsedMs
    val remainingSec = (remainingMs / 1000).coerceAtLeast(0)
    
    LinearProgressIndicator(
      progress = { (remainingMs.toFloat() / totalMs).coerceIn(0f, 1f) },
      modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
      color = if (remainingSec < 30) Color.Red else MaterialTheme.colorScheme.primary
    )
    Text(
      text = "Turning off in ${remainingSec / 60}m ${remainingSec % 60}s",
      style = MaterialTheme.typography.labelSmall,
      color = if (remainingSec < 30) Color.Red else Color.Unspecified
    )
  }
}

@Composable
fun LightScheduleSection(device: Device, onUpdate: (Boolean, String, String) -> Unit) {
  Spacer(modifier = Modifier.height(8.dp))
  Row(verticalAlignment = Alignment.CenterVertically) {
    Text(text = "Schedule Enabled", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
    Checkbox(checked = device.scheduleEnabled, onCheckedChange = { onUpdate(it, device.onTime, device.offTime) })
  }
  if (device.scheduleEnabled) {
    Row {
      Text(text = "ON: ${device.onTime}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
      Text(text = "OFF: ${device.offTime}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
    }
  }
}

@Composable
fun CameraPreviewSection(device: Device) {
  val feedUrls = remember(device.feed) { device.feed?.values?.toList() ?: emptyList() }
  var currentImageIndex by remember { mutableIntStateOf(0) }
  var hasError by remember { mutableStateOf(false) }

  if (feedUrls.isNotEmpty()) {
    LaunchedEffect(feedUrls) {
      while (true) {
        delay(5000)
        currentImageIndex = (currentImageIndex + 1) % feedUrls.size
      }
    }
  }

  Spacer(modifier = Modifier.height(8.dp))
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .height(180.dp)
      .background(Color.Black, MaterialTheme.shapes.small),
    contentAlignment = Alignment.Center
  ) {
    if (device.status == DeviceStatus.ON && feedUrls.isNotEmpty()) {
      val modelString = feedUrls.getOrNull(currentImageIndex) ?: ""
      
      val imageModel = remember(modelString) {
        if (modelString.startsWith("data:image")) {
          try {
            val base64Data = modelString.substringAfter(",")
            android.util.Base64.decode(base64Data, android.util.Base64.DEFAULT)
          } catch (e: Exception) {
            modelString
          }
        } else {
          modelString
        }
      }

      coil.compose.AsyncImage(
        model = imageModel,
        contentDescription = "Camera Feed",
        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
        onState = { state ->
          hasError = state is coil.compose.AsyncImagePainter.State.Error
        }
      )

      if (hasError) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(Icons.Default.Error, contentDescription = null, tint = Color.Red)
          Text(
            text = "Error with feed",
            color = Color.Red,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold
          )
        }
      }
    } else {
      val placeholderIcon = when (device.status) {
        DeviceStatus.OFF -> Icons.Default.VideocamOff
        DeviceStatus.ERROR -> Icons.Default.Error
        DeviceStatus.DISCONNECTED -> Icons.Default.WifiOff
        else -> Icons.Default.VideocamOff
      }
      val statusText = when (device.status) {
        DeviceStatus.OFF -> "Camera Powered OFF"
        DeviceStatus.ERROR -> "Hardware Error Detected"
        DeviceStatus.DISCONNECTED -> "Loss of Link"
        else -> "No Feed Data"
      }

      Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(Color.DarkGray)
      }
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(placeholderIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(48.dp))
        Spacer(modifier = Modifier.height(8.dp))
        Text(statusText, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall)
      }
    }

    Text(
      text = if (device.status == DeviceStatus.ON && feedUrls.isNotEmpty()) "LIVE FEED: ${device.name}" else "SYSTEM IDLE",
      color = Color.White.copy(alpha = 0.7f),
      style = MaterialTheme.typography.labelSmall,
      modifier = Modifier
        .align(Alignment.BottomStart)
        .padding(8.dp)
        .background(Color.Black.copy(alpha = 0.4f), MaterialTheme.shapes.extraSmall)
        .padding(horizontal = 4.dp)
    )
  }
}

fun getIconForType(type: DeviceType): ImageVector {
  return when (type) {
    DeviceType.OUTLET -> Icons.Default.Power
    DeviceType.MULTI_SWITCH -> Icons.Default.SettingsInputComponent
    DeviceType.CAMERA -> Icons.Default.Security
    DeviceType.LIGHT -> Icons.Default.Lightbulb
  }
}
