package app.totality

import android.app.Application

class TotalityApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.start()
    }
}
