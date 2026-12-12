package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VariacaoDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVariacoes(variacoes: List<Variacao>)

    @Query("SELECT * FROM variacoes WHERE lemaId = :lemaId")
    fun getVariacoesDoLema(lemaId: String): Flow<List<Variacao>>

    @Query("SELECT * FROM variacoes WHERE lemaId = :lemaId ORDER BY contagem DESC")
    suspend fun getVariacoesByLemaId(lemaId: String): List<Variacao>

    @Query("DELETE FROM variacoes WHERE lemaId = :lemaId")
    suspend fun deleteVariacoesDoLema(lemaId: String)

    @Query("DELETE FROM variacoes")
    suspend fun deleteAllVariacoes()
}
