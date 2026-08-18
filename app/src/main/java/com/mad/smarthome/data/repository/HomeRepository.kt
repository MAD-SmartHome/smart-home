package com.mad.smarthome.data.repository

import android.util.Log
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.mad.smarthome.data.model.Device
import com.mad.smarthome.data.model.DeviceStatus
import com.mad.smarthome.data.model.DeviceType
import com.mad.smarthome.data.model.Floor
import com.mad.smarthome.data.model.UsageLog
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class HomeRepository {

  private val dbUrl = "https://kekw-smart-home-default-rtdb.asia-southeast1.firebasedatabase.app"

  private val database by lazy { 
    try {
      FirebaseDatabase.getInstance(dbUrl)
    } catch (e: Exception) {
      Log.e("HomeRepository", "Failed to get FirebaseDatabase instance for URL: $dbUrl", e)
      FirebaseDatabase.getInstance() // fallback to default or throw
    }
  }
  
  private val floorsRef by lazy { database.getReference("floors") }
  private val devicesRef by lazy { database.getReference("devices") }
  private val logsRef by lazy { database.getReference("logs") }
  

  fun getFloorsFlow(): Flow<List<Floor>> = callbackFlow {
    try {
      val listener = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          val list = mutableListOf<Floor>()
          for (child in snapshot.children) {
            val floor = child.getValue(Floor::class.java)
            if (floor != null) {
              list.add(floor.copy(id = child.key ?: ""))
            }
          }
          trySend(list)
        }

        override fun onCancelled(error: DatabaseError) {
          Log.e("HomeRepository", "Floors listen cancelled: ${error.message}")
        }
      }
      floorsRef.addValueEventListener(listener)
      awaitClose { floorsRef.removeEventListener(listener) }
    } catch (e: Exception) {
      Log.e("HomeRepository", "Error in getFloorsFlow", e)
      close(e)
    }
  }

  fun getDevicesFlow(): Flow<List<Device>> = callbackFlow {
    try {
      val listener = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          val list = mutableListOf<Device>()
          for (child in snapshot.children) {
            val device = child.getValue(Device::class.java)
            if (device != null) {
              list.add(device.copy(id = child.key ?: ""))
            }
          }
          trySend(list)
        }

        override fun onCancelled(error: DatabaseError) {
          Log.e("HomeRepository", "Devices listen cancelled: ${error.message}")
        }
      }
      devicesRef.addValueEventListener(listener)
      awaitClose { devicesRef.removeEventListener(listener) }
    } catch (e: Exception) {
      Log.e("HomeRepository", "Error in getDevicesFlow", e)
      close(e)
    }
  }

  fun getLogsFlow(): Flow<List<UsageLog>> = callbackFlow {
    try {
      val listener = object : ValueEventListener {
        override fun onDataChange(snapshot: DataSnapshot) {
          val list = mutableListOf<UsageLog>()
          for (child in snapshot.children) {
            val log = child.getValue(UsageLog::class.java)
            if (log != null) {
              list.add(log.copy(id = child.key ?: ""))
            }
          }
          list.sortByDescending { it.timestamp }
          trySend(list)
        }

        override fun onCancelled(error: DatabaseError) {
          Log.e("HomeRepository", "Logs listen cancelled: ${error.message}")
        }
      }
      logsRef.addValueEventListener(listener)
      awaitClose { logsRef.removeEventListener(listener) }
    } catch (e: Exception) {
      Log.e("HomeRepository", "Error in getLogsFlow", e)
      close(e)
    }
  }

  fun toggleDeviceStatus(deviceId: String, currentStatus: DeviceStatus) {
    val newStatus = if (currentStatus == DeviceStatus.ON) DeviceStatus.OFF else DeviceStatus.ON
    val updates = mutableMapOf<String, Any>("status" to newStatus.name)
    if (newStatus == DeviceStatus.ON) {
      updates["lastTurnedOn"] = System.currentTimeMillis()
    }
    devicesRef.child(deviceId).updateChildren(updates)
  }

  fun setDeviceStatusDirectly(deviceId: String, status: DeviceStatus) {
    val updates = mutableMapOf<String, Any>("status" to status.name)
    if (status == DeviceStatus.ON) {
      updates["lastTurnedOn"] = System.currentTimeMillis()
    }
    devicesRef.child(deviceId).updateChildren(updates)
  }

  fun updateMultiSwitch(deviceId: String, switchName: String, isValue: Boolean) {
    devicesRef.child(deviceId).child("switches").child(switchName).setValue(isValue)
  }

  fun updateDeviceMaxDuration(deviceId: String, maxDurationSeconds: Int) {
    devicesRef.child(deviceId).child("maxOnDuration").setValue(maxDurationSeconds)
  }

  fun updateLightSchedule(deviceId: String, enabled: Boolean, onTime: String, offTime: String) {
    val updates = mapOf(
      "scheduleEnabled" to enabled,
      "onTime" to onTime,
      "offTime" to offTime
    )
    devicesRef.child(deviceId).updateChildren(updates)
  }

  fun addFloor(name: String, imageUrl: String) {
    val key = floorsRef.push().key ?: return
    val floor = Floor(id = key, name = name, planImageUrl = imageUrl)
    floorsRef.child(key).setValue(floor)
  }

  fun deleteFloor(floorId: String) {
    floorsRef.child(floorId).removeValue()
    // Optionally delete devices on this floor
    devicesRef.get().addOnSuccessListener { snapshot ->
      for (child in snapshot.children) {
        val device = child.getValue(Device::class.java)
        if (device?.floorId == floorId) {
          child.ref.removeValue()
        }
      }
    }
  }

  fun addDevice(device: Device) {
    val key = devicesRef.push().key ?: return
    val newDevice = device.copy(id = key)
    devicesRef.child(key).setValue(newDevice)
  }

  fun deleteDevice(deviceId: String) {
    devicesRef.child(deviceId).removeValue()
  }

  fun clearLogs() {
    logsRef.removeValue()
  }

  fun logDeviceUsage(deviceId: String, deviceName: String, durationSeconds: Long, action: String) {
    try {
      val key = logsRef.push().key ?: return
      val powerConsumptionPerHour = when (deviceId) {
        "iron1" -> 1500.0
        "heating_pad1" -> 150.0
        "coffee1" -> 800.0
        "ac1" -> 1200.0
        else -> 60.0
      }
      val wh = (durationSeconds / 3600.0) * powerConsumptionPerHour
      val log = UsageLog(
        id = key,
        deviceId = deviceId,
        deviceName = deviceName,
        timestamp = System.currentTimeMillis(),
        durationSeconds = durationSeconds,
        estimatedPowerWh = wh,
        actionDescription = action
      )
      logsRef.child(key).setValue(log)
    } catch (e: Exception) {
      Log.e("HomeRepository", "Failed to log usage", e)
    }
  }
}
