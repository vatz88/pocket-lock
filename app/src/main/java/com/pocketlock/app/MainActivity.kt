package com.pocketlock.app

import android.Manifest
import android.app.StatusBarManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.pocketlock.app.databinding.ActivityMainBinding
import java.util.concurrent.Executor

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* optional */ }

    private val overlaySettingsLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            refreshUi()
            if (canDrawOverlays()) {
                Toast.makeText(this, R.string.permission_granted, Toast.LENGTH_SHORT).show()
            }
        }

    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshUi()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.permissionButton.setOnClickListener { openOverlaySettings() }
        binding.lockButton.setOnClickListener { onLockPressed() }
        binding.addTileButton.setOnClickListener { requestQuickSettingsTile() }

        maybeRequestNotificationPermission()
        refreshUi()
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(LockOverlayService.ACTION_STATE_CHANGED)
        ContextCompat.registerReceiver(
            this,
            stateReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        refreshUi()
    }

    override fun onStop() {
        unregisterReceiver(stateReceiver)
        super.onStop()
    }

    private fun onLockPressed() {
        if (!canDrawOverlays()) {
            openOverlaySettings()
            return
        }
        if (LockOverlayService.isRunning) {
            LockOverlayService.unlock(this)
        } else {
            LockOverlayService.start(this)
            // Give the overlay a moment, then leave the app so YouTube (or whatever) is frontmost.
            binding.root.postDelayed({
                moveTaskToBack(true)
            }, 250L)
        }
        refreshUi()
    }

    private fun requestQuickSettingsTile() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(this, R.string.tile_add_unavailable, Toast.LENGTH_LONG).show()
            return
        }

        val statusBarManager = getSystemService(StatusBarManager::class.java) ?: run {
            Toast.makeText(this, R.string.tile_add_unavailable, Toast.LENGTH_LONG).show()
            return
        }

        val executor = Executor { command -> mainExecutor.execute(command) }
        statusBarManager.requestAddTileService(
            ComponentName(this, LockTileService::class.java),
            getString(R.string.tile_label),
            Icon.createWithResource(this, R.drawable.ic_tile_lock),
            executor
        ) { result ->
            runOnUiThread {
                when (result) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED,
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> {
                        Toast.makeText(this, R.string.tile_added, Toast.LENGTH_SHORT).show()
                    }
                    else -> {
                        Toast.makeText(this, R.string.tile_add_unavailable, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private fun openOverlaySettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        overlaySettingsLauncher.launch(intent)
    }

    private fun maybeRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun refreshUi() {
        val overlayAllowed = canDrawOverlays()
        val locked = LockOverlayService.isRunning

        binding.permissionPanel.visibility =
            if (overlayAllowed) android.view.View.GONE else android.view.View.VISIBLE

        binding.lockButton.isEnabled = overlayAllowed
        binding.lockButton.alpha = if (overlayAllowed) 1f else 0.45f
        binding.lockButton.text = if (locked) {
            getString(R.string.notification_unlock)
        } else {
            getString(R.string.lock_touch)
        }

        binding.statusText.setText(
            when {
                !overlayAllowed -> R.string.need_permission_status
                locked -> R.string.locked_status
                else -> R.string.ready_status
            }
        )
    }

    private fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(this)
}
