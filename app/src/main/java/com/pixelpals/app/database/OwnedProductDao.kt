package com.pixelpals.app.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface OwnedProductDao {
    @Query("SELECT * FROM owned_product")
    suspend fun getAll(): List<OwnedProductEntity>

    @Query("SELECT * FROM owned_product WHERE productId = :productId LIMIT 1")
    suspend fun getByProductId(productId: String): OwnedProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: OwnedProductEntity)

    @Query("DELETE FROM owned_product WHERE source IN ('billing', 'reconcile', 'watchdog', 'restore')")
    suspend fun deletePlayEntitlements()
    @Query("DELETE FROM owned_product WHERE source = 'soft_currency'")
    suspend fun deleteCoinEntitlements()
    @Query("DELETE FROM owned_product WHERE productId = :productId")
    suspend fun deleteByProductId(productId: String)

    @Query(
        "DELETE FROM owned_product WHERE source IN ('billing', 'reconcile', 'watchdog', 'restore') " +
            "AND productId NOT IN (:activeProductIds)"
    )
    suspend fun deletePlayEntitlementsNotIn(activeProductIds: List<String>)
}
