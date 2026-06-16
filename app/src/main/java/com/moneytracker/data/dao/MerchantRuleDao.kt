package com.moneytracker.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.moneytracker.data.entity.MerchantRule

@Dao
interface MerchantRuleDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: MerchantRule)

    @Query("SELECT categoryId FROM merchant_rules WHERE merchant = :merchant LIMIT 1")
    suspend fun categoryFor(merchant: String): Long?

    @Query("DELETE FROM merchant_rules WHERE merchant = :merchant")
    suspend fun delete(merchant: String)
}
