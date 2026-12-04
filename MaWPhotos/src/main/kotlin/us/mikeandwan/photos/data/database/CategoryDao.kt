package us.mikeandwan.photos.data.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlin.time.Instant
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow

@Dao
abstract class CategoryDao {
    @Transaction
    @Query(
        """
        SELECT *
        FROM category c
        WHERE c.year = :year
        ORDER BY
            c.effective_date DESC
    """,
    )
    abstract fun getCategoriesForYear(year: Int): Flow<List<CategoryDetail>>

    @Transaction
    @Query(
        """
        SELECT *
        FROM category c
        WHERE
            id = :id
    """,
    )
    abstract fun getCategory(id: Uuid): Flow<CategoryDetail?>

    @Query(
        """
        SELECT MAX(modified)
        FROM category
    """,
    )
    abstract fun getMostRecentModifiedDate(): Flow<Instant?>

    @Query(
        """
        UPDATE category
        SET is_favorite = :isFavorite
        WHERE id = :id
    """,
    )
    abstract suspend fun setIsFavorite(
        id: Uuid,
        isFavorite: Boolean,
    )

    @Upsert
    abstract suspend fun upsertCategories(categories: List<Category>)

    @Upsert
    abstract suspend fun upsertMediaFiles(mediaFiles: List<MediaFile>)
}
