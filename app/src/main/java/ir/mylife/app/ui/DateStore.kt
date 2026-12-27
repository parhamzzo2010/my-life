package ir.mylife.app.ui

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Optional app-wide date override. Stored independently from Android's system clock.
 * All dates in the app remain epoch days; only the displayed/working "today" changes.
 */
@Singleton
class AppDateStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val mutableOverride = MutableStateFlow(
        if (preferences.contains(KEY_DATE)) preferences.getLong(KEY_DATE, 0L) else null
    )
    val override: StateFlow<Long?> = mutableOverride

    fun set(epochDay: Long) {
        preferences.edit().putLong(KEY_DATE, epochDay).apply()
        mutableOverride.value = epochDay
    }

    fun useSystemDate() {
        preferences.edit().remove(KEY_DATE).apply()
        mutableOverride.value = null
    }

    private companion object {
        const val KEY_DATE = "app_date_override_epoch_day"
    }
}
