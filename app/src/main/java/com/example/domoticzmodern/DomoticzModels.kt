package com.example.domoticzmodern

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val ObsidianBg = Color(0xFF090D16)
val GlassSurface = Color(0x14FFFFFF)
val GlassBorder = Color(0x26FFFFFF)
val NeonCyan = Color(0xFF38BDF8)
val NeonAmber = Color(0xFFF59E0B)
val NeonMagenta = Color(0xFFEC4899)
val NeonEmerald = Color(0xFF10B981)
val NeonViolet = Color(0xFFA855F7)
val NeonCrimson = Color(0xFFEF4444)

enum class TileColorTheme(val label: String, val color: Color?) {
    AUTO("Domyślny", null),
    CYAN("Błękitny", NeonCyan),
    EMERALD("Szmaragdowy", NeonEmerald),
    AMBER("Bursztynowy", NeonAmber),
    MAGENTA("Purpurowy", NeonMagenta),
    VIOLET("Fioletowy", NeonViolet),
    CRIMSON("Czerwony", NeonCrimson)
}

data class TileCustomization(
    val spanWide: Boolean = false,
    val colorName: String = TileColorTheme.AUTO.name,
    val hidden: Boolean = false
)

data class DomoticzResponse(
    @SerializedName("status") val status: String?,
    @SerializedName("result") val result: List<DomoticzDevice>?
)

data class DomoticzPlansResponse(
    @SerializedName("status") val status: String?,
    @SerializedName("result") val result: List<DomoticzPlan>?
)

data class DomoticzPlan(
    @SerializedName("idx") val idx: String,
    @SerializedName("Name") val Name: String
)

data class DomoticzGraphResponse(
    @SerializedName("status") val status: String?,
    @SerializedName("result") val result: List<DomoticzGraphPoint>?
)

data class DomoticzGraphPoint(
    @SerializedName("d") val date: String?,
    @SerializedName("te") val temp: Float?,
    @SerializedName("hu") val humidity: Float?,
    @SerializedName("v") val value: Float?,
    @SerializedName("u") val usage: Float?,
    @SerializedName("se") val setpoint: Float?
)

data class DomoticzDevice(
    @SerializedName("idx") val idx: String,
    @SerializedName("Name") val Name: String,
    @SerializedName("Type") val Type: String,
    @SerializedName("SubType") val SubType: String?,
    @SerializedName("SwitchType") val SwitchType: String?,
    @SerializedName("Status") val Status: String?,
    @SerializedName("Data") val Data: String,
    @SerializedName("Temp") val Temp: Float?,
    @SerializedName("Humidity") val Humidity: Int?,
    @SerializedName("Level") val Level: Int?,
    @SerializedName("SetPoint") val SetPoint: String?,
    @SerializedName("PlanID") val PlanID: String?,
    @SerializedName("PlanIDs") val PlanIDs: List<Int>?,
    @SerializedName("Favorite") val Favorite: Int
) {
    fun isThermostat(): Boolean {
        return Type.equals("Thermostat", ignoreCase = true) ||
                Type.equals("Heating", ignoreCase = true) ||
                SubType?.equals("SetPoint", ignoreCase = true) == true ||
                SubType?.equals("Zone", ignoreCase = true) == true ||
                SubType?.contains("Thermostat", ignoreCase = true) == true ||
                !SetPoint.isNullOrBlank()
    }

    fun isBlinds(): Boolean {
        return SwitchType?.contains("Blinds", ignoreCase = true) == true ||
                SwitchType?.contains("Venetian", ignoreCase = true) == true
    }

    fun isSwitchOrLight(): Boolean {
        if (isThermostat() || isBlinds()) return false
        return Type.contains("Light", ignoreCase = true) ||
                Type.contains("Switch", ignoreCase = true) ||
                Type.contains("Scene", ignoreCase = true) ||
                Type.contains("Group", ignoreCase = true)
    }

    fun hasHistoryGraph(): Boolean {
        return isThermostat() ||
                Type.contains("Temp", ignoreCase = true) ||
                Type.contains("Humidity", ignoreCase = true) ||
                Type.contains("Usage", ignoreCase = true) ||
                Type.contains("General", ignoreCase = true) ||
                Data.contains("Watt", ignoreCase = true) ||
                Data.contains("kWh", ignoreCase = true)
    }

    fun getNumericSetpoint(): Float {
        SetPoint?.replace(",", ".")?.toFloatOrNull()?.let { return it }
        val regex = Regex("[-+]?[0-9]*\\.?[0-9]+")
        val match = regex.find(Data.replace(",", "."))
        return match?.value?.toFloatOrNull() ?: 21.0f
    }
}

val Context.dataStore by preferencesDataStore(name = "domoticz_wallpanel")

class PreferencesManager(private val context: Context) {
    private val gson = Gson()

    companion object {
        val SERVER_URL = stringPreferencesKey("server_url")
        val USERNAME = stringPreferencesKey("username")
        val PASSWORD = stringPreferencesKey("password")
        val CAMERA_SENSITIVITY = intPreferencesKey("camera_sensitivity")
        val AUTO_LOGIN = booleanPreferencesKey("auto_login")
        val DEVICE_ORDER = stringPreferencesKey("device_order_json")
        val TILE_CUSTOMIZATIONS = stringPreferencesKey("tile_customizations_json")
    }

    val serverUrl: Flow<String> = context.dataStore.data.map { it[SERVER_URL] ?: "http://192.168.1.100:8080" }
    val username: Flow<String> = context.dataStore.data.map { it[USERNAME] ?: "" }
    val password: Flow<String> = context.dataStore.data.map { it[PASSWORD] ?: "" }
    val cameraSensitivity: Flow<Int> = context.dataStore.data.map { it[CAMERA_SENSITIVITY] ?: 75 }
    val autoLogin: Flow<Boolean> = context.dataStore.data.map { it[AUTO_LOGIN] ?: false }

    val deviceOrder: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val json = prefs[DEVICE_ORDER] ?: return@map emptyList()
        runCatching {
            val type = object : TypeToken<List<String>>() {}.type
            gson.fromJson<List<String>>(json, type) ?: emptyList()
        }.getOrDefault(emptyList())
    }

    val tileCustomizations: Flow<Map<String, TileCustomization>> = context.dataStore.data.map { prefs ->
        val json = prefs[TILE_CUSTOMIZATIONS] ?: return@map emptyMap()
        runCatching {
            val type = object : TypeToken<Map<String, TileCustomization>>() {}.type
            gson.fromJson<Map<String, TileCustomization>>(json, type) ?: emptyMap()
        }.getOrDefault(emptyMap())
    }

    suspend fun saveCredentials(url: String, user: String, pass: String, sensitivity: Int) {
        context.dataStore.edit {
            it[SERVER_URL] = url
            it[USERNAME] = user
            it[PASSWORD] = pass
            it[CAMERA_SENSITIVITY] = sensitivity
            it[AUTO_LOGIN] = true
        }
    }

    suspend fun setAutoLogin(enabled: Boolean) {
        context.dataStore.edit { it[AUTO_LOGIN] = enabled }
    }

    suspend fun saveLayout(order: List<String>, customizations: Map<String, TileCustomization>) {
        context.dataStore.edit {
            it[DEVICE_ORDER] = gson.toJson(order)
            it[TILE_CUSTOMIZATIONS] = gson.toJson(customizations)
        }
    }
}
