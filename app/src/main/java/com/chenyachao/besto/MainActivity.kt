package com.chenyachao.besto

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.chenyachao.besto.ui.AppRoot
import com.chenyachao.besto.ui.theme.BestoTheme
import com.chenyachao.besto.viewmodel.DishViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val vm = DishViewModel(application)

        setContent {
            BestoTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    AppRoot(vm)
                }
            }
        }
    }
}
