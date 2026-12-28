package com.northfield.cadencecue

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.northfield.cadencecue.ui.CadenceCueApp
import com.northfield.cadencecue.ui.CadenceCueViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: CadenceCueViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            viewModel.handleLaunchIntentAction(intent?.action)
        }
        setContent {
            CadenceCueApp(viewModel = viewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleLaunchIntentAction(intent.action)
    }
}
