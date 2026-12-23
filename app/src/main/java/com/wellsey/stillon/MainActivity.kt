package com.wellsey.stillon

import androidx.compose.foundation.layout.fillMaxSize
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.wellsey.stillon.listen.ChatListener
import com.wellsey.stillon.ui.HomeScreen
import com.wellsey.stillon.ui.OpenRequest
import com.wellsey.stillon.ui.theme.StillOnTheme

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_PLAN = "com.wellsey.stillon.PLAN"
        const val EXTRA_ACTION = "com.wellsey.stillon.ACTION"
        const val ACTION_ADD = "add"
    }

    private var request by mutableStateOf<OpenRequest?>(null)
    private var resumeCount by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Opening.play(this, savedInstanceState, R.raw.opening, 0xFFFFC857.toInt())
        handle(intent)
        setContent {
        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
            StillOnTheme {
com.wellsey.stillon.SeasonalTheme {
                HomeScreen(request = request, resumeCount = resumeCount, onRequestHandled = { request = null })
            }
}
        
            com.wellsey.stillon.SeasonalLayer()
        }
    }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onResume() {
        super.onResume()
        resumeCount++
        // After an update Android can leave the listener disconnected; this nudges it back
        ChatListener.rebind(this)
    }

    private fun handle(intent: Intent?) {
        val id = intent?.getLongExtra(EXTRA_PLAN, -1L) ?: -1L
        if (id == -1L) return
        request = OpenRequest(id, intent?.getStringExtra(EXTRA_ACTION) == ACTION_ADD)
        intent?.removeExtra(EXTRA_PLAN)
    }
}
