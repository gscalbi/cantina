package ar.com.cfbc.cantina

import android.app.Application
import ar.com.cfbc.cantina.composeapp.di.initKoin
import org.koin.android.ext.koin.androidContext

class CantinaApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        initKoin {
            androidContext(this@CantinaApplication)
        }
    }
}
