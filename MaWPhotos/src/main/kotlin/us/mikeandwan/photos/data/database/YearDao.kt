package us.mikeandwan.photos.data.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface YearDao {
    @Query("SELECT year FROM year ORDER BY year DESC")
    fun getYears(): Flow<List<Int>>

    @Query("SELECT MAX(year) FROM year")
    fun getMostRecentYear(): Flow<Int?>

    @Query("SELECT year FROM year WHERE has_initialized_categories = 0")
    fun getYearsNeedingInitialization(): Flow<List<Int>>

    @Upsert
    suspend fun upsert(years: List<Year>)
}
