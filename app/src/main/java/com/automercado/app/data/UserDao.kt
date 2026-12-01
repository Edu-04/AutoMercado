package com.automercado.app.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(user: UserEntity)

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun findByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    fun observeByEmail(email: String): Flow<UserEntity?>

    @Query("SELECT * FROM users WHERE pendingSync = 1")
    suspend fun getPendingUsers(): List<UserEntity>

    @Query("UPDATE users SET pendingSync = :pending WHERE email = :email")
    suspend fun setPendingSync(email: String, pending: Boolean)
}
