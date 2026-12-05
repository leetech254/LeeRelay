package com.leetec.relay.database

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.leetec.relay.dtos.SmsMessage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class QueuedSms(val id: String, val recipient: String, val body: String, val order: Int)

/** Local-only SMS history and status store. No account, API key, or network is required. */
class LocalSmsStore private constructor(context: Context) : SQLiteOpenHelper(
    context.applicationContext, DB_NAME, null, DB_VERSION
) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE messages (
                id TEXT PRIMARY KEY,
                direction TEXT NOT NULL,
                sender TEXT,
                recipient TEXT,
                body TEXT NOT NULL,
                status TEXT NOT NULL,
                requested_at INTEGER NOT NULL,
                sent_at INTEGER,
                delivered_at INTEGER,
                received_at INTEGER,
                failed_at INTEGER,
                error_code TEXT,
                error_message TEXT,
                batch_id TEXT,
                queue_order INTEGER
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX messages_requested_at ON messages(requested_at DESC)")
        db.execSQL("CREATE INDEX messages_direction ON messages(direction)")
        db.execSQL("CREATE INDEX messages_batch_queue ON messages(batch_id, status, queue_order)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            listOf(
                "ALTER TABLE messages ADD COLUMN error_message TEXT",
                "ALTER TABLE messages ADD COLUMN batch_id TEXT",
                "ALTER TABLE messages ADD COLUMN queue_order INTEGER"
            ).forEach { statement ->
                try { db.execSQL(statement) } catch (_: Exception) { /* column already exists */ }
            }
            try { db.execSQL("CREATE INDEX messages_batch_queue ON messages(batch_id, status, queue_order)") } catch (_: Exception) { }
        }
    }

    @Synchronized
    fun insertOutgoing(recipient: String, body: String, id: String = UUID.randomUUID().toString()): String {
        val now = System.currentTimeMillis()
        writableDatabase.insertWithOnConflict(TABLE, null, ContentValues().apply {
            put("id", id); put("direction", "sent"); put("recipient", recipient)
            put("body", body); put("status", "QUEUED"); put("requested_at", now)
        }, SQLiteDatabase.CONFLICT_IGNORE)
        return id
    }

    @Synchronized
    fun insertOutgoingBatch(recipients: List<String>, body: String, batchId: String): Int {
        if (recipients.isEmpty()) return 0
        val db = writableDatabase
        var inserted = 0
        db.beginTransaction()
        try {
            recipients.forEachIndexed { index, recipient ->
                val values = ContentValues().apply {
                    put("id", UUID.randomUUID().toString())
                    put("direction", "sent")
                    put("recipient", recipient)
                    put("body", body)
                    put("status", "QUEUED")
                    put("requested_at", System.currentTimeMillis())
                    put("batch_id", batchId)
                    put("queue_order", index)
                }
                if (db.insert(TABLE, null, values) != -1L) inserted++
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return inserted
    }

    @Synchronized
    fun queuedBatch(batchId: String, limit: Int = 200): List<QueuedSms> {
        val result = ArrayList<QueuedSms>()
        readableDatabase.query(
            TABLE, arrayOf("id", "recipient", "body", "queue_order"),
            "batch_id = ? AND status = 'QUEUED'", arrayOf(batchId), null, null,
            "queue_order ASC", limit.toString()
        ).use { c ->
            while (c.moveToNext()) {
                result += QueuedSms(c.getString(0), c.getString(1), c.getString(2), c.getInt(3))
            }
        }
        return result
    }

    @Synchronized
    fun markSending(id: String): Boolean = writableDatabase.update(
        TABLE, ContentValues().apply { put("status", "SENDING") },
        "id = ? AND status = 'QUEUED'", arrayOf(id)
    ) > 0

    @Synchronized
    fun resetSendingBatch(batchId: String) {
        writableDatabase.update(
            TABLE, ContentValues().apply { put("status", "QUEUED") },
            "batch_id = ? AND status = 'SENDING'", arrayOf(batchId)
        )
    }

    @Synchronized
    fun failQueuedBatch(batchId: String, reason: String) {
        writableDatabase.update(
            TABLE,
            ContentValues().apply {
                put("status", "FAILED")
                put("error_message", reason)
                put("failed_at", System.currentTimeMillis())
            },
            "batch_id = ? AND status IN ('QUEUED', 'SENDING')",
            arrayOf(batchId)
        )
    }

    @Synchronized
    fun insertIncoming(sender: String?, body: String, receivedAt: Long, id: String = UUID.randomUUID().toString()): String {
        writableDatabase.insertWithOnConflict(TABLE, null, ContentValues().apply {
            put("id", id); put("direction", "received"); put("sender", sender)
            put("body", body); put("status", "RECEIVED"); put("requested_at", receivedAt.takeIf { it > 0 } ?: System.currentTimeMillis())
            put("received_at", receivedAt.takeIf { it > 0 } ?: System.currentTimeMillis())
        }, SQLiteDatabase.CONFLICT_IGNORE)
        return id
    }

    @Synchronized
    fun updateStatus(id: String?, status: String, sentAt: Long = 0, deliveredAt: Long = 0,
                     failedAt: Long = 0, errorCode: String? = null, errorMessage: String? = null) {
        if (id.isNullOrBlank()) return
        val db = writableDatabase
        val current = db.query(TABLE, arrayOf("status"), "id = ?", arrayOf(id), null, null, null).use {
            if (it.moveToFirst()) it.getString(0) else null
        }
        if (current == null || statusRank(status) >= statusRank(current)) db.update(TABLE, ContentValues().apply {
            put("status", status)
            if (sentAt > 0) put("sent_at", sentAt)
            if (deliveredAt > 0) put("delivered_at", deliveredAt)
            if (failedAt > 0) put("failed_at", failedAt)
            if (errorCode != null) put("error_code", errorCode)
            if (errorMessage != null) put("error_message", errorMessage)
        }, "id = ?", arrayOf(id))
    }

    @Synchronized
    fun markQueuedForRateLimitRetry(id: String?): Boolean {
        if (id.isNullOrBlank()) return false
        val db = writableDatabase
        val values = ContentValues().apply {
            put("status", "QUEUED")
            putNull("failed_at")
            putNull("error_code")
            put("error_message", "Automatic retry scheduled after the SIM/carrier cooldown.")
        }
        return db.update(TABLE, values, "id = ? AND status = 'FAILED' AND error_code = 'RATE_LIMIT'", arrayOf(id)) > 0
    }

    private fun statusRank(status: String): Int = when (status.uppercase(Locale.US)) {
        "QUEUED" -> 1
        "SENT" -> 2
        "DELIVERED" -> 3
        "DELIVERY_FAILED" -> 4
        "FAILED" -> 5
        else -> 0
    }

    @Synchronized
    fun errorMessage(id: String): String? {
        readableDatabase.query(TABLE, arrayOf("error_message"), "id = ?", arrayOf(id), null, null, null).use {
            return if (it.moveToFirst()) it.getString(0) else null
        }
    }

    @Synchronized
    fun list(filter: String = "all", limit: Int = 200, offset: Int = 0): List<SmsMessage> {
        val where = when (filter) {
            "sent" -> "direction = 'sent'"
            "received" -> "direction = 'received'"
            else -> "1 = 1"
        }
        val result = ArrayList<SmsMessage>()
        readableDatabase.query(TABLE, null, where, null, null, null, "requested_at DESC", "$limit OFFSET $offset").use { c ->
            val id = c.getColumnIndexOrThrow("id")
            val direction = c.getColumnIndexOrThrow("direction")
            val sender = c.getColumnIndexOrThrow("sender")
            val recipient = c.getColumnIndexOrThrow("recipient")
            val body = c.getColumnIndexOrThrow("body")
            val status = c.getColumnIndexOrThrow("status")
            val requested = c.getColumnIndexOrThrow("requested_at")
            val received = c.getColumnIndexOrThrow("received_at")
            val sent = c.getColumnIndexOrThrow("sent_at")
            val delivered = c.getColumnIndexOrThrow("delivered_at")
            val failed = c.getColumnIndexOrThrow("failed_at")
            val errorCode = c.getColumnIndexOrThrow("error_code")
            val errorMessage = c.getColumnIndexOrThrow("error_message")
            while (c.moveToNext()) {
                val isReceived = c.getString(direction) == "received"
                result += SmsMessage(
                    id = c.getString(id), message = c.getString(body), sender = c.getString(sender),
                    recipient = c.getString(recipient), requestedAt = iso(c.getLong(requested)),
                    receivedAt = time(c.getLong(received)), createdAt = iso(c.getLong(requested)),
                    status = c.getString(status), errorCode = c.getString(errorCode),
                    errorMessage = c.getString(errorMessage), direction = if (isReceived) "received" else "sent",
                    sentAt = time(c.getLong(sent)), deliveredAt = time(c.getLong(delivered)),
                    failedAt = time(c.getLong(failed))
                )
            }
        }
        return result
    }

    @Synchronized fun count(filter: String = "all"): Int {
        val where = when (filter) {
            "sent" -> "direction = 'sent'"
            "received" -> "direction = 'received'"
            else -> "1 = 1"
        }
        val args: Array<String>? = null
        readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE WHERE $where", args).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    private fun time(value: Long): String? = value.takeIf { it > 0 }?.let(::iso)
    private fun iso(value: Long): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).format(Date(value))

    companion object {
        private const val DB_NAME = "textbee_local_sms.db"
        private const val DB_VERSION = 2
        private const val TABLE = "messages"
        @Volatile private var instance: LocalSmsStore? = null
        fun get(context: Context): LocalSmsStore = instance ?: synchronized(this) {
            instance ?: LocalSmsStore(context).also { instance = it }
        }
    }
}
