package com.mess.app.user

import android.app.Application
import com.onesignal.OneSignal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class UserApplication : Application() {

    // IMPORTANT: Let's use the actual User app ID from OneSignal screen screenshot
    private val ONESIGNAL_APP_ID = "f34fc067-2286-4b04-9314-c2e3d024105f"

    override fun onCreate() {
        super.onCreate()

        // OneSignal Initialization
        OneSignal.initWithContext(this, ONESIGNAL_APP_ID)

        // optIn will show the native Android notification permission prompt.
        CoroutineScope(Dispatchers.IO).launch {
            OneSignal.Notifications.requestPermission(true)
        }
    }
}
