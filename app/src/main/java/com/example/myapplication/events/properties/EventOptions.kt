package com.example.myapplication.events.properties

import android.content.Context
import org.json.JSONObject

data class EventOptions(
    val venues: List<String> = emptyList(),
    val categories: List<String> = emptyList(),
    val activityTypes: List<String> = emptyList()
) {
    companion object {
        private const val FILE_NAME = "event_options.json"

        private var loadedOptions: EventOptions? = null

        /**
         * Reads the venues, categories and activity types from event_options.json in the app's assets.
         * The file is only read once, later calls give back the same options.
         *
         * @param context Used to open the app's assets.
         * @return The options, or empty lists if the file can't be read.
         */
        fun load(context: Context): EventOptions {
            val alreadyLoaded = loadedOptions
            if (alreadyLoaded != null) {
                return alreadyLoaded
            }

            try {
                val inputStream = context.assets.open(FILE_NAME)
                val text = inputStream.bufferedReader().readText()
                inputStream.close()

                val options = fromJson(text)
                loadedOptions = options
                return options
            } catch (e: Exception) {
                print("Error: $e")
                return EventOptions()
            }
        }

        /**
         * Turns the text of event_options.json into options.
         *
         * @param text The JSON text, with venues, categories and activityTypes lists.
         * @return The options, with an empty list for any list that is missing.
         */
        fun fromJson(text: String): EventOptions {
            val json = JSONObject(text)
            return EventOptions(
                venues = readList(json, "venues"),
                categories = readList(json, "categories"),
                activityTypes = readList(json, "activityTypes")
            )
        }

        // One list of text from the JSON, or an empty list if it is not there
        private fun readList(json: JSONObject, name: String): List<String> {
            val list = mutableListOf<String>()
            val array = json.optJSONArray(name) ?: return list
            for (index in 0 until array.length()) {
                list.add(array.getString(index))
            }
            return list
        }
    }
}
