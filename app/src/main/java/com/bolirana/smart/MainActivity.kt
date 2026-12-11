package com.bolirana.smart

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.bolirana.smart.ui.BoliranaRoot
import com.bolirana.smart.util.Constants
import com.bolirana.smart.util.enterImmersive

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enterImmersive()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { /* bloqueado */ }
        })
        askStorageAccessOnce()
        setContent { BoliranaRoot(vm) }
    }

    /** Pide acceso a /BoliranaMedia/ una sola vez (si no, la app usa su carpeta propia). */
    private fun askStorageAccessOnce() {
        val prefs = getSharedPreferences("bolirana_boot", MODE_PRIVATE)
        if (prefs.getBoolean("storage_asked", false)) return
        prefs.edit().putBoolean("storage_asked", true).apply()
        if (Build.VERSION.SDK_INT >= 30) {
            if (!Environment.isExternalStorageManager()) {
                try {
                    startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
                } catch (e: Exception) {
                    try { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) } catch (e2: Exception) { }
                }
            }
        } else {
            requestPermissions(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        vm.media.rescan()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        vm.media.rescan()
        vm.permissionChanged()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterImmersive()
    }

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (e.keyCode == KeyEvent.KEYCODE_BACK) return true
        if (Constants.ENABLE_KEYBOARD_DEBUG) {
            val c = mapKey(e)
            if (c != null) {
                if (e.action == KeyEvent.ACTION_DOWN) { if (e.repeatCount == 0) vm.keyDown(c) }
                else if (e.action == KeyEvent.ACTION_UP) vm.keyUp(c)
                return true
            }
        }
        return super.dispatchKeyEvent(e)
    }

    private fun mapKey(e: KeyEvent): Char? {
        val k = e.keyCode
        return when {
            k == KeyEvent.KEYCODE_TAB || k == KeyEvent.KEYCODE_DPAD_RIGHT ||
                k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_DOWN -> 'N'
            k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_DPAD_CENTER ||
                k == KeyEvent.KEYCODE_NUMPAD_ENTER -> 'E'
            k == KeyEvent.KEYCODE_0 -> '0'
            k in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> {
                val c = 'A' + (k - KeyEvent.KEYCODE_A)
                if (e.isShiftPressed) c.lowercaseChar() else c
            }
            else -> null
        }
    }
}
