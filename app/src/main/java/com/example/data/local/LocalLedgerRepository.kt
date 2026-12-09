package com.example.data.local

import com.example.data.Client
import com.example.data.LedgerFormatters
import com.example.data.LedgerTransaction
import com.example.data.ScannedLedgerEntry
import com.example.data.TransactionType
import com.example.importer.ExcelLedgerRow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

class LocalLedgerRepository(
    private val dao: LedgerDao
) {
    fun observeClients(): Flow<List<Client>> =
        dao.observeClients().map { list -> list.map { it.toDomain() } }

    fun observeTransactions(): Flow<List<LedgerTransaction>> =
        dao.observeTransactions().map { list -> list.map { it.toDomain() } }

    suspend fun getAllClientsOnce(): List<Client> =
        dao.getAllClientsOnce().map { it.toDomain() }

    suspend fun getAllTransactionsOnce(): List<LedgerTransaction> =
        dao.getAllTransactionsOnce().map { it.toDomain() }

    suspend fun addTransaction(
        clientName: String,
        type: TransactionType,
        amount: Double,
        displayDate: String,
        note: String?,
        source: String
    ): Result<Unit> {
        val cleanName = clientName.trim()
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_NOTE_LENGTH)
        val cleanDate = displayDate.trim().take(MAX_DATE_LENGTH)
        return try {
            require(cleanName.isNotEmpty() && cleanName.length <= MAX_NAME_LENGTH) {
                "اسم العميل يجب أن يكون بين 1 و $MAX_NAME_LENGTH حرف."
            }
            require(amount > 0.0 && amount <= MAX_AMOUNT && !amount.isNaN()) {
                "الرجاء إدخال مبلغ صحيح أكبر من 0."
            }
            require(cleanDate.isNotEmpty()) {
                "التاريخ غير صالح."
            }

            val now = System.currentTimeMillis()
            val existingClients = dao.getAllClientsOnce()
            val existing = existingClients.firstOrNull {
                it.name.trim().equals(cleanName, ignoreCase = true)
            }

            val clientId: String
            val newClient: ClientEntity?
            if (existing != null) {
                clientId = existing.id
                newClient = null
            } else {
                clientId = UUID.randomUUID().toString()
                newClient = ClientEntity(
                    id = clientId,
                    name = cleanName,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            }

            val tx = TransactionEntity(
                id = UUID.randomUUID().toString(),
                clientId = clientId,
                type = type.value,
                amount = amount,
                displayDate = cleanDate,
                note = cleanNote,
                source = source,
                createdAtMillis = now,
                updatedAtMillis = now
            )

            dao.insertClientAndTransaction(
                client = newClient,
                touchClientId = existing?.id,
                transaction = tx
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addBatchEntries(
        entries: List<ScannedLedgerEntry>,
        displayDate: String,
        source: String
    ): Result<Int> {
        return try {
            val validEntries = entries.filter {
                it.clientName.trim().isNotEmpty() &&
                    it.amount > 0.0 &&
                    it.amount <= MAX_AMOUNT &&
                    !it.amount.isNaN()
            }
            require(validEntries.isNotEmpty()) { "لا توجد حركات صالحة للحفظ." }

            val cleanDate = displayDate.trim().take(MAX_DATE_LENGTH)
            val baseTime = System.currentTimeMillis()
            val knownClientIds = dao.getAllClientsOnce()
                .associate { it.name.trim().lowercase(Locale.ROOT) to it.id }
                .toMutableMap()

            val newClients = mutableListOf<ClientEntity>()
            val newTransactions = mutableListOf<TransactionEntity>()

            validEntries.forEachIndexed { idx, entry ->
                val cleanName = entry.clientName.trim().take(MAX_NAME_LENGTH)
                val normalized = cleanName.lowercase(Locale.ROOT)
                var clientId = knownClientIds[normalized]
                if (clientId == null) {
                    clientId = UUID.randomUUID().toString()
                    knownClientIds[normalized] = clientId
                    newClients.add(
                        ClientEntity(
                            id = clientId,
                            name = cleanName,
                            createdAtMillis = baseTime + idx,
                            updatedAtMillis = baseTime + idx
                        )
                    )
                }

                val cleanNote = entry.note?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_NOTE_LENGTH)
                newTransactions.add(
                    TransactionEntity(
                        id = UUID.randomUUID().toString(),
                        clientId = clientId,
                        type = entry.type.value,
                        amount = entry.amount,
                        displayDate = cleanDate,
                        note = cleanNote,
                        source = source,
                        createdAtMillis = baseTime + idx,
                        updatedAtMillis = baseTime + idx
                    )
                )
            }

            dao.insertBatch(newClients, newTransactions)
            Result.success(newTransactions.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importExcelRows(clientName: String, rows: List<ExcelLedgerRow>): Result<Int> {
        return try {
            val cleanName = clientName.trim().take(MAX_NAME_LENGTH)
            require(cleanName.isNotEmpty()) { "اسم الحساب مطلوب." }
            require(rows.isNotEmpty()) { "لا توجد حركات للاستيراد." }

            val clients = dao.getAllClientsOnce()
            val existingClient = clients.firstOrNull {
                it.name.trim().equals(cleanName, ignoreCase = true)
            }
            val existingIds = dao.getAllTransactionsOnce().map { it.id }.toSet()
            val clientId = existingClient?.id ?: UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            val newTransactions = rows.mapIndexedNotNull { index, row ->
                val stableId = UUID.nameUUIDFromBytes(
                    "excel-ledger:$cleanName:${row.sourceId}".toByteArray(Charsets.UTF_8)
                ).toString()
                if (stableId in existingIds) return@mapIndexedNotNull null
                val normalizedType = row.sourceType.trim()
                val type = when {
                    normalizedType.contains("منصرف") || normalizedType.contains("سحب") ||
                        normalizedType.equals("debit", true) || normalizedType.equals("debt", true) ->
                        TransactionType.DEBT
                    normalizedType.contains("واصل") || normalizedType.contains("سداد") ||
                        normalizedType.equals("payment", true) || normalizedType.equals("credit", true) ->
                        TransactionType.PAYMENT
                    else -> throw IllegalArgumentException(
                        "نوع الحركة غير معروف في الصف المرتبط بالمعرف ${row.sourceId}: $normalizedType"
                    )
                }
                require(row.amount > 0.0 && row.amount <= MAX_AMOUNT && !row.amount.isNaN()) {
                    "مبلغ غير صالح للمعرف ${row.sourceId}."
                }
                TransactionEntity(
                    id = stableId,
                    clientId = clientId,
                    type = type.value,
                    amount = row.amount,
                    displayDate = row.displayDate.trim().take(MAX_DATE_LENGTH),
                    note = row.description.trim().takeIf { it.isNotEmpty() }?.take(MAX_NOTE_LENGTH),
                    source = LedgerTransaction.SOURCE_IMPORT,
                    createdAtMillis = now + index,
                    updatedAtMillis = now + index
                )
            }

            if (newTransactions.isNotEmpty()) {
                val newClient = if (existingClient == null) {
                    ClientEntity(
                        id = clientId,
                        name = cleanName,
                        createdAtMillis = now,
                        updatedAtMillis = now
                    )
                } else null
                dao.insertBatch(listOfNotNull(newClient), newTransactions)
            }
            Result.success(newTransactions.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun renameClient(clientId: String, newName: String): Result<Unit> {
        val cleanName = newName.trim()
        return try {
            require(clientId.isNotBlank()) { "معرف العميل غير صالح." }
            require(cleanName.isNotEmpty() && cleanName.length <= MAX_NAME_LENGTH) {
                "اسم العميل يجب أن يكون بين 1 و $MAX_NAME_LENGTH حرف."
            }
            dao.renameClient(clientId, cleanName, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateTransaction(
        transactionId: String,
        type: TransactionType,
        amount: Double,
        note: String?,
        displayDate: String
    ): Result<Unit> {
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_NOTE_LENGTH)
        return try {
            require(transactionId.isNotBlank()) { "معرف الحركة غير صالح." }
            require(amount > 0.0 && amount <= MAX_AMOUNT && !amount.isNaN()) {
                "الرجاء إدخال مبلغ صحيح أكبر من 0."
            }
            val cleanDate = displayDate.trim().take(MAX_DATE_LENGTH)
            require(cleanDate.isNotEmpty()) { "التاريخ غير صالح." }
            dao.updateTransaction(
                transactionId = transactionId,
                type = type.value,
                amount = amount,
                note = cleanNote,
                displayDate = cleanDate,
                updatedAtMillis = System.currentTimeMillis()
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(transactionId: String): Result<Unit> {
        return try {
            require(transactionId.isNotBlank()) { "معرف الحركة غير صالح." }
            dao.deleteTransactionById(transactionId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteClientAndTransactions(clientId: String): Result<Unit> {
        return try {
            require(clientId.isNotBlank()) { "معرف العميل غير صالح." }
            dao.deleteClientAndTransactions(clientId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importJsonBackup(jsonString: String): Result<Int> {
        return try {
            val root = JSONObject(jsonString)
            val baseTime = System.currentTimeMillis()
            val knownClientIds = dao.getAllClientsOnce()
                .associate { it.name.trim().lowercase(Locale.ROOT) to it.id }
                .toMutableMap()

            val newClients = mutableListOf<ClientEntity>()
            val newTransactions = mutableListOf<TransactionEntity>()
            var offset = 0L

            val keys = root.keys()
            while (keys.hasNext()) {
                val rawName = keys.next().trim().take(MAX_NAME_LENGTH)
                if (rawName.isEmpty()) continue
                val txArray = root.optJSONArray(rawName) ?: continue

                val normalized = rawName.lowercase(Locale.ROOT)
                var clientId = knownClientIds[normalized]
                if (clientId == null) {
                    clientId = UUID.randomUUID().toString()
                    knownClientIds[normalized] = clientId
                    newClients.add(
                        ClientEntity(
                            id = clientId,
                            name = rawName,
                            createdAtMillis = baseTime + offset,
                            updatedAtMillis = baseTime + offset
                        )
                    )
                }

                for (i in 0 until txArray.length()) {
                    val obj = txArray.optJSONObject(i) ?: continue
                    val amount = obj.optDouble("amount", 0.0)
                    if (amount <= 0.0 || amount > MAX_AMOUNT || amount.isNaN()) continue
                    val type = TransactionType.fromValue(obj.optString("type", "debt"))
                    val date = obj.optString("date").takeIf { it.isNotBlank() }
                        ?: obj.optString("displayDate").takeIf { it.isNotBlank() }
                        ?: LedgerFormatters.formatArabicDayAndDate()
                    val note = obj.optString("note").trim().takeIf { it.isNotEmpty() }?.take(MAX_NOTE_LENGTH)

                    newTransactions.add(
                        TransactionEntity(
                            id = UUID.randomUUID().toString(),
                            clientId = clientId,
                            type = type.value,
                            amount = amount,
                            displayDate = date.take(MAX_DATE_LENGTH),
                            note = note,
                            source = LedgerTransaction.SOURCE_IMPORT,
                            createdAtMillis = baseTime + offset,
                            updatedAtMillis = baseTime + offset
                        )
                    )
                    offset++
                }
            }

            require(newTransactions.isNotEmpty()) {
                "لم يتم العثور على حركات صالحة في ملف النسخة الاحتياطية."
            }

            dao.insertBatch(newClients, newTransactions)
            Result.success(newTransactions.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun mergeCloudLedger(
        cloudClients: List<Client>,
        cloudTransactions: List<LedgerTransaction>
    ): Result<Int> {
        return try {
            val existingClients = dao.getAllClientsOnce()
            val existingClientIds = existingClients.map { it.id }.toSet()
            val existingNamesToIds = existingClients
                .associate { it.name.trim().lowercase(Locale.ROOT) to it.id }
                .toMutableMap()
            val existingTxIds = dao.getAllTransactionsOnce().map { it.id }.toSet()

            val clientsToInsert = mutableListOf<ClientEntity>()
            val cloudClientIdToLocalId = mutableMapOf<String, String>()

            for (client in cloudClients) {
                val cleanName = client.name.trim().take(MAX_NAME_LENGTH)
                if (cleanName.isEmpty()) continue
                val normalized = cleanName.lowercase(Locale.ROOT)
                val existingById = client.id.takeIf { it in existingClientIds }
                val existingByName = existingNamesToIds[normalized]
                val targetId = existingById ?: existingByName ?: client.id
                cloudClientIdToLocalId[client.id] = targetId

                if (existingById == null && existingByName == null) {
                    existingNamesToIds[normalized] = targetId
                    val created = client.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                    val updated = client.updatedAt?.toDate()?.time ?: created
                    clientsToInsert.add(
                        ClientEntity(
                            id = targetId,
                            name = cleanName,
                            createdAtMillis = created,
                            updatedAtMillis = updated
                        )
                    )
                }
            }

            val txsToInsert = mutableListOf<TransactionEntity>()
            for (tx in cloudTransactions) {
                if (tx.id in existingTxIds) continue
                val localClientId = cloudClientIdToLocalId[tx.clientId] ?: continue
                if (tx.amount <= 0.0 || tx.amount > MAX_AMOUNT || tx.amount.isNaN()) continue
                val created = tx.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                val updated = tx.updatedAt?.toDate()?.time ?: created
                txsToInsert.add(
                    TransactionEntity(
                        id = tx.id,
                        clientId = localClientId,
                        type = TransactionType.fromValue(tx.type).value,
                        amount = tx.amount,
                        displayDate = tx.displayDate.ifBlank { LedgerFormatters.formatArabicDayAndDate() }
                            .take(MAX_DATE_LENGTH),
                        note = tx.note?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_NOTE_LENGTH),
                        source = tx.source.ifBlank { LedgerTransaction.SOURCE_IMPORT },
                        createdAtMillis = created,
                        updatedAtMillis = updated
                    )
                )
            }

            dao.insertBatch(clientsToInsert, txsToInsert)
            Result.success(txsToInsert.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private companion object {
        const val MAX_NAME_LENGTH = 100
        const val MAX_NOTE_LENGTH = 200
        const val MAX_DATE_LENGTH = 80
        const val MAX_AMOUNT = 100_000_000.0
    }
}
