package jp.dattastore.granblueautomation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import jp.dattastore.granblueautomation.ui.GranblueAutomationApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            GranblueAutomationApp()
        }
    }
}
