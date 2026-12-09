package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface LedgerDao {
    @Query("SELECT * FROM clients ORDER BY name ASC")
    fun observeClients(): Flow<List<ClientEntity>>

    @Query("SELECT * FROM transactions ORDER BY createdAtMillis ASC")
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM clients")
    suspend fun getAllClientsOnce(): List<ClientEntity>

    @Query("SELECT * FROM transactions")
    suspend fun getAllTransactionsOnce(): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertClient(client: ClientEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertClients(clients: List<ClientEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(transaction: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransactions(transactions: List<TransactionEntity>)

    @Query("UPDATE clients SET name = :newName, updatedAtMillis = :updatedAtMillis WHERE id = :clientId")
    suspend fun renameClient(clientId: String, newName: String, updatedAtMillis: Long)

    @Query("UPDATE clients SET updatedAtMillis = :updatedAtMillis WHERE id = :clientId")
    suspend fun touchClient(clientId: String, updatedAtMillis: Long)

    @Query(
        "UPDATE transactions SET type = :type, amount = :amount, note = :note, displayDate = :displayDate, updatedAtMillis = :updatedAtMillis WHERE id = :transactionId"
    )
    suspend fun updateTransaction(
        transactionId: String,
        type: String,
        amount: Double,
        note: String?,
        displayDate: String,
        updatedAtMillis: Long
    )

    @Query("DELETE FROM transactions WHERE id = :transactionId")
    suspend fun deleteTransactionById(transactionId: String)

    @Query("DELETE FROM transactions WHERE clientId = :clientId")
    suspend fun deleteTransactionsForClient(clientId: String)

    @Query("DELETE FROM clients WHERE id = :clientId")
    suspend fun deleteClientById(clientId: String)

    @Transaction
    suspend fun insertClientAndTransaction(client: ClientEntity?, touchClientId: String?, transaction: TransactionEntity) {
        if (client != null) {
            upsertClient(client)
        } else if (touchClientId != null) {
            touchClient(touchClientId, transaction.updatedAtMillis)
        }
        upsertTransaction(transaction)
    }

    @Transaction
    suspend fun insertBatch(clients: List<ClientEntity>, transactions: List<TransactionEntity>) {
        if (clients.isNotEmpty()) {
            upsertClients(clients)
        }
        if (transactions.isNotEmpty()) {
            upsertTransactions(transactions)
        }
    }

    @Transaction
    suspend fun deleteClientAndTransactions(clientId: String) {
        deleteTransactionsForClient(clientId)
        deleteClientById(clientId)
    }
}
