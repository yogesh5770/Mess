package com.mess.app.owner.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object OneSignalApi {

    // IMPORTANT: Let's use the actual User app ID from the OneSignal screen screenshot
    private const val APP_ID = "f34fc067-2286-4b04-9314-c2e3d024105f"
    
    // REST API Key provided by the user
    private const val REST_API_KEY = "os_v2_app_6nh4azzcqzfqjeyuylr5ajaql77ughvjgdzuj5fpqzviswnl7uu3bjvdxf56odwvvu3dxp6tmivgcgzrdagvzjlfcalvksxrq2ip6rq"

    suspend fun sendPushNotification(targetUserId: String?, title: String, message: String) {
        withContext(Dispatchers.IO) {
            try {
                val url = URL("https://onesignal.com/api/v1/notifications")
                val con = url.openConnection() as HttpURLConnection
                con.useCaches = false
                con.doOutput = true
                con.doInput = true
                con.requestMethod = "POST"
                con.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                con.setRequestProperty("Authorization", "Basic $REST_API_KEY")
                con.setRequestProperty("Accept", "application/json")

                val json = JSONObject()
                json.put("app_id", APP_ID)

                if (targetUserId != null) {
                    // Send directly to the specified user who logged in with OneSignal.login(targetUserId)
                    json.put("include_aliases", JSONObject().put("external_id", JSONArray().put(targetUserId)))
                    json.put("target_channel", "push")
                } else {
                    // Send to everyone (e.g. general announcement)
                    json.put("included_segments", JSONArray().put("Subscribed Users"))
                }

                json.put("headings", JSONObject().put("en", title))
                json.put("contents", JSONObject().put("en", message))

                val strJsonBody = json.toString()

                val sendBytes = strJsonBody.toByteArray(Charsets.UTF_8)
                con.setFixedLengthStreamingMode(sendBytes.size)

                val outputStream = con.outputStream
                val writer = OutputStreamWriter(outputStream, "UTF-8")
                writer.write(strJsonBody)
                writer.flush()
                writer.close()
                outputStream.close()

                val httpResponse = con.responseCode
                // Just log or ignore response
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
