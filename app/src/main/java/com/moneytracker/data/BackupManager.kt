package com.moneytracker.data

import com.moneytracker.data.entity.Budget
import com.moneytracker.data.entity.Category
import com.moneytracker.data.entity.Direction
import com.moneytracker.data.entity.TransactionEntity
import org.json.JSONArray
import org.json.JSONObject

/**
 * Serializes the user's financial data (categories, budgets, transactions) to/from a single JSON
 * document for on-device backup and restore. Pure Kotlin + org.json (bundled with Android) — no
 * network, no third-party dependency. IDs are preserved so category references stay valid.
 */
object BackupManager {

    private const val FORMAT_VERSION = 1

    data class Backup(
        val categories: List<Category>,
        val budgets: List<Budget>,
        val transactions: List<TransactionEntity>,
    )

    fun toJson(categories: List<Category>, budgets: List<Budget>, transactions: List<TransactionEntity>): String {
        val root = JSONObject()
        root.put("formatVersion", FORMAT_VERSION)
        root.put("exportedAt", System.currentTimeMillis())

        root.put("categories", JSONArray().apply {
            categories.forEach {
                put(
                    JSONObject()
                        .put("id", it.id)
                        .put("name", it.name)
                        .put("icon", it.icon)
                        .put("color", it.color),
                )
            }
        })

        root.put("budgets", JSONArray().apply {
            budgets.forEach {
                put(JSONObject().put("categoryId", it.categoryId).put("monthlyLimit", it.monthlyLimit))
            }
        })

        root.put("transactions", JSONArray().apply {
            transactions.forEach { t ->
                put(
                    JSONObject()
                        .put("id", t.id)
                        .put("amount", t.amount)
                        .put("direction", t.direction.name)
                        .put("counterparty", t.counterparty)
                        .put("categoryId", t.categoryId ?: JSONObject.NULL)
                        .put("sourceApp", t.sourceApp)
                        .put("accountHint", t.accountHint ?: JSONObject.NULL)
                        .put("timestamp", t.timestamp)
                        .put("rawNotificationText", t.rawNotificationText)
                        .put("note", t.note ?: JSONObject.NULL),
                )
            }
        })
        return root.toString(2)
    }

    /** Parses a backup document. Throws on malformed input; callers should wrap in runCatching. */
    fun fromJson(json: String): Backup {
        val root = JSONObject(json)

        val categories = root.optJSONArray("categories").objects().map { o ->
            Category(
                id = o.getLong("id"),
                name = o.getString("name"),
                icon = o.optString("icon", "🏷️"),
                color = o.optLong("color", 0xFF8A7CFF),
            )
        }

        val budgets = root.optJSONArray("budgets").objects().map { o ->
            Budget(categoryId = o.getLong("categoryId"), monthlyLimit = o.getDouble("monthlyLimit"))
        }

        val transactions = root.optJSONArray("transactions").objects().map { o ->
            TransactionEntity(
                id = o.getLong("id"),
                amount = o.getDouble("amount"),
                direction = Direction.valueOf(o.getString("direction")),
                counterparty = o.getString("counterparty"),
                categoryId = if (o.isNull("categoryId")) null else o.getLong("categoryId"),
                sourceApp = o.optString("sourceApp", "manual"),
                accountHint = if (o.isNull("accountHint")) null else o.optString("accountHint"),
                timestamp = o.getLong("timestamp"),
                rawNotificationText = o.optString("rawNotificationText", ""),
                note = if (o.isNull("note")) null else o.optString("note"),
            )
        }
        return Backup(categories, budgets, transactions)
    }

    private fun JSONArray?.objects(): List<JSONObject> {
        if (this == null) return emptyList()
        return (0 until length()).map { getJSONObject(it) }
    }
}
