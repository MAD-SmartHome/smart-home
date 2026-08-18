package com.mad.smarthome.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mad.smarthome.data.model.Device
import com.mad.smarthome.data.model.DeviceStatus
import com.mad.smarthome.data.model.DeviceType
import com.mad.smarthome.data.model.Floor
import com.mad.smarthome.data.model.UsageLog
import com.mad.smarthome.data.repository.HomeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class HomeViewModel @JvmOverloads constructor(application: Application, private val repository: HomeRepository = HomeRepository()) : AndroidViewModel(application) {

  private val _floors = MutableStateFlow<List<Floor>>(emptyList())
  val floors: StateFlow<List<Floor>> = _floors.asStateFlow()

  private val _devices = MutableStateFlow<List<Device>>(emptyList())
  val devices: StateFlow<List<Device>> = _devices.asStateFlow()

  private val _logs = MutableStateFlow<List<UsageLog>>(emptyList())
  val logs: StateFlow<List<UsageLog>> = _logs.asStateFlow()

  private val _selectedFloorId = MutableStateFlow("")
  val selectedFloorId: StateFlow<String> = _selectedFloorId.asStateFlow()

  val filteredDevices = combine(_devices, _selectedFloorId) { devices, floorId ->
    if (floorId.isEmpty()) devices else devices.filter { it.floorId == floorId }
  }

  private val _alerts = MutableStateFlow<List<String>>(emptyList())
  val alerts: StateFlow<List<String>> = _alerts.asStateFlow()

  init {
    viewModelScope.launch {
      repository.getFloorsFlow().collect {
        _floors.value = it
        if (_selectedFloorId.value.isEmpty() && it.isNotEmpty()) {
          _selectedFloorId.value = it.firstOrNull()?.id ?: ""
        }
      }
    }
    viewModelScope.launch {
      repository.getDevicesFlow().collect {
        _devices.value = it
      }
    }
    viewModelScope.launch {
      repository.getLogsFlow().collect {
        _logs.value = it
      }
    }

    // Start background watchers
    startAutoOffWatcher()
    startScheduledLightsWatcher()
  }

  fun selectFloor(floorId: String) {
    _selectedFloorId.value = floorId
  }

  fun toggleDevice(device: Device) {
    if (device.status == DeviceStatus.ON) {
      // Log usage when turning off
      val durationMs = System.currentTimeMillis() - (device.lastTurnedOn ?: System.currentTimeMillis())
      repository.logDeviceUsage(device.id, device.name, durationMs / 1000, "User Toggled OFF")
    } else if (device.status == DeviceStatus.OFF) {
      // Log when turning on
      repository.logDeviceUsage(device.id, device.name, 0, "User Toggled ON")
    }
    repository.toggleDeviceStatus(device.id, device.status)
  }

  fun setDeviceStatus(device: Device, status: DeviceStatus) {
    if (device.status == DeviceStatus.ON && status != DeviceStatus.ON) {
       val durationMs = System.currentTimeMillis() - (device.lastTurnedOn ?: System.currentTimeMillis())
       repository.logDeviceUsage(device.id, device.name, durationMs / 1000, "Status Changed to ${status.name}")
    } else if (device.status != DeviceStatus.ON && status == DeviceStatus.ON) {
       repository.logDeviceUsage(device.id, device.name, 0, "Status Changed to ON")
    }
    repository.setDeviceStatusDirectly(device.id, status)
  }

  fun updateMultiSwitch(device: Device, switchName: String, isValue: Boolean) {
    val action = if (isValue) "Toggled ON: $switchName" else "Toggled OFF: $switchName"
    repository.logDeviceUsage(device.id, device.name, 0, action)
    repository.updateMultiSwitch(device.id, switchName, isValue)
  }

  fun updateMaxDuration(device: Device, seconds: Int) {
    repository.updateDeviceMaxDuration(device.id, seconds)
  }

  fun updateSchedule(device: Device, enabled: Boolean, onTime: String, offTime: String) {
    repository.updateLightSchedule(device.id, enabled, onTime, offTime)
  }

  fun addFloor(name: String, imageUrl: String) {
    repository.addFloor(name, imageUrl)
  }

  fun removeFloor(floorId: String) {
    repository.deleteFloor(floorId)
    if (_selectedFloorId.value == floorId) {
      _selectedFloorId.value = _floors.value.firstOrNull { it.id != floorId }?.id ?: ""
    }
  }

  fun addDevice(device: Device) {
    repository.addDevice(device)
  }

  fun removeDevice(deviceId: String) {
    repository.deleteDevice(deviceId)
  }

  fun clearLogs() {
    repository.clearLogs()
  }

  suspend fun saveImageToCloud(uri: Uri): String? = withContext(Dispatchers.IO) {
    try {
      val contentResolver = getApplication<Application>().contentResolver
      val mimeType = contentResolver.getType(uri) ?: "image/jpeg"
      val inputStream = contentResolver.openInputStream(uri) ?: return@withContext null
      val bytes = inputStream.readBytes()
      val base64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
      "data:$mimeType;base64,$base64"
    } catch (e: Exception) {
      e.printStackTrace()
      null
    }
  }

  fun dismissAlert(alert: String) {
    _alerts.value = _alerts.value.filter { it != alert }
  }

  private fun startAutoOffWatcher() {
    viewModelScope.launch {
      while (true) {
        val now = System.currentTimeMillis()
        _devices.value.filter { it.status == DeviceStatus.ON && (it.maxOnDuration ?: 0) > 0 }.forEach { device ->
          val lastOn = device.lastTurnedOn ?: now
          val maxDurationMs = (device.maxOnDuration ?: 0).toLong() * 60 * 1000
          if (now - lastOn > maxDurationMs) {
            // Auto-Off Triggered!
            repository.setDeviceStatusDirectly(device.id, DeviceStatus.OFF)
            repository.logDeviceUsage(device.id, device.name, (now - lastOn) / 1000, "AUTO-OFF: Timer Expired (${device.maxOnDuration} min)")
            val alertMsg = "Notice: ${device.name} was automatically turned OFF by the auto-off timer."
            if (!_alerts.value.contains(alertMsg)) {
               _alerts.value = _alerts.value + alertMsg
            }
          }
        }
        delay(5000) // check every 5 seconds
      }
    }
  }

  private fun startScheduledLightsWatcher() {
    viewModelScope.launch {
      val formatter = DateTimeFormatter.ofPattern("HH:mm")
      while (true) {
        val now = LocalTime.now()
        _devices.value.filter { it.type == DeviceType.LIGHT && it.scheduleEnabled }.forEach { device ->
          try {
            val onTime = LocalTime.parse(device.onTime, formatter)
            val offTime = LocalTime.parse(device.offTime, formatter)
            
            val shouldBeOn = if (onTime.isBefore(offTime)) {
              now.isAfter(onTime) && now.isBefore(offTime)
            } else {
              // Schedule spans midnight (e.g., 20:00 to 06:00)
              now.isAfter(onTime) || now.isBefore(offTime)
            }

            if (shouldBeOn && device.status == DeviceStatus.OFF) {
              repository.setDeviceStatusDirectly(device.id, DeviceStatus.ON)
              repository.logDeviceUsage(device.id, device.name, 0, "SCHEDULED: AUTO-ON triggered")
            } else if (!shouldBeOn && device.status == DeviceStatus.ON) {
              val durationMs = System.currentTimeMillis() - (device.lastTurnedOn ?: System.currentTimeMillis())
              repository.setDeviceStatusDirectly(device.id, DeviceStatus.OFF)
              repository.logDeviceUsage(device.id, device.name, durationMs / 1000, "SCHEDULED: AUTO-OFF triggered")
            }
          } catch (e: Exception) {
            // skip invalid time formats
          }
        }
        delay(10000) // check every 10 seconds for schedules
      }
    }
  }
}
