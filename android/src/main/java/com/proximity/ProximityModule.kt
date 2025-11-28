package com.proximity

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.module.annotations.ReactModule
import com.facebook.react.modules.core.DeviceEventManagerModule.RCTDeviceEventEmitter

@ReactModule(name = ProximityModule.NAME)
class ProximityModule(
  reactContext: ReactApplicationContext
) : NativeProximitySpec(reactContext), SensorEventListener {

  private var sensorManager: SensorManager? = null
  private var proximitySensor: Sensor? = null
  private var listening: Boolean = false

  init {
    sensorManager = reactContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    proximitySensor = sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
  }

  override fun getName(): String = NAME

  // -------------------------
  // Métodos expuestos a JS (Spec)
  // -------------------------

  override fun isAvailable(promise: Promise) {
    promise.resolve(proximitySensor != null)
  }

  // OJO: NativeProximitySpec NO define start/stop,
  // por eso ya no los marcamos como override.

  @Suppress("unused")
  fun start() {
    if (!listening && proximitySensor != null) {
      sensorManager?.registerListener(
        this,
        proximitySensor,
        SensorManager.SENSOR_DELAY_NORMAL
      )
      listening = true
    }
  }

  @Suppress("unused")
  fun stop() {
    if (listening) {
      sensorManager?.unregisterListener(this)
      listening = false
    }
  }

  // Estos dos existen SOLO porque TurboModule lo requiere.
  // No vamos a controlar el sensor desde aquí.
  override fun addListener(eventName: String?) {
    // no-op
  }

  override fun removeListeners(count: Double) {
    // no-op: el usuario debe llamar stop() desde JS
  }

  // -------------------------
  // SensorEventListener
  // -------------------------

  override fun onSensorChanged(event: SensorEvent?) {
    if (!listening) return
    if (event?.sensor?.type == Sensor.TYPE_PROXIMITY) {
      val distance = event.values[0].toDouble()
      val maxRange = proximitySensor?.maximumRange ?: 5f
      val near = distance < maxRange

      val map = Arguments.createMap().apply {
        putBoolean("near", near)
        putDouble("distance", distance)
      }

      reactApplicationContext
        .getJSModule(RCTDeviceEventEmitter::class.java)
        .emit("proximityDidChange", map)
    }
  }

  override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
    // no necesario
  }

  companion object {
    const val NAME = "Proximity"
  }
}
