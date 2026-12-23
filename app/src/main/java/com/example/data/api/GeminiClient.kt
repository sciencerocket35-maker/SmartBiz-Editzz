package com.example.data.api

import android.util.Log
import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

object GeminiClient {
    private const val TAG = "GeminiClient"
    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    // Since we want to send requests to gemini-3.5-flash
    suspend fun performSmartEdit(
        originalText: String,
        instruction: String
    ): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            Log.e(TAG, "API Key is missing or default placeholder!")
            return@withContext "Error: Gemini API Key not configured. Please add GEMINI_API_KEY in the AI Studio Secrets panel."
        }

        val prompt = """
            Original Document Content:
            \"\"\"
            $originalText
            \"\"\"
            
            Requested Smart Correction / Edit Action:
            $instruction
            
            IMPORTANT DIRECTIVE: Return ONLY the exact, complete edited document text. Do not provide any introduction, wrap-up notes, markdown ``` blocks (unless part of the document), or commentary. Begin immediately with the edited content.
        """.trimIndent()

        // Build the JSON body manually to be robust and lightweight
        val jsonRequest = """
            {
               "contents": [
                  {
                     "parts": [
                        {
                           "text": ${escapeJsonString(prompt)}
                        }
                     ]
                  }
               ],
               "systemInstruction": {
                  "parts": [
                     {
                        "text": "You are SmartBiz editz, a precise documents utility. You rewrite, translate, edit, adjust grammar or format document text exactly as instructed. You NEVER explain your edits; you ONLY output the modified product."
                     }
                  ]
               }
            }
        """.trimIndent()

        val mediaType = "application/json; charset=utf-8".toMediaType()
        val requestBody = jsonRequest.toRequestBody(mediaType)
        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=$apiKey"

        val request = Request.Builder()
            .url(url)
            .post(requestBody)
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val bodyString = response.body?.string()
                if (!response.isSuccessful || bodyString == null) {
                    Log.e(TAG, "API Error: Code ${response.code} - Body: $bodyString")
                    return@withContext "Edit failed. Server returned error: ${response.message} (Code: ${response.code})"
                }

                // Extact text the bulletproof way without complex nested models
                val text = extractTextFromJson(bodyString)
                if (text != null) {
                    text.trim()
                } else {
                    Log.e(TAG, "Parsing error from response: $bodyString")
                    "Edit completed but result could not be parsed. Raw response: $bodyString"
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Network exception during Gemini call", e)
            "Connectivity Error: ${e.localizedMessage ?: "No details available."}"
        }
    }

    private fun escapeJsonString(str: String): String {
        return Moshi.Builder().build().adapter(String::class.java).toJson(str)
    }

    private fun extractTextFromJson(json: String): String? {
        return try {
            // Safe manual parsing to prevent any Moshi type mismatch on dynamic previews
            val moshiAdapter = moshi.adapter(Map::class.java)
            val root = moshiAdapter.fromJson(json) as? Map<*, *>
            val candidates = root?.get("candidates") as? List<*>
            val firstCandidate = candidates?.firstOrNull() as? Map<*, *>
            val content = firstCandidate?.get("content") as? Map<*, *>
            val parts = content?.get("parts") as? List<*>
            val firstPart = parts?.firstOrNull() as? Map<*, *>
            firstPart?.get("text") as? String
        } catch (e: Exception) {
            Log.e(TAG, "Failed parsing JSON", e)
            null
        }
    }
}
