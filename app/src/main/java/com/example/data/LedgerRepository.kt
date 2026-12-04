package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

class LedgerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = com.google.firebase.Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً.")
        check(uid == expectedUserId) { "تغير الحساب المسجل، يرجى إعادة المحاولة." }
        return uid
    }

    fun observeClients(userId: String): Flow<List<Client>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/clients"
        emitAll(
            db.collection("users").document(userId).collection("clients")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Client::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeTransactions(userId: String): Flow<List<LedgerTransaction>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/transactions"
        emitAll(
            db.collection("users").document(userId).collection("transactions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LedgerTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addTransaction(
        userId: String,
        clientName: String,
        type: TransactionType,
        amount: Double,
        displayDate: String,
        note: String?,
        source: String,
        existingClients: List<Client>
    ): Result<Unit> {
        val cleanName = clientName.trim()
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_NOTE_LENGTH)
        val cleanDate = displayDate.trim().take(MAX_DATE_LENGTH)
        val path = "users/$userId/transactions"
        return try {
            val uid = requireUserId(userId)
            require(cleanName.isNotEmpty() && cleanName.length <= MAX_NAME_LENGTH) {
                "اسم العميل يجب أن يكون بين 1 و $MAX_NAME_LENGTH حرف."
            }
            require(amount > 0.0 && amount <= MAX_AMOUNT) {
                "الرجاء إدخال مبلغ صحيح أكبر من 0."
            }
            require(cleanDate.isNotEmpty()) {
                "التاريخ غير صالح."
            }

            val clientsCollection = db.collection("users").document(uid).collection("clients")
            val txCollection = db.collection("users").document(uid).collection("transactions")

            val existing = existingClients.firstOrNull {
                it.name.trim().equals(cleanName, ignoreCase = true)
            }

            val batch = db.batch()
            val clientId: String
            if (existing != null) {
                clientId = existing.id
                batch.update(
                    clientsCollection.document(clientId),
                    mapOf("updatedAt" to FieldValue.serverTimestamp())
                )
            } else {
                val newClientRef = clientsCollection.document()
                clientId = newClientRef.id
                batch.set(
                    newClientRef,
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val txRef = txCollection.document()
            val txPayload = buildMap<String, Any> {
                put("userId", uid)
                put("clientId", clientId)
                put("type", type.value)
                put("amount", amount)
                put("displayDate", cleanDate)
                if (cleanNote != null) put("note", cleanNote)
                put("source", source)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            batch.set(txRef, txPayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addBatchEntries(
        userId: String,
        entries: List<ScannedLedgerEntry>,
        displayDate: String,
        source: String,
        existingClients: List<Client>
    ): Result<Int> {
        val path = "users/$userId/transactions"
        return try {
            val uid = requireUserId(userId)
            val validEntries = entries.filter {
                it.clientName.trim().isNotEmpty() && it.amount > 0.0 && it.amount <= MAX_AMOUNT
            }
            require(validEntries.isNotEmpty()) { "لا توجد حركات صالحة للحفظ." }

            val clientsCollection = db.collection("users").document(uid).collection("clients")
            val txCollection = db.collection("users").document(uid).collection("transactions")
            val cleanDate = displayDate.trim().take(MAX_DATE_LENGTH)

            val knownClientIds = existingClients
                .associate { it.name.trim().lowercase(Locale.ROOT) to it.id }
                .toMutableMap()

            val operations = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()

            for (entry in validEntries) {
                val cleanName = entry.clientName.trim().take(MAX_NAME_LENGTH)
                val normalized = cleanName.lowercase(Locale.ROOT)
                var clientId = knownClientIds[normalized]

                if (clientId == null) {
                    val newClientRef = clientsCollection.document()
                    clientId = newClientRef.id
                    knownClientIds[normalized] = clientId
                    operations.add { batch ->
                        batch.set(
                            newClientRef,
                            mapOf(
                                "userId" to uid,
                                "name" to cleanName,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                val finalClientId = clientId
                val cleanNote = entry.note?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_NOTE_LENGTH)
                val txRef = txCollection.document()
                val txPayload = buildMap<String, Any> {
                    put("userId", uid)
                    put("clientId", finalClientId)
                    put("type", entry.type.value)
                    put("amount", entry.amount)
                    put("displayDate", cleanDate)
                    if (cleanNote != null) put("note", cleanNote)
                    put("source", source)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                operations.add { batch ->
                    batch.set(txRef, txPayload)
                }
            }

            // Firestore limits batches to 500 writes; keep chunks well below that
            operations.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { op -> op(batch) }
                batch.commit().await()
            }

            Result.success(validEntries.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun renameClient(
        userId: String,
        clientId: String,
        newName: String
    ): Result<Unit> {
        val cleanName = newName.trim()
        val path = "users/$userId/clients/$clientId"
        return try {
            val uid = requireUserId(userId)
            require(clientId.isNotBlank() && ID_REGEX.matches(clientId)) { "معرف العميل غير صالح." }
            require(cleanName.isNotEmpty() && cleanName.length <= MAX_NAME_LENGTH) {
                "اسم العميل يجب أن يكون بين 1 و $MAX_NAME_LENGTH حرف."
            }
            db.collection("users").document(uid).collection("clients").document(clientId)
                .update(
                    mapOf(
                        "name" to cleanName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit> {
        val path = "users/$userId/transactions/$transactionId"
        return try {
            val uid = requireUserId(userId)
            require(transactionId.isNotBlank() && ID_REGEX.matches(transactionId)) {
                "معرف الحركة غير صالح."
            }
            db.collection("users").document(uid).collection("transactions").document(transactionId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteClientAndTransactions(userId: String, clientId: String): Result<Unit> {
        val path = "users/$userId/clients/$clientId"
        return try {
            val uid = requireUserId(userId)
            require(clientId.isNotBlank() && ID_REGEX.matches(clientId)) {
                "معرف العميل غير صالح."
            }
            val userDoc = db.collection("users").document(uid)
            val txDocs = userDoc.collection("transactions")
                .whereEqualTo("clientId", clientId)
                .get()
                .await()

            val deletes = txDocs.documents.map { it.reference } +
                userDoc.collection("clients").document(clientId)

            deletes.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { ref -> batch.delete(ref) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun importJsonBackup(
        userId: String,
        jsonString: String,
        existingClients: List<Client>
    ): Result<Int> {
        val path = "users/$userId/transactions"
        return try {
            val uid = requireUserId(userId)
            val root = JSONObject(jsonString)
            val clientsCollection = db.collection("users").document(uid).collection("clients")
            val txCollection = db.collection("users").document(uid).collection("transactions")

            val knownClientIds = existingClients
                .associate { it.name.trim().lowercase(Locale.ROOT) to it.id }
                .toMutableMap()

            val operations = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()
            var importedCount = 0

            val keys = root.keys()
            while (keys.hasNext()) {
                val rawName = keys.next().trim().take(MAX_NAME_LENGTH)
                if (rawName.isEmpty()) continue
                val txArray = root.optJSONArray(rawName) ?: continue

                val normalized = rawName.lowercase(Locale.ROOT)
                var clientId = knownClientIds[normalized]
                if (clientId == null) {
                    val newClientRef = clientsCollection.document()
                    clientId = newClientRef.id
                    knownClientIds[normalized] = clientId
                    operations.add { batch ->
                        batch.set(
                            newClientRef,
                            mapOf(
                                "userId" to uid,
                                "name" to rawName,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                val finalClientId = clientId
                for (i in 0 until txArray.length()) {
                    val obj = txArray.optJSONObject(i) ?: continue
                    val amount = obj.optDouble("amount", 0.0)
                    if (amount <= 0.0 || amount > MAX_AMOUNT || amount.isNaN()) continue
                    val type = TransactionType.fromValue(obj.optString("type", "debt"))
                    val date = obj.optString("date").takeIf { it.isNotBlank() }
                        ?: obj.optString("displayDate").takeIf { it.isNotBlank() }
                        ?: LedgerFormatters.formatArabicDayAndDate()
                    val note = obj.optString("note").trim().takeIf { it.isNotEmpty() }?.take(MAX_NOTE_LENGTH)

                    val txRef = txCollection.document()
                    val payload = buildMap<String, Any> {
                        put("userId", uid)
                        put("clientId", finalClientId)
                        put("type", type.value)
                        put("amount", amount)
                        put("displayDate", date.take(MAX_DATE_LENGTH))
                        if (note != null) put("note", note)
                        put("source", LedgerTransaction.SOURCE_IMPORT)
                        put("createdAt", FieldValue.serverTimestamp())
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    operations.add { batch -> batch.set(txRef, payload) }
                    importedCount++
                }
            }

            require(importedCount > 0) { "لم يتم العثور على حركات صالحة في ملف النسخة الاحتياطية." }

            operations.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { op -> op(batch) }
                batch.commit().await()
            }

            Result.success(importedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncLocalToCloud(
        userId: String,
        localClients: List<Client>,
        localTransactions: List<LedgerTransaction>
    ): Result<Int> {
        val path = "users/$userId/transactions"
        return try {
            val uid = requireUserId(userId)
            val userDoc = db.collection("users").document(uid)
            val clientsCollection = userDoc.collection("clients")
            val txCollection = userDoc.collection("transactions")

            val cloudClientsSnap = clientsCollection.get().await()
            val cloudClientsById = mutableMapOf<String, String>()
            val cloudClientIdsByName = mutableMapOf<String, String>()
            for (doc in cloudClientsSnap.documents) {
                val name = doc.getString("name")?.trim().orEmpty()
                cloudClientsById[doc.id] = name
                if (name.isNotEmpty()) {
                    cloudClientIdsByName[name.lowercase(Locale.ROOT)] = doc.id
                }
            }

            val cloudTxIds = txCollection.get().await().documents.map { it.id }.toSet()

            val clientOps = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()
            val localToCloudClientId = mutableMapOf<String, String>()

            for (client in localClients) {
                val cleanName = client.name.trim().take(MAX_NAME_LENGTH)
                if (cleanName.isEmpty()) continue
                val normalized = cleanName.lowercase(Locale.ROOT)
                val targetClientId = when {
                    client.id in cloudClientsById -> client.id
                    normalized in cloudClientIdsByName -> cloudClientIdsByName.getValue(normalized)
                    else -> client.id
                }
                if (!ID_REGEX.matches(targetClientId)) continue
                localToCloudClientId[client.id] = targetClientId

                if (targetClientId in cloudClientsById) {
                    if (cloudClientsById[targetClientId] != cleanName) {
                        clientOps.add { batch ->
                            batch.update(
                                clientsCollection.document(targetClientId),
                                mapOf(
                                    "name" to cleanName,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                } else {
                    cloudClientsById[targetClientId] = cleanName
                    cloudClientIdsByName[normalized] = targetClientId
                    clientOps.add { batch ->
                        batch.set(
                            clientsCollection.document(targetClientId),
                            mapOf(
                                "userId" to uid,
                                "name" to cleanName,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }

            val txOps = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()
            var uploadedCount = 0
            for (tx in localTransactions) {
                if (tx.id in cloudTxIds || !ID_REGEX.matches(tx.id)) continue
                val cloudClientId = localToCloudClientId[tx.clientId] ?: continue
                if (tx.amount <= 0.0 || tx.amount > MAX_AMOUNT || tx.amount.isNaN()) continue
                val cleanDate = tx.displayDate.ifBlank { LedgerFormatters.formatArabicDayAndDate() }
                    .take(MAX_DATE_LENGTH)
                val cleanNote = tx.note?.trim()?.takeIf { it.isNotEmpty() }?.take(MAX_NOTE_LENGTH)
                val validSource = if (tx.source in listOf(
                        LedgerTransaction.SOURCE_MANUAL,
                        LedgerTransaction.SOURCE_AI_SCAN,
                        LedgerTransaction.SOURCE_IMPORT
                    )
                ) tx.source else LedgerTransaction.SOURCE_IMPORT

                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("clientId", cloudClientId)
                    put("type", TransactionType.fromValue(tx.type).value)
                    put("amount", tx.amount)
                    put("displayDate", cleanDate)
                    if (cleanNote != null) put("note", cleanNote)
                    put("source", validSource)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                txOps.add { batch ->
                    batch.set(txCollection.document(tx.id), payload)
                }
                uploadedCount++
            }

            clientOps.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { op -> op(batch) }
                batch.commit().await()
            }
            txOps.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { op -> op(batch) }
                batch.commit().await()
            }

            Result.success(uploadedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchCloudLedger(
        userId: String
    ): Result<Pair<List<Client>, List<LedgerTransaction>>> {
        val path = "users/$userId/clients"
        return try {
            val uid = requireUserId(userId)
            val userDoc = db.collection("users").document(uid)
            val clients = userDoc.collection("clients").get().await()
                .toObjects(Client::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val transactions = userDoc.collection("transactions").get().await()
                .toObjects(LedgerTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(clients to transactions)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    private companion object {
        const val MAX_NAME_LENGTH = 100
        const val MAX_NOTE_LENGTH = 200
        const val MAX_DATE_LENGTH = 80
        const val MAX_AMOUNT = 100_000_000.0
        val ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")
    }
}
