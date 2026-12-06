package com.example.domoticzmodern

import android.util.Base64
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.Locale

interface DomoticzService {
    @GET("json.htm")
    suspend fun getDevices(
        @Query("type") type: String = "command",
        @Query("param") param: String = "getdevices",
        @Query("used") used: String = "true"
    ): DomoticzResponse

    @GET("json.htm")
    suspend fun getPlans(
        @Query("type") type: String = "command",
        @Query("param") param: String = "getplans",
        @Query("order") order: String = "name",
        @Query("used") used: String = "true"
    ): DomoticzPlansResponse

    @GET("json.htm")
    suspend fun getGraphData(
        @Query("type") type: String = "command",
        @Query("param") param: String = "graph",
        @Query("sensor") sensor: String,
        @Query("idx") idx: String,
        @Query("range") range: String = "day"
    ): DomoticzGraphResponse

    @GET("json.htm")
    suspend fun switchLight(
        @Query("type") type: String = "command",
        @Query("param") param: String = "switchlight",
        @Query("idx") idx: String,
        @Query("switchcmd") switchCmd: String,
        @Query("level") level: Int? = null
    ): DomoticzResponse

    @GET("json.htm")
    suspend fun setSetpoint(
        @Query("type") type: String = "command",
        @Query("param") param: String = "setsetpoint",
        @Query("idx") idx: String,
        @Query("setpoint") setpoint: String
    ): DomoticzResponse

    @GET("json.htm")
    suspend fun switchScene(
        @Query("type") type: String = "command",
        @Query("param") param: String = "switchscene",
        @Query("idx") idx: String,
        @Query("switchcmd") switchCmd: String = "Toggle"
    ): DomoticzResponse
}

object DomoticzClient {
    fun create(baseUrl: String, username: String, password: String): DomoticzService {
        val trimmed = baseUrl.trim()
        val withProtocol = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "http://$trimmed"
        val cleanUrl = if (withProtocol.endsWith("/")) withProtocol else "$withProtocol/"

        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val requestBuilder = chain.request().newBuilder()
            if (username.isNotEmpty() || password.isNotEmpty()) {
                val credentials = "$username:$password"
                val basicAuth = "Basic " + Base64.encodeToString(credentials.toByteArray(), Base64.NO_WRAP)
                requestBuilder.addHeader("Authorization", basicAuth)
            }
            chain.proceed(requestBuilder.build())
        }.build()

        return Retrofit.Builder()
            .baseUrl(cleanUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(DomoticzService::class.java)
    }

    fun formatSetpoint(temp: Float): String {
        return String.format(Locale.US, "%.1f", temp)
    }

    suspend fun fetchHistoryPoints(api: DomoticzService, device: DomoticzDevice): List<Float> {
        val sensorType = when {
            device.isThermostat() || device.Type.contains("Temp", true) || device.Type.contains("Humidity", true) -> "temp"
            device.Type.contains("Usage", true) || device.Data.contains("Watt", true) || device.Data.contains("kWh", true) -> "counter"
            else -> "Percentage"
        }

        val response = runCatching { api.getGraphData(sensor = sensorType, idx = device.idx, range = "day") }.getOrNull()
        val rawPoints = response?.result ?: return emptyList()

        return rawPoints.takeLast(24).mapNotNull { pt ->
            pt.temp ?: pt.setpoint ?: pt.usage ?: pt.value ?: pt.humidity
        }
    }
}
