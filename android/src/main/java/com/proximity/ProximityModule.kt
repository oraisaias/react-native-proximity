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
  private var validating = false
  private var validationSamples = 0
  private var validationHandler: android.os.Handler? = null
  private var validationRunnable: Runnable? = null
  private var wasListeningBeforeValidation = false
  private var listening = false
  init {
    sensorManager = reactContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    proximitySensor = sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
  }
  override fun getName(): String = NAME
  override fun isAvailable(promise: Promise) {
    val available = proximitySensor != null
    promise.resolve(available)
  }
  override fun validateSensor(timeoutMs: Double, promise: Promise) {
    val sensor = proximitySensor
    if (sensor == null) {
      promise.resolve(Arguments.createMap().apply {
        putBoolean("ok", false)
        putString("reason", "NO_SENSOR")
        putInt("samples", 0)
      })
      return
    }
    if (validating) {
      validationRunnable?.let { runnable ->
        validationHandler?.removeCallbacks(runnable)
      }
      sensorManager?.unregisterListener(this, sensor)
      validating = false
      validationHandler = null
      validationRunnable = null
    }
    wasListeningBeforeValidation = listening
    if (listening) {
      sensorManager?.unregisterListener(this)
      listening = false
    }
    validating = true
    validationSamples = 0
    val registered = sensorManager?.registerListener(
      this,
      sensor,
      SensorManager.SENSOR_DELAY_FASTEST
    ) ?: false
    if (!registered) {
      validating = false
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
    validationHandler = android.os.Handler(android.os.Looper.getMainLooper())
    validationRunnable = Runnable {
      if (!validating) return@Runnable

      sensorManager?.unregisterListener(this, sensor)
      val ok = validationSamples > 0
      validating = false
      val reason = when {
        validationSamples == 0 -> "NO_EVENTS_IN_TIMEOUT"
        validationSamples == 1 -> "TOO_FEW_EVENTS__DOUBTFUL"
        else -> "EVENTS_RECEIVED"
      }
      promise.resolve(Arguments.createMap().apply {
        putBoolean("ok", ok)
        putString("reason", reason)
        putInt("samples", validationSamples)
      })
      if (wasListeningBeforeValidation) {
        startObserving()
        wasListeningBeforeValidation = false
      }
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
        }
    }
  }
  private fun stopObserving() {
    if (listening) {
      sensorManager?.unregisterListener(this)
      listening = false
    }
  }
  override fun onCatalystInstanceDestroy() {
    super.onCatalystInstanceDestroy()
    validationRunnable?.let { runnable ->
      validationHandler?.removeCallbacks(runnable)
    }
    validationHandler = null
    validationRunnable = null
    wasListeningBeforeValidation = false
    if (validating) {
      sensorManager?.unregisterListener(this)
      validating = false
    }
    stopObserving()
  }
  override fun onSensorChanged(event: SensorEvent?) {
    if (event?.sensor?.type != Sensor.TYPE_PROXIMITY) return
    if (validating) {
      validationSamples++
      return
    }
    if (!listening) return
    val distance = event.values[0].toDouble()
    val maxRange = proximitySensor?.maximumRange ?: DEFAULT_MAX_RANGE
    val near = distance < PROXIMITY_THRESHOLD_CM
    val map = Arguments.createMap().apply {
      putBoolean("near", near)
      putDouble("distance", distance)
    }
    try {
      reactApplicationContext
        .getJSModule(RCTDeviceEventEmitter::class.java)
        .emit("proximityDidChange", map)
    } catch (e: Exception) {
    }
  }
  override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
  companion object {
    const val NAME = "Proximity"
    private const val DEFAULT_MAX_RANGE = 5f
    private const val PROXIMITY_THRESHOLD_CM = 5.0
  }
}
