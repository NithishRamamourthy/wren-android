package dev.nithish.wren

import android.app.Application

class WrenApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Session.init(this)
    }
}
