package com.lexiflow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.lexiflow.ui.LexiFlowApp
import com.lexiflow.ui.LexiFlowTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { LexiFlowTheme { LexiFlowApp(vm) } }
    }
}
