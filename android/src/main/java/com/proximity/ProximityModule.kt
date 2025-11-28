package com.proximity

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.util.Log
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
  private var validating = false
  private var validationSamples = 0
  private var validationHandler: android.os.Handler? = null
  private var validationRunnable: Runnable? = null
  private var wasListeningBeforeValidation = false

  private var listening = false


  init {
    sensorManager = reactContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    proximitySensor = sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)

    if (proximitySensor != null) {
      Log.d(TAG, "Proximity sensor selected: ${proximitySensor?.name}, maxRange=${proximitySensor?.maximumRange}")
    } else {
      Log.w(TAG, "No usable proximity sensor found")
    }
  }



  override fun getName(): String = NAME

  // -------------------------
  // Métodos expuestos a JS (Spec)
  // -------------------------

  override fun isAvailable(promise: Promise) {
    val available = proximitySensor != null
    Log.d(TAG, "isAvailable: $available")
    promise.resolve(available)
  }

  override fun validateSensor(timeoutMs: Double, promise: Promise) {
    val sensor = proximitySensor
    if (sensor == null) {
      // No hay sensor físico, devolvemos directamente
      promise.resolve(Arguments.createMap().apply {
        putBoolean("ok", false)
        putString("reason", "NO_SENSOR")
        putInt("samples", 0)
      })
      return
    }

    // Si ya hay una validación corriendo, cancelarla primero
    if (validating) {
      validationRunnable?.let { runnable ->
        validationHandler?.removeCallbacks(runnable)
      }
      sensorManager?.unregisterListener(this, sensor)
      validating = false
      validationHandler = null
      validationRunnable = null
      Log.w(TAG, "Previous validation cancelled, starting new one")
    }

    // Guardar estado de listening y detener observación normal si está activa
    wasListeningBeforeValidation = listening
    Log.d(TAG, "wasListeningBeforeValidation: $wasListeningBeforeValidation")
    if (listening) {
      sensorManager?.unregisterListener(this)
      listening = false
      Log.d(TAG, "Stopped normal observation for validation")
    }

    validating = true
    validationSamples = 0

    // Registramos listener temporal a máxima frecuencia
    val registered = sensorManager?.registerListener(
      this,
      sensor,
      SensorManager.SENSOR_DELAY_FASTEST
    ) ?: false

    if (!registered) {
      validating = false

      // Restaurar observación normal si estaba activa
      if (wasListeningBeforeValidation) {
        startObserving()
        wasListeningBeforeValidation = false
      }

      promise.resolve(Arguments.createMap().apply {
        putBoolean("ok", false)
        putString("reason", "REGISTER_FAILED")
        putInt("samples", 0)
      })
      return
    }

    // Programamos timeout
    validationHandler = android.os.Handler(android.os.Looper.getMainLooper())
    validationRunnable = Runnable {
      if (!validating) return@Runnable  // por si alguien cancela después

      sensorManager?.unregisterListener(this, sensor)
      val ok = validationSamples > 0
      validating = false

      val reason = when {
        validationSamples == 0 -> "NO_EVENTS_IN_TIMEOUT"
        validationSamples == 1 -> "TOO_FEW_EVENTS__DOUBTFUL"   // un solo evento = sensor dudoso
        else -> "EVENTS_RECEIVED"
      }
      promise.resolve(Arguments.createMap().apply {
        putBoolean("ok", ok)
        putString("reason", reason)
        putInt("samples", validationSamples)
      })

      // Restaurar observación normal si estaba activa antes
      if (wasListeningBeforeValidation) {
        startObserving()
        wasListeningBeforeValidation = false
        Log.d(TAG, "Restored normal observation after validation")
      }

      // Limpiar referencias
      validationHandler = null
      validationRunnable = null
    }

    validationHandler?.postDelayed(validationRunnable!!, timeoutMs.toLong())
  }



  override fun addListener(eventName: String?) {
    if (eventName != "proximityDidChange") return

    if (!listening) {
      startObserving()
    }
  }

  override fun removeListeners(count: Double) {
    Log.d(TAG, "removeListeners: $count")
    stopObserving()
  }



  private fun startObserving() {
    val sensor = proximitySensor ?: return

    if (!listening) {
      val registered = sensorManager?.registerListener(
        this,
        sensor,
        SensorManager.SENSOR_DELAY_NORMAL
      ) ?: false

      if (registered) {
        listening = true
        Log.d(TAG, "Started observing proximity sensor")
      } else {
        Log.e(TAG, "Failed to register proximity sensor listener")
      }
    }
  }

  private fun stopObserving() {
    if (listening) {
      sensorManager?.unregisterListener(this)
      listening = false
      Log.d(TAG, "Stopped observing proximity sensor")
    }
  }


  override fun onCatalystInstanceDestroy() {
    super.onCatalystInstanceDestroy()

    // Cancelar validación pendiente si existe
    validationRunnable?.let { runnable ->
      validationHandler?.removeCallbacks(runnable)
    }
    validationHandler = null
    validationRunnable = null
    wasListeningBeforeValidation = false

    // Detener sensor si está activo
    if (validating) {
      sensorManager?.unregisterListener(this)
      validating = false
    }

    stopObserving()

    Log.d(TAG, "ProximityModule destroyed, sensor listener cleaned up")
  }

  // -------------------------
  // SensorEventListener
  // -------------------------

  override fun onSensorChanged(event: SensorEvent?) {
    if (event?.sensor?.type != Sensor.TYPE_PROXIMITY) return

    // 🔹 MODO VALIDACIÓN
    if (validating) {
      validationSamples++
      Log.d(TAG, "validateSensor: sample #$validationSamples (value=${event.values[0]})")
      return
    }

    // 🔹 MODO NORMAL (eventos hacia JS)
    // Si no hay nadie escuchando, no tiene caso emitir
    if (!listening) return

    val distance = event.values[0].toDouble()
    val maxRange = proximitySensor?.maximumRange ?: DEFAULT_MAX_RANGE
    val near = distance < PROXIMITY_THRESHOLD_CM

    Log.d(TAG, "Proximity changed: distance=$distance cm, near=$near, maxRange=$maxRange cm")

    val map = Arguments.createMap().apply {
      putBoolean("near", near)
      putDouble("distance", distance)
    }

    try {
      reactApplicationContext
        .getJSModule(RCTDeviceEventEmitter::class.java)
        .emit("proximityDidChange", map)
    } catch (e: Exception) {
      Log.e(TAG, "Error emitting proximity event: ${e.message}")
    }
  }



  override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
    // no necesario
  }

  companion object {
    const val NAME = "Proximity"
    private const val TAG = "ProximityModule"
    private const val DEFAULT_MAX_RANGE = 5f
    private const val PROXIMITY_THRESHOLD_CM = 5.0
  }
}
