package io.github.abrammaged.rustify

import android.app.Application

class RustifyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        RustifyBridge.init(this)
    }
}
