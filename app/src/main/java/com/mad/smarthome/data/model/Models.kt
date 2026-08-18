package com.mad.smarthome.data.model

import com.google.firebase.database.IgnoreExtraProperties

enum class DeviceType {
  OUTLET, MULTI_SWITCH, CAMERA, LIGHT
}

enum class DeviceStatus {
  ON, OFF, ERROR, DISCONNECTED
}

@IgnoreExtraProperties
data class Device(
  val id: String = "",
  val name: String = "",
  val type: DeviceType = DeviceType.OUTLET,
  val status: DeviceStatus = DeviceStatus.OFF,
  val floorId: String = "",
  val posX: Float = 0.5f, // Normalized 0.0 to 1.0
  val posY: Float = 0.5f, // Normalized 0.0 to 1.0

  // Field for automatic turn-off (Auto-Off Timer)
  val maxOnDuration: Int? = null, // in minutes
  val lastTurnedOn: Long? = null, // timestamp in ms

  // Fields for multi-switch units
  val switches: Map<String, Boolean>? = null, // e.g., {"Switch A": false, "Switch B": true}

  // Fields for scheduled lighting
  val scheduleEnabled: Boolean = false,
  val onTime: String = "18:00",  // HH:MM format
  val offTime: String = "06:00", // HH:MM format

  // Camera feed images (Mock URLs)
  val feed: Map<String, String>? = null // key: uniqueID, value: imageUrl
)

@IgnoreExtraProperties
data class Floor(
  val id: String = "",
  val name: String = "",
  val planImageUrl: String = "" // Placeholder or empty for simple Canvas layout
)

@IgnoreExtraProperties
data class UsageLog(
  val id: String = "",
  val deviceId: String = "",
  val deviceName: String = "",
  val timestamp: Long = 0L,
  val durationSeconds: Long = 0L,
  val estimatedPowerWh: Double = 0.0,
  val actionDescription: String = ""
)
