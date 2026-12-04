package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.Client
import com.example.data.LedgerTransaction
import com.google.firebase.Timestamp
import java.util.Date

@Entity(tableName = "clients")
data class ClientEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(userId: String = "local"): Client = Client(
        id = id,
        userId = userId,
        name = name,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis))
    )
}

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = ClientEntity::class,
            parentColumns = ["id"],
            childColumns = ["clientId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["clientId"])]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val clientId: String,
    val type: String,
    val amount: Double,
    val displayDate: String,
    val note: String?,
    val source: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toDomain(userId: String = "local"): LedgerTransaction = LedgerTransaction(
        id = id,
        userId = userId,
        clientId = clientId,
        type = type,
        amount = amount,
        displayDate = displayDate,
        note = note,
        source = source,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis))
    )
}
