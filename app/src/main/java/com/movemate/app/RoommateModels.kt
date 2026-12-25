
package com.movemate.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class MoveMateRoommate(
    val id: String,
    val name: String
)

data class MoveMateItem(
    val id: String,
    val name: String,
    val packed: Boolean,
    val ownerId: String
) {
    val isShared: Boolean
        get() = ownerId == MoveMateStore.SHARED_OWNER
}

data class MoveMateSnapshot(
    val roommates: MutableList<MoveMateRoommate>,
    val items: MutableList<MoveMateItem>,
    val selectedRoommateId: String
)

object MoveMateStore {

    const val SHARED_OWNER = "shared"

    private const val PREFS = "movemate_store"
    private const val ROOMMATES_KEY = "roommates_v2"
    private const val ITEMS_KEY = "items_v2"
    private const val SELECTED_KEY = "selected_roommate"

    fun load(context: Context): MoveMateSnapshot {

        val prefs = context.getSharedPreferences(
            PREFS,
            Context.MODE_PRIVATE
        )

        val roommates = mutableListOf<MoveMateRoommate>()

        try {
            val array = JSONArray(
                prefs.getString(ROOMMATES_KEY, "[]")
            )

            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)

                roommates.add(
                    MoveMateRoommate(
                        obj.optString("id"),
                        obj.optString("name")
                    )
                )
            }
        } catch (_: Exception) {
            roommates.clear()
        }

        if (roommates.isEmpty()) {
            roommates.add(
                MoveMateRoommate("me", "Me")
            )
        }

        val items = mutableListOf<MoveMateItem>()
        val savedV2 = prefs.getString(ITEMS_KEY, null)

        try {
            val array = JSONArray(
                savedV2 ?: prefs.getString("items", "[]")
            )

            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)

                items.add(
                    MoveMateItem(
                        obj.optString(
                            "id",
                            UUID.randomUUID().toString()
                        ),
                        obj.optString("name", "Unnamed item"),
                        obj.optBoolean("packed", false),
                        obj.optString(
                            "ownerId",
                            roommates.first().id
                        )
                    )
                )
            }
        } catch (_: Exception) {
            items.clear()
        }

        val selected = prefs.getString(
            SELECTED_KEY,
            roommates.first().id
        ) ?: roommates.first().id

        val validSelected = roommates.any {
            it.id == selected
        }

        val snapshot = MoveMateSnapshot(
            roommates,
            items,
            if (validSelected) selected else roommates.first().id
        )

        save(context, snapshot)

        return snapshot
    }

    fun save(
        context: Context,
        snapshot: MoveMateSnapshot
    ) {
        val roommatesArray = JSONArray()

        snapshot.roommates.forEach {
            roommatesArray.put(
                JSONObject().apply {
                    put("id", it.id)
                    put("name", it.name)
                }
            )
        }

        val itemsArray = JSONArray()

        snapshot.items.forEach {
            itemsArray.put(
                JSONObject().apply {
                    put("id", it.id)
                    put("name", it.name)
                    put("packed", it.packed)
                    put("ownerId", it.ownerId)
                }
            )
        }

        context.getSharedPreferences(
            PREFS,
            Context.MODE_PRIVATE
        ).edit()
            .putString(ROOMMATES_KEY, roommatesArray.toString())
            .putString(ITEMS_KEY, itemsArray.toString())
            .putString(SELECTED_KEY, snapshot.selectedRoommateId)
            .apply()
    }

    fun newId(): String =
        UUID.randomUUID().toString()
}
