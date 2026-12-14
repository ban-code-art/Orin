package com.zhousl.aether

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.zhousl.aether.ui.AetherApp

open class MainActivity : AppCompatActivity() {
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        androidx.lifecycle.ViewModelProvider(this).get(AetherWindowLease::class.java)
        setContent {
            val app = application as AetherApplication
            val controller = androidx.lifecycle.ViewModelProvider(
                app.uiSession,
                androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.getInstance(app),
            ).get(com.zhousl.aether.ui.AetherViewModel::class.java)
            AetherApp(
                viewModel = controller,
                onNotificationPermissionRequested = ::maybeRequestNotificationPermission,
            )
        }
    }

    private fun maybeRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
