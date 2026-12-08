package `in`.co.smitpark.aavinmms

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate

class AavinApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
    }
}
