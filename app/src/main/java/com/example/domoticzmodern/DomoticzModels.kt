package com.example.domoticzmodern

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import com.google.gson.annotations.JsonAdapter
import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.lang.reflect.Type

val ObsidianBg = Color(0xFF090D16)
val GlassSurface = Color(0x14FFFFFF)
val GlassBorder = Color(0x26FFFFFF)
val NeonCyan = Color(0xFF38BDF8)
val NeonAmber = Color(0xFFF59E0B)
val NeonMagenta = Color(0xFFEC4899)
val NeonEmerald = Color(0xFF10B981)
val NeonViolet = Color(0xFFA855F7)
val NeonCrimson = Color(0xFFEF4444)

class SafeFloatAdapter : JsonDeserializer<Float?> {
    override fun deserialize(json: JsonElement?, typeOfT: Type?, context: JsonDeserializationContext?): Float? {
        if (json == null || json.isJsonNull) return null
        return runCatching {
            if (json.isJsonPrimitive) {
                val str = json.asString.trim().replace(",", ".")
                if (str.isEmpty()) null else str.toFloatOrNull()
            } else null
        }.getOrNull()
    }
}

class SafeIntAdapter : JsonDeserializer<Int?> {
    override fun deserialize(json: JsonElement?, typeOfT: Type?, context: JsonDeserializationContext?): Int? {
        if (json == null || json.isJsonNull) return null
        return runCatching {
            if (json.isJsonPrimitive) {
                val str = json.asString.trim().replace(",", ".")
                if (str.isEmpty()) null else str.toFloatOrNull()?.toInt()
            } else null
        }.getOrNull()
    }
}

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
    val hidden: Boolean = false,
    val pageIndex: Int = 0
)

data class DomoticzResponse(
    @SerializedName("status") val status: String? = null,
    @SerializedName("result") val result: List<DomoticzDevice>? = null
)

data class DomoticzPlansResponse(
    @SerializedName("status") val status: String? = null,
    @SerializedName("result") val result: List<DomoticzPlan>? = null
)

data class DomoticzPlan(
    @SerializedName("idx") val idx: String = "",
    @SerializedName("Name") val Name: String = ""
)

data class DomoticzGraphResponse(
    @SerializedName("status") val status: String? = null,
    @SerializedName("result") val result: List<DomoticzGraphPoint>? = null
)

data class DomoticzGraphPoint(
    @SerializedName("d") val date: String? = null,
    @JsonAdapter(SafeFloatAdapter::class) @SerializedName("te") val temp: Float? = null,
    @JsonAdapter(SafeFloatAdapter::class) @SerializedName("hu") val humidity: Float? = null,
    @JsonAdapter(SafeFloatAdapter::class) @SerializedName("v") val value: Float? = null,
    @JsonAdapter(SafeFloatAdapter::class) @SerializedName("u") val usage: Float? = null,
    @JsonAdapter(SafeFloatAdapter::class) @SerializedName("se") val setpoint: Float? = null
)

data class DomoticzDevice(
    @SerializedName("idx") val idx: String = "",
    @SerializedName("Name") val Name: String = "Urządzenie",
    @SerializedName("Type") val Type: String = "",
    @SerializedName("SubType") val SubType: String? = null,
    @SerializedName("SwitchType") val SwitchType: String? = null,
    @SerializedName("Status") val Status: String? = null,
    @SerializedName("Data") val Data: String = "",
    @JsonAdapter(SafeFloatAdapter::class) @SerializedName("Temp") val Temp: Float? = null,
    @JsonAdapter(SafeFloatAdapter::class) @SerializedName("Humidity") val Humidity: Float? = null,
    @JsonAdapter(SafeIntAdapter::class) @SerializedName("Level") val Level: Int? = null,
    @SerializedName("SetPoint") val SetPoint: String? = null,
    @SerializedName("PlanID") val PlanID: String? = null,
    @SerializedName("PlanIDs") val PlanIDs: List<Int>? = null,
    @SerializedName("Favorite") val Favorite: Int = 0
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
        val PAGE_NAMES = stringPreferencesKey("page_names_json")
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

    val pageNames: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val json = prefs[PAGE_NAMES] ?: return@map listOf("Ekran 1", "Ekran 2", "Ekran 3")
        runCatching {
            val type = object : TypeToken<List<String>>() {}.type
            gson.fromJson<List<String>>(json, type)?.takeIf { it.isNotEmpty() } ?: listOf("Ekran 1", "Ekran 2", "Ekran 3")
        }.getOrDefault(listOf("Ekran 1", "Ekran 2", "Ekran 3"))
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

    suspend fun saveLayout(
        order: List<String>,
        customizations: Map<String, TileCustomization>,
        pages: List<String>
    ) {
        context.dataStore.edit {
            it[DEVICE_ORDER] = gson.toJson(order)
            it[TILE_CUSTOMIZATIONS] = gson.toJson(customizations)
            it[PAGE_NAMES] = gson.toJson(pages)
        }
    }
}
