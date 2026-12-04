package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.shopDataStore: DataStore<Preferences> by preferencesDataStore(name = "shop_settings")

data class ShopSettings(
    val shopName: String = DEFAULT_SHOP_NAME,
    val shopPhone: String = DEFAULT_SHOP_PHONE
) {
    companion object {
        const val DEFAULT_SHOP_NAME = "دفتر الآجل العام"
        const val DEFAULT_SHOP_PHONE = ""
    }
}

class ShopPreferences(private val context: Context) {
    private val keyShopName = stringPreferencesKey("shop_name")
    private val keyShopPhone = stringPreferencesKey("shop_phone")

    fun observeShopSettings(): Flow<ShopSettings> = context.shopDataStore.data.map { prefs ->
        val name = prefs[keyShopName]?.trim()?.takeIf { it.isNotEmpty() }
            ?: ShopSettings.DEFAULT_SHOP_NAME
        val phone = prefs[keyShopPhone]?.trim().orEmpty()
        ShopSettings(shopName = name, shopPhone = phone)
    }

    suspend fun updateShopSettings(shopName: String, shopPhone: String) {
        val cleanName = shopName.trim().ifEmpty { ShopSettings.DEFAULT_SHOP_NAME }
        val cleanPhone = shopPhone.trim()
        context.shopDataStore.edit { prefs ->
            prefs[keyShopName] = cleanName
            prefs[keyShopPhone] = cleanPhone
        }
    }
}
