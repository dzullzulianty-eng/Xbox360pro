package xendroid.compose.core

import android.util.Log
import xendroid.compose.Application
import xendroid.compose.Emulator

/**
 * Thin Kotlin facade over the once-per-process native load + lazy GPU probe.
 * Neither Vulkan probing nor libe.so loading happens during launcher startup.
 * Callers must invoke both capabilities from a background thread.
 */
object EmulatorRuntime {
    private const val TAG = "EmulatorRuntime"

    /** Cached Vulkan device name, or null when Vulkan is unavailable. */
    val gpuDeviceName: String? get() = Application.get_gpu_device_name_vk()

    /** True iff the device exposes a Vulkan physical device. Hard gate for boot. */
    val supportsVulkan: Boolean get() = gpuDeviceName != null

    /** Idempotent. Loads libe.so once, on the caller's background thread. */
    @Synchronized
    fun ensureLoaded() {
        if (Emulator.get != null) return
        try {
            Emulator.load_library()
        } catch (e: RuntimeException) {
            // "Emulator already loaded" lost a race; get is now non-null -> fine.
            if (Emulator.get == null) throw e
            Log.w(TAG, "load_library raced; using existing singleton", e)
        }
    }

    /** The native singleton once loaded; null before ensureLoaded() on delay devices. */
    val emulator: Emulator? get() = Emulator.get
}
