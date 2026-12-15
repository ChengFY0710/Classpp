package android.hardware

/**
 * Web 兼容垫片：freshui 的 `TiltParallaxEffects` 在 Android 上注册重力 / 加速度传感器。
 * 浏览器没有传感器 API 接入 Compose 组合：`SensorManager.getDefaultSensor` 恒返回 null，
 * 调用方按「无可用传感器」静默跳过注册（原实现本就兼容这种设备）。
 */
class Sensor {
    companion object {
        const val TYPE_ACCELEROMETER: Int = 1
        const val TYPE_GRAVITY: Int = 9
    }
}

class SensorEvent(val values: FloatArray)

interface SensorEventListener {
    fun onSensorChanged(event: SensorEvent)
    fun onAccuracyChanged(sensor: Sensor?, accuracy: Int)
}

class SensorManager {
    fun getDefaultSensor(type: Int): Sensor? = null

    fun registerListener(listener: SensorEventListener, sensor: Sensor?, delay: Int): Boolean = false

    fun unregisterListener(listener: SensorEventListener) = Unit

    companion object {
        const val SENSOR_DELAY_UI: Int = 2
    }
}
