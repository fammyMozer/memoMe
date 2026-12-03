package com.memome.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.memome.app.ui.AppRoot
import com.memome.app.ui.MemoViewModel
import com.memome.app.ui.theme.MemoTheme

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        val config = LocaleHelper.overrideConfiguration(newBase)
        if (config != null) applyOverrideConfiguration(config)
    }

    private val vm: MemoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MemoTheme {
                AppRoot(vm)
            }
        }
    }
}
