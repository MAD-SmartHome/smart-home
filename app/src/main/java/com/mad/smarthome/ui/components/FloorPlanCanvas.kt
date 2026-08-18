package com.mad.smarthome.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mad.smarthome.data.model.Device
import com.mad.smarthome.data.model.DeviceStatus
import com.mad.smarthome.data.model.Floor

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp

@Composable
fun FloorPlanCanvas(
  floor: Floor?,
  devices: List<Device>,
  onDeviceClick: (Device) -> Unit,
  onMapClick: (Offset) -> Unit,
  modifier: Modifier = Modifier
) {
  val textMeasurer = rememberTextMeasurer()
  
  Card(
    modifier = modifier.aspectRatio(1.2f),
    elevation = CardDefaults.cardElevation(4.dp),
    shape = MaterialTheme.shapes.medium
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
      var imageLoaded by remember { mutableStateOf(false) }
      var imageError by remember { mutableStateOf(false) }

      if (!floor?.planImageUrl.isNullOrEmpty()) {
        val imageModel = remember(floor?.planImageUrl) {
          val url = floor?.planImageUrl ?: ""
          if (url.startsWith("data:image")) {
            try {
              val base64Data = url.substringAfter(",")
              android.util.Base64.decode(base64Data, android.util.Base64.DEFAULT)
            } catch (e: Exception) {
              url
            }
          } else {
            url
          }
        }

        AsyncImage(
          model = imageModel,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
          onState = { state ->
            imageLoaded = state is coil.compose.AsyncImagePainter.State.Success
            imageError = state is coil.compose.AsyncImagePainter.State.Error
          }
        )
      }

      Canvas(
        modifier = Modifier
          .fillMaxSize()
          .pointerInput(devices) {
            detectTapGestures(
              onTap = { offset ->
                var deviceClicked = false
                devices.forEach { device ->
                  val centerX = device.posX * size.width
                  val centerY = device.posY * size.height
                  val distance = Math.sqrt(
                    Math.pow((offset.x - centerX).toDouble(), 2.0) +
                    Math.pow((offset.y - centerY).toDouble(), 2.0)
                  )
                  if (distance < 24.dp.toPx()) {
                    onDeviceClick(device)
                    deviceClicked = true
                  }
                }
                if (!deviceClicked) {
                  onMapClick(Offset(offset.x / size.width, offset.y / size.height))
                }
              }
            )
          }
      ) {
        val w = size.width
        val h = size.height
        val wallColor = if (imageLoaded) Color.DarkGray.copy(alpha = 0.5f) else Color.Gray
        val strokeWidth = 4.dp.toPx()

        // Draw generic layout if no image, or if image is still loading/errored
        if (floor?.planImageUrl.isNullOrEmpty() || !imageLoaded || imageError) {
          drawFloorLayout(floor?.id ?: "", wallColor, strokeWidth)
        }

        devices.forEach { device ->
          val statusColor = when (device.status) {
            DeviceStatus.ON -> Color.Green
            DeviceStatus.OFF -> Color.Gray
            DeviceStatus.ERROR -> Color.Red
            DeviceStatus.DISCONNECTED -> Color.Yellow
          }
          val centerX = device.posX * w
          val centerY = device.posY * h

          drawCircle(color = statusColor.copy(alpha = 0.3f), radius = 24.dp.toPx(), center = Offset(centerX, centerY))
          drawCircle(color = statusColor, radius = 8.dp.toPx(), center = Offset(centerX, centerY))
          
          // Draw Device Label
          val textLayoutResult = textMeasurer.measure(
            text = device.name,
            style = TextStyle(
              fontSize = 10.sp, 
              color = Color.Black, 
              fontWeight = FontWeight.Bold,
              background = Color.White.copy(alpha = 0.6f)
            )
          )
          drawText(
            textLayoutResult = textLayoutResult,
            topLeft = Offset(
              centerX - textLayoutResult.size.width / 2,
              centerY + 26.dp.toPx() // Positioned below the indicator
            )
          )
        }
      }
    }
  }
}

private fun DrawScope.drawFloorLayout(floorId: String, wallColor: Color, strokeWidth: Float) {
  val w = size.width
  val h = size.height
  val cellW = w / 4
  val cellH = h / 4

  // Default outer box
  drawRect(wallColor, style = Stroke(strokeWidth))

  val layoutIndex = if (floorId.isEmpty()) 0 else Math.abs(floorId.hashCode()) % 3
  when (layoutIndex) {
    0 -> { // Original layout
      drawLine(wallColor, Offset(cellW * 2, 0f), Offset(cellW * 2, cellH * 2), strokeWidth)
      drawLine(wallColor, Offset(0f, cellH * 2), Offset(cellW * 2, cellH * 2), strokeWidth)
      drawLine(wallColor, Offset(cellW * 2, cellH), Offset(w, cellH), strokeWidth)
      drawLine(wallColor, Offset(cellW * 2, cellH * 2), Offset(cellW * 2, h), strokeWidth)
      drawLine(wallColor, Offset(cellW * 2, cellH * 3), Offset(w, cellH * 3), strokeWidth)
      drawLine(wallColor, Offset(cellW * 3, cellH * 3), Offset(cellW * 3, h), strokeWidth)
    }
    1 -> { // Open plan with central hub
      drawLine(wallColor, Offset(cellW, cellH), Offset(cellW * 3, cellH), strokeWidth)
      drawLine(wallColor, Offset(cellW, cellH * 3), Offset(cellW * 3, cellH * 3), strokeWidth)
      drawLine(wallColor, Offset(cellW, cellH), Offset(cellW, cellH * 3), strokeWidth)
      drawLine(wallColor, Offset(cellW * 3, cellH), Offset(cellW * 3, cellH * 3), strokeWidth)
    }
    2 -> { // Apartment style (long corridor)
      drawLine(wallColor, Offset(0f, cellH), Offset(w, cellH), strokeWidth)
      drawLine(wallColor, Offset(cellW, cellH), Offset(cellW, h), strokeWidth)
      drawLine(wallColor, Offset(cellW * 2, cellH), Offset(cellW * 2, h), strokeWidth)
      drawLine(wallColor, Offset(cellW * 3, cellH), Offset(cellW * 3, h), strokeWidth)
    }
  }
}
