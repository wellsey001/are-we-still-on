package com.wellsey.stillon

import android.app.Application
import com.wellsey.stillon.data.MyWordStore
import com.wellsey.stillon.data.PlanStore
import com.wellsey.stillon.data.Settled
import com.wellsey.stillon.data.SettingsStore
import com.wellsey.stillon.notify.Notifier
import com.wellsey.stillon.notify.Reminders
import com.wellsey.stillon.widget.PlanWidget
import com.wellsey.stillon.ui.theme.ThemeStore

class StillOnApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SettingsStore.init(this)
        PlanStore.init(this)
        MyWordStore.init(this)
        Settled.init(this)
        ThemeStore.init(this)
        Notifier.createChannels(this)
        // Whenever plans change: move reminders and refresh the widget
        PlanStore.onChange = {
            Reminders.sync(this)
            PlanWidget.update(this)
        }
        Reminders.sync(this)
        PlanWidget.update(this)
    }
}
