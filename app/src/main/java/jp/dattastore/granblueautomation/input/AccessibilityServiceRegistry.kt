package jp.dattastore.granblueautomation.input

import java.lang.ref.WeakReference

/**
 * Tracks the system-bound AccessibilityService without keeping a stale strong reference.
 * Callers must still check the returned service and handle disconnection at action time.
 */
object AccessibilityServiceRegistry {
    @Volatile
    private var serviceReference: WeakReference<AccessibilityInputService>? = null

    @Volatile
    var isConnected: Boolean = false
        private set

    internal fun attach(service: AccessibilityInputService) {
        serviceReference = WeakReference(service)
        isConnected = true
    }

    internal fun detach(service: AccessibilityInputService) {
        if (serviceReference?.get() === service) {
            serviceReference = null
            isConnected = false
        }
    }

    fun currentService(): AccessibilityInputService? {
        return serviceReference?.get()?.takeIf { it.isConnected }
    }
}
