package app.lipovka.data

import app.lipovka.compat.*

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import okio.Path.Companion.toPath
import app.lipovka.domain.Place
import app.lipovka.domain.Sky
import app.lipovka.domain.WeatherNow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** The steps of the volume bars in the settings. */
const val VOLUME_MAX = 10

data class Settings(
    val onboarded: Boolean = false,
    /** Where the weather comes from; null keeps the village's own weather. */
    val place: Place? = null,
    val weather: WeatherNow? = null,
    /** Morning post and gentle evening reminders. */
    val notify: Boolean = true,
    /** The mail day the morning notification was last shown, and the evening one. */
    val notifiedMorning: Long = -1,
    val notifiedEvening: Long = -1,
    /** A note for every letter handed over at a gate (off unless asked for). */
    val notifyDelivered: Boolean = false,
    /** The epoch day steps began to come from Health Connect; -1 while the phone's own counter counts them. */
    val healthFrom: Long = -1,
    /** The day the evening lamp was last put out; it stays out until lit again or the next day. */
    val lampOut: Long = -1,
    /** The day the post office calendar last had a sheet torn off; until it's torn, it shows yesterday. */
    val calendarTorn: Long = -1,
    /** The quiet sounds of the post office while the app is open; on until turned off. */
    val ambience: Boolean = true,
    /** How loud the post office's sounds are, and the things that answer a tap (the cat, the kettle, the clock…): 0..[VOLUME_MAX]. */
    val ambienceVolume: Int = VOLUME_MAX,
    val toysVolume: Int = VOLUME_MAX,
    /** The milestones (the dog, the districts) already told of; null until first looked at, so old ones aren't. */
    val milestonesSeen: Set<String>? = null,
    /** Which drawn postman or postwoman carries the post (see [app.lipovka.ui.art.Postman]). */
    val postman: String = app.lipovka.ui.art.Postman.DEFAULT,
    /** Whether the bag's list of letters is shown opened on the post screen: it stays as it was last left. */
    val bagOpen: Boolean = false,
)

/** The settings, kept at [path] (on Android the same file `preferencesDataStore("settings")` always used). */
class SettingsStore(path: String) {
    private val store = PreferenceDataStoreFactory.createWithPath(produceFile = { path.toPath() })

    val settings: Flow<Settings> = store.data.map { it.read() }

    private fun Preferences.read(): Settings {
        val lat = this[LAT]
        val lon = this[LON]
        val sky = Sky.of(this[SKY])
        return Settings(
            onboarded = this[ONBOARDED] ?: false,
            place = if (lat != null && lon != null) Place(this[PLACE] ?: "", this[REGION] ?: "", lat, lon) else null,
            weather = if (sky != null) WeatherNow(sky, this[TEMP] ?: 0.0, this[WIND] ?: 0.0, this[WEATHER_AT] ?: 0) else null,
            notify = this[NOTIFY] ?: true,
            notifiedMorning = this[N_MORNING] ?: -1,
            notifiedEvening = this[N_EVENING] ?: -1,
            notifyDelivered = this[N_DELIVERED] ?: false,
            healthFrom = this[HEALTH_FROM] ?: -1,
            lampOut = this[LAMP_OUT] ?: -1,
            calendarTorn = this[CAL_TORN] ?: -1,
            ambience = this[AMBIENCE] ?: true,
            ambienceVolume = (this[AMB_VOL] ?: VOLUME_MAX).coerceIn(0, VOLUME_MAX),
            toysVolume = (this[TOYS_VOL] ?: VOLUME_MAX).coerceIn(0, VOLUME_MAX),
            milestonesSeen = this[MILESTONES],
            postman = this[POSTMAN] ?: app.lipovka.ui.art.Postman.DEFAULT,
            bagOpen = this[BAG_OPEN] ?: false,
        )
    }

    suspend fun now(): Settings = settings.first()

    suspend fun update(change: (Settings) -> Settings) {
        store.edit {
            val s = change(it.read())
            it[ONBOARDED] = s.onboarded
            val p = s.place
            if (p != null) {
                it[PLACE] = p.name; it[REGION] = p.region; it[LAT] = p.lat; it[LON] = p.lon
            } else {
                it.remove(PLACE); it.remove(REGION); it.remove(LAT); it.remove(LON)
            }
            val w = s.weather
            if (w != null) {
                it[SKY] = w.sky.name; it[TEMP] = w.temp; it[WIND] = w.wind; it[WEATHER_AT] = w.at
            } else {
                it.remove(SKY); it.remove(TEMP); it.remove(WIND); it.remove(WEATHER_AT)
            }
            it[NOTIFY] = s.notify
            it[N_MORNING] = s.notifiedMorning
            it[N_EVENING] = s.notifiedEvening
            it[N_DELIVERED] = s.notifyDelivered
            it[HEALTH_FROM] = s.healthFrom
            it[LAMP_OUT] = s.lampOut
            it[CAL_TORN] = s.calendarTorn
            it[AMBIENCE] = s.ambience
            it[AMB_VOL] = s.ambienceVolume
            it[TOYS_VOL] = s.toysVolume
            val seen = s.milestonesSeen
            if (seen != null) it[MILESTONES] = seen else it.remove(MILESTONES)
            it[POSTMAN] = s.postman
            it[BAG_OPEN] = s.bagOpen
        }
    }

    private companion object {
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val PLACE = stringPreferencesKey("place")
        val REGION = stringPreferencesKey("region")
        val LAT = doublePreferencesKey("lat")
        val LON = doublePreferencesKey("lon")
        val SKY = stringPreferencesKey("sky")
        val TEMP = doublePreferencesKey("temp")
        val WIND = doublePreferencesKey("wind")
        val WEATHER_AT = longPreferencesKey("weather_at")
        val NOTIFY = booleanPreferencesKey("notify")
        val N_MORNING = longPreferencesKey("n_morning")
        val N_EVENING = longPreferencesKey("n_evening")
        val N_DELIVERED = booleanPreferencesKey("n_delivered")
        val HEALTH_FROM = longPreferencesKey("health_from")
        val LAMP_OUT = longPreferencesKey("lamp_out")
        val CAL_TORN = longPreferencesKey("calendar_torn")
        val AMBIENCE = booleanPreferencesKey("ambience")
        val AMB_VOL = intPreferencesKey("ambience_volume")
        val TOYS_VOL = intPreferencesKey("toys_volume")
        val MILESTONES = stringSetPreferencesKey("milestones_seen")
        val POSTMAN = stringPreferencesKey("postman")
        val BAG_OPEN = booleanPreferencesKey("bag_open")
    }
}
