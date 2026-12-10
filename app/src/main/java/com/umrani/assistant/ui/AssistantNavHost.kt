package com.umrani.assistant.ui

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.umrani.assistant.ui.screens.ApiKeyScreen
import com.umrani.assistant.ui.screens.HomeScreen
import com.umrani.assistant.ui.screens.LockScreen
import com.umrani.assistant.ui.screens.PermissionsScreen
import com.umrani.assistant.ui.screens.PinSetupScreen
import com.umrani.assistant.ui.screens.SettingsScreen
import com.umrani.assistant.ui.screens.ShizukuScreen
import com.umrani.assistant.ui.screens.SosScreen
import com.umrani.assistant.ui.screens.VoiceRegisterScreen

object Routes {
    const val HOME = "home"
    const val LOCK = "lock"
    const val SETTINGS = "settings"
    const val API_KEY = "api_key"
    const val VOICE_REGISTER = "voice_register"
    const val PIN_SETUP = "pin_setup"
    const val SHIZUKU = "shizuku"
    const val PERMISSIONS = "permissions"
    const val SOS = "sos"
}

@Composable
fun AssistantNavHost(startOnLockScreen: Boolean) {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = if (startOnLockScreen) Routes.LOCK else Routes.HOME) {
        composable(Routes.HOME) { HomeScreen(nav) }
        composable(Routes.LOCK) { LockScreen(nav) }
        composable(Routes.SETTINGS) { SettingsScreen(nav) }
        composable(Routes.API_KEY) { ApiKeyScreen(nav) }
        composable(Routes.VOICE_REGISTER) { VoiceRegisterScreen(nav) }
        composable(Routes.PIN_SETUP) { PinSetupScreen(nav) }
        composable(Routes.SHIZUKU) { ShizukuScreen(nav) }
        composable(Routes.PERMISSIONS) { PermissionsScreen(nav) }
        composable(Routes.SOS) { SosScreen(nav) }
    }
}
