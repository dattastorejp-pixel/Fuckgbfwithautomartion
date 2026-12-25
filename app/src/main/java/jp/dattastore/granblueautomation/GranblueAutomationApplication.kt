package jp.dattastore.granblueautomation

import android.app.Application
import jp.dattastore.granblueautomation.vision.OpenCvRuntime

class GranblueAutomationApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Initialize the bundled native library once; vision calls remain disabled on failure.
        OpenCvRuntime.initialize()
    }
}
