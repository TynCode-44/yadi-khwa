package com.yadikhwa.app.data.assets

import android.content.Context
import com.yadikhwa.app.data.model.ZikrItem
import org.json.JSONObject

class AzkarAssetLoader(private val context: Context) {

    @Volatile
    private var cachedList: List<ZikrItem>? = null

    fun loadAzkar(): List<ZikrItem> {
        cachedList?.let { return it }
        return synchronized(this) {
            cachedList?.let { return it }
            val jsonString = context.assets.open("azkar.json").bufferedReader().use { it.readText() }
            val root = JSONObject(jsonString)
            val array = root.getJSONArray("azkar")
            val items = ArrayList<ZikrItem>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                items.add(
                    ZikrItem(
                        id = obj.getString("id"),
                        order = obj.getInt("order"),
                        arabicPrompt = obj.getString("arabicPrompt"),
                        kurdishPrompt = obj.getString("kurdishPrompt"),
                        kurdishMeaning = obj.getString("kurdishMeaning"),
                        ttsArabic = obj.getString("ttsArabic"),
                        audioResCkb = obj.getString("audioResCkb"),
                        audioResAr = obj.getString("audioResAr"),
                        defaultEnabled = obj.optBoolean("defaultEnabled", true),
                        isLong = obj.optBoolean("isLong", false),
                        isCustom = false
                    )
                )
            }
            val sorted = items.sortedBy { it.order }
            cachedList = sorted
            sorted
        }
    }
}
