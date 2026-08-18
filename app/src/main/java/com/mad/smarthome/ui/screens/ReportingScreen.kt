package com.mad.smarthome.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.mad.smarthome.data.model.UsageLog
import com.mad.smarthome.ui.viewmodel.HomeViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ReportingScreen(viewModel: HomeViewModel) {
  val allLogs by viewModel.logs.collectAsState()
  val devices by viewModel.devices.collectAsState()
  
  val logs = remember(allLogs, devices) {
    allLogs.filter { log -> devices.any { it.id == log.deviceId } }
  }

  Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        text = "Device Usage Reporting", 
        style = MaterialTheme.typography.headlineMedium,
        modifier = Modifier.weight(1f)
      )
      if (logs.isNotEmpty()) {
        TextButton(onClick = { viewModel.clearLogs() }) {
          Text("Clear Logs", color = MaterialTheme.colorScheme.error)
        }
      }
    }
    Spacer(modifier = Modifier.height(16.dp))

    if (logs.isEmpty()) {
      Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
        Text(text = "No usage logs available yet.")
      }
    } else {
      // Consumption Summary Card
      val totalPower = logs.sumOf { it.estimatedPowerWh }
      val mostUsedDevice = logs.groupBy { it.deviceName }
        .mapValues { (_, v) -> v.sumOf { it.estimatedPowerWh } }
        .maxByOrNull { it.value }?.key ?: "N/A"
      
      Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
      ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Total Consumption", style = MaterialTheme.typography.labelMedium)
            Text("${"%.2f".format(totalPower)} Wh", style = MaterialTheme.typography.headlineSmall)
          }
          Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Text("Most Active", style = MaterialTheme.typography.labelMedium)
            Text(mostUsedDevice, style = MaterialTheme.typography.bodyLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
          }
        }
      }

      // Simple Usage Chart
      UsageBarChart(logs, modifier = Modifier.fillMaxWidth().height(200.dp))
      
      Spacer(modifier = Modifier.height(24.dp))
      Text(text = "Recent Activities", style = MaterialTheme.typography.titleMedium)
      Spacer(modifier = Modifier.height(8.dp))
      
      LazyColumn(modifier = Modifier.weight(1f)) {
        items(logs) { log ->
          LogItem(log)
          HorizontalDivider()
        }
      }
    }
  }
}

@Composable
fun UsageBarChart(logs: List<UsageLog>, modifier: Modifier = Modifier) {
  // Aggregate power by device (Top 5)
  val devicePower = logs.groupBy { it.deviceName }
    .mapValues { (_, entries) -> entries.sumOf { it.estimatedPowerWh } }
    .toList()
    .sortedByDescending { it.second }
    .take(5)

  if (devicePower.isEmpty()) return

  val maxPower = devicePower.maxOf { it.second }.toFloat().coerceAtLeast(1f)
  val primaryColor = MaterialTheme.colorScheme.primary

  Card(modifier = modifier, elevation = CardDefaults.cardElevation(2.dp)) {
    Column(modifier = Modifier.padding(16.dp)) {
      Text(text = "Estimated Power Consumption (Wh)", style = MaterialTheme.typography.labelSmall)
      Spacer(modifier = Modifier.height(16.dp))
      Canvas(modifier = Modifier.fillMaxSize()) {
        val barWidth = size.width / (devicePower.size * 2 - 1).coerceAtLeast(1)
        devicePower.forEachIndexed { index, (name, power) ->
          val barHeight = (power.toFloat() / maxPower) * size.height
          drawRect(
            color = primaryColor,
            topLeft = Offset(index * barWidth * 2, size.height - barHeight),
            size = Size(barWidth, barHeight)
          )
        }
      }
    }
  }
}

@Composable
fun LogItem(log: UsageLog) {
  val formatter = DateTimeFormatter.ofPattern("MMM dd, HH:mm")
    .withZone(ZoneId.systemDefault())
  val timeStr = formatter.format(Instant.ofEpochMilli(log.timestamp))

  Column(modifier = Modifier.padding(vertical = 12.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(text = log.deviceName, style = MaterialTheme.typography.bodyLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
      Spacer(modifier = Modifier.weight(1f))
      Text(text = timeStr, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
    }
    Text(text = log.actionDescription, style = MaterialTheme.typography.bodyMedium)
    if (log.durationSeconds > 0) {
      Text(
        text = "Active for ${log.durationSeconds}s | Consumption: ${"%.2f".format(log.estimatedPowerWh)} Wh",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.secondary
      )
    }
  }
}
