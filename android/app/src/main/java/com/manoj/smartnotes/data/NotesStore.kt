package com.manoj.smartnotes.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Local, on-device note storage — the Android counterpart of the web app's
 * localStorage store. Notes live in a single JSON file in the app's private
 * files directory: they never leave the device by themselves, and in
 * on-device inference mode the note text never leaves the device at all.
 *
 * On first run the store is seeded with the same two sample notes as the
 * web version, so judges see identical content on both platforms.
 */
class NotesStore(context: Context) {

    private val file: File = File(context.filesDir, FILE_NAME)

    fun load(): MutableList<Note> {
        val parsed = readFromDisk()
        if (parsed != null) return parsed
        val seeded = sampleNotes().toMutableList()
        writeToDisk(seeded)
        return seeded
    }

    fun save(notes: List<Note>) {
        writeToDisk(notes)
    }

    private fun readFromDisk(): MutableList<Note>? {
        if (!file.exists()) return null
        return try {
            val array = JSONArray(file.readText())
            val out = mutableListOf<Note>()
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                out += Note(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    body = o.optString("body"),
                    updated = o.optLong("updated"),
                )
            }
            out
        } catch (e: Exception) {
            null // corrupted store → fall through to samples, like the web app
        }
    }

    private fun writeToDisk(notes: List<Note>) {
        val array = JSONArray()
        for (n in notes) {
            array.put(
                JSONObject()
                    .put("id", n.id)
                    .put("title", n.title)
                    .put("body", n.body)
                    .put("updated", n.updated)
            )
        }
        // Write-then-rename keeps the store intact if the app dies mid-write.
        val tmp = File(file.parentFile, "$FILE_NAME.tmp")
        tmp.writeText(array.toString())
        tmp.renameTo(file)
    }

    companion object {
        private const val FILE_NAME = "smartnotes.notes.v1.json"

        /** The exact sample notes the web version preloads on first run. */
        fun sampleNotes(): List<Note> {
            val now = System.currentTimeMillis()
            return listOf(
                Note(
                    id = "sample-1",
                    title = "Team meeting — Nov 25",
                    body = "Marketing launch moves to Dec 12 because the landing page is not ready. Priya owns the new page and needs the final screenshots by Friday. Budget: we agreed to shift 2,000 from ads to video production. Rahul will check with the vendor about the invoice — it was due last week and still has not arrived. Next review meeting is on Monday at 10:30. Everyone must bring their updated numbers.",
                    updated = now,
                ),
                Note(
                    id = "sample-2",
                    title = "Ideas for the winter trip",
                    body = "Thinking of 4 days in the hills in January. Options: Manali (snow, long drive), Shimla (easier, less snow), or Kasol (quiet, good cafes). Need to book trains before prices go up. Packing: heavy jacket, gloves, power bank, medicines. Budget target is 15,000 per person including stay and food. Ask Neha if she wants to join — she mentioned leave around Jan 15.",
                    updated = now,
                ),
            )
        }
    }
}
