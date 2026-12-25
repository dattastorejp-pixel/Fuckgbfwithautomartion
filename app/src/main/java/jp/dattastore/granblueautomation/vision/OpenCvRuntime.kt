package jp.dattastore.granblueautomation.vision

import org.opencv.android.OpenCVLoader

enum class OpenCvStatus {
    UNINITIALIZED,
    READY,
    FAILED,
}

object OpenCvRuntime {
    @Volatile
    var status: OpenCvStatus = OpenCvStatus.UNINITIALIZED
        private set

    @Volatile
    var failureReason: String? = null
        private set

    @Synchronized
    fun initialize(): Boolean {
        if (status == OpenCvStatus.READY) return true
        if (status == OpenCvStatus.FAILED) return false

        return try {
            if (OpenCVLoader.initLocal()) {
                status = OpenCvStatus.READY
                failureReason = null
                true
            } else {
                status = OpenCvStatus.FAILED
                failureReason = "OpenCVLoader.initLocal() returned false."
                false
            }
        } catch (error: LinkageError) {
            status = OpenCvStatus.FAILED
            failureReason = "OpenCV native library could not be loaded: ${error.javaClass.simpleName}"
            false
        } catch (error: Exception) {
            status = OpenCvStatus.FAILED
            failureReason = "OpenCV initialization failed: ${error.javaClass.simpleName}"
            false
        }
    }
}
