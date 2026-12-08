package `in`.co.smitpark.aavinmms.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface MemberDao {
    @Query("SELECT * FROM cached_members ORDER BY CAST(memCode AS INTEGER) ASC, memCode ASC")
    suspend fun getAll(): List<MemberEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<MemberEntity>)

    @Query("DELETE FROM cached_members")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(items: List<MemberEntity>) {
        clearAll()
        insertAll(items)
    }
}
