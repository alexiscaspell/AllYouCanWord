package com.worder.app

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.worder.app.ui.WorderApp
import com.worder.app.ui.WorderViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: WorderViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val television = BuildConfig.TELEVISION || isTelevision(this)
        setContent {
            WorderApp(viewModel = viewModel, television = television)
        }
    }
}

fun isTelevision(context: Context): Boolean {
    val uiMode = context.getSystemService(UiModeManager::class.java)
    if (uiMode?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION) return true
    val mask = context.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK
    return mask == Configuration.UI_MODE_TYPE_TELEVISION
}
