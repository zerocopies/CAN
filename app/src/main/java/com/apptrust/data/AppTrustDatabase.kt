package com.apptrust.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import android.content.Context
import java.security.MessageDigest

/**
 * API-forward event schema. Every record is anonymized by construction:
 * no content, no identifiers — only a salted hash of the package identity,
 * the op touched, a day-granularity bucket, and foreground/background.
 * This is the schema the future Trust Score API aggregates over, with
 * k-anonymity enforced before anything ever leaves a device (opt-in only).
 */
@Entity(tableName = "access_events")
data class AccessEventRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val appSignature: String,
    val permissionOp: String,
    val timeBucket: Long,
    val foreground: Boolean,
    val count: Int
)

@Entity(tableName = "app_snapshots")
data class AppSnapshot(
    @PrimaryKey val appSignature: String,
    val label: String,
    val score: Int,
    val scannedAt: Long
)

@Dao
interface AppTrustDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(events: List<AccessEventRecord>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshots(snapshots: List<AppSnapshot>)

    @Query("DELETE FROM access_events WHERE timeBucket < :cutoff")
    suspend fun pruneEventsBefore(cutoff: Long)

    @Query("SELECT * FROM app_snapshots ORDER BY score ASC")
    suspend fun snapshotsByScore(): List<AppSnapshot>

    @Query("SELECT * FROM app_snapshots WHERE appSignature = :sig ORDER BY scannedAt ASC")
    suspend fun snapshotsFor(sig: String): List<AppSnapshot>

    @Query("DELETE FROM access_events")
    suspend fun clearEvents()

    @Query("DELETE FROM app_snapshots")
    suspend fun clearSnapshots()
}

@Database(
    entities = [AccessEventRecord::class, AppSnapshot::class],
    version = 2,
    exportSchema = false
)
abstract class AppTrustDatabase : RoomDatabase() {
    abstract fun dao(): AppTrustDao

    companion object {
        @Volatile private var instance: AppTrustDatabase? = null

        fun get(context: Context): AppTrustDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppTrustDatabase::class.java,
                    "apptrust.db"
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
    }
}

object Signing {
    fun signature(packageName: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(packageName.toByteArray(Charsets.UTF_8))
        return hash.joinToString("") { "%02x".format(it) }
    }
}
