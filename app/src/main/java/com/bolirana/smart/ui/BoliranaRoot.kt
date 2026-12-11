package com.bolirana.smart.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.bolirana.smart.MainViewModel
import com.bolirana.smart.Screen
import com.bolirana.smart.ui.components.MediaBackground
import com.bolirana.smart.ui.components.Marquee
import com.bolirana.smart.ui.components.NeonFrame
import com.bolirana.smart.ui.components.UsbDot
import com.bolirana.smart.ui.screens.AdminScreen
import com.bolirana.smart.ui.screens.BracketScreen
import com.bolirana.smart.ui.screens.ConfigScreen
import com.bolirana.smart.ui.screens.SetupScreen
import com.bolirana.smart.ui.screens.MonitorScreen
import com.bolirana.smart.ui.screens.PinScreen
import com.bolirana.smart.ui.screens.TextEditScreen
import com.bolirana.smart.ui.screens.GameScreen
import com.bolirana.smart.ui.screens.IdleScreen
import com.bolirana.smart.ui.screens.WinnerScreen

@Composable
fun BoliranaRoot(vm: MainViewModel) {
    val screen by vm.screen.collectAsState()
    val led by vm.ledMode.collectAsState()
    val usb by vm.serial.connected.collectAsState()
    val admin by vm.admin.collectAsState()
    val media by vm.media.index.collectAsState()

    MaterialTheme {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            MediaBackground(media.backgrounds, Modifier.fillMaxSize())
            Column(Modifier.fillMaxSize().padding(horizontal = 26.dp, vertical = 20.dp)) {
                Marquee(admin.marquee)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (screen) {
                        Screen.IDLE -> IdleScreen(vm)
                        Screen.CONFIG -> ConfigScreen(vm)
                        Screen.SETUP -> SetupScreen(vm)
                        Screen.BRACKET -> BracketScreen(vm)
                        Screen.GAME -> GameScreen(vm)
                        Screen.WINNER -> WinnerScreen(vm)
                        Screen.PIN -> PinScreen(vm)
                        Screen.ADMIN -> AdminScreen(vm)
                        Screen.MONITOR -> MonitorScreen(vm)
                        Screen.TEXTEDIT -> TextEditScreen(vm)
                    }
                }
            }
            NeonFrame(led, Modifier.fillMaxSize())
            UsbDot(usb, Modifier.align(Alignment.TopEnd).padding(14.dp))
        }
    }
}
