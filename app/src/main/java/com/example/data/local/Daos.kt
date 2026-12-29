package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RunnerProfileDao {
    @Query("SELECT * FROM runner_profiles ORDER BY id ASC")
    fun observeAll(): Flow<List<RunnerProfileEntity>>

    @Query("SELECT * FROM runner_profiles ORDER BY id ASC")
    suspend fun getAll(): List<RunnerProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: RunnerProfileEntity): Long

    @Update
    suspend fun update(profile: RunnerProfileEntity)

    @Query("DELETE FROM runner_profiles WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM runner_profiles")
    suspend fun deleteAll()
}

@Dao
interface WeightEntryDao {
    @Query("SELECT * FROM weight_entries WHERE runnerId = :runnerId ORDER BY recordedAtMillis ASC")
    fun observeForRunner(runnerId: Long): Flow<List<WeightEntryEntity>>

    @Query("SELECT * FROM weight_entries ORDER BY recordedAtMillis ASC")
    suspend fun getAll(): List<WeightEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: WeightEntryEntity): Long

    @Query("DELETE FROM weight_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM weight_entries WHERE runnerId = :runnerId")
    suspend fun deleteForRunner(runnerId: Long)

    @Query("DELETE FROM weight_entries")
    suspend fun deleteAll()
}

@Dao
interface TrainingProgramDao {
    @Query("SELECT * FROM training_programs ORDER BY isBuiltIn DESC, id ASC")
    fun observeAll(): Flow<List<TrainingProgramEntity>>

    @Query("SELECT * FROM training_programs")
    suspend fun getAll(): List<TrainingProgramEntity>

    @Query("SELECT * FROM training_programs WHERE isBuiltIn = 1")
    suspend fun getBuiltIns(): List<TrainingProgramEntity>

    @Query("SELECT COUNT(*) FROM training_programs WHERE isBuiltIn = 1")
    suspend fun countBuiltIn(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(program: TrainingProgramEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(programs: List<TrainingProgramEntity>)

    @Update
    suspend fun update(program: TrainingProgramEntity)

    @Query("DELETE FROM training_programs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM training_programs WHERE isBuiltIn = 0")
    suspend fun deleteAllCustom()
}

@Dao
interface FavoriteProgramDao {
    @Query("SELECT * FROM favorite_programs WHERE runnerId = :runnerId ORDER BY createdAt DESC")
    fun observeForRunner(runnerId: Long): Flow<List<FavoriteProgramEntity>>

    @Query("SELECT * FROM favorite_programs")
    suspend fun getAll(): List<FavoriteProgramEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(fav: FavoriteProgramEntity): Long

    @Query("DELETE FROM favorite_programs WHERE runnerId = :runnerId AND programId = :programId AND level = :level")
    suspend fun remove(runnerId: Long, programId: Long, level: Int)

    @Query("DELETE FROM favorite_programs")
    suspend fun deleteAll()
}

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM workouts WHERE runnerId = :runnerId ORDER BY startedAtMillis DESC")
    fun observeForRunner(runnerId: Long): Flow<List<WorkoutEntity>>

    @Query("SELECT * FROM workouts ORDER BY startedAtMillis DESC")
    fun observeAll(): Flow<List<WorkoutEntity>>

    @Query("SELECT * FROM workouts ORDER BY startedAtMillis DESC")
    suspend fun getAll(): List<WorkoutEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(workout: WorkoutEntity): Long

    @Update
    suspend fun update(workout: WorkoutEntity)

    @Query("DELETE FROM workouts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM workouts WHERE runnerId = :runnerId")
    suspend fun deleteAllForRunner(runnerId: Long)

    @Query("DELETE FROM workouts")
    suspend fun deleteAll()
}

@Dao
interface BrowserBookmarkDao {
    @Query("SELECT * FROM browser_bookmarks ORDER BY isDefault DESC, id ASC")
    fun observeAll(): Flow<List<BrowserBookmarkEntity>>

    @Query("SELECT * FROM browser_bookmarks")
    suspend fun getAll(): List<BrowserBookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bookmark: BrowserBookmarkEntity): Long

    @Query("DELETE FROM browser_bookmarks WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM browser_bookmarks")
    suspend fun deleteAll()
}

@Dao
interface DlnaServerDao {
    @Query("SELECT * FROM dlna_servers ORDER BY isManual DESC, name ASC")
    fun observeAll(): Flow<List<DlnaServerEntity>>

    @Query("SELECT * FROM dlna_servers")
    suspend fun getAll(): List<DlnaServerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(server: DlnaServerEntity): Long

    @Query("DELETE FROM dlna_servers WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM dlna_servers")
    suspend fun deleteAll()
}

@Dao
interface PlaybackProgressDao {
    @Query("SELECT * FROM playback_progress ORDER BY updatedAtMillis DESC")
    fun observeAll(): Flow<List<PlaybackProgressEntity>>

    @Query("SELECT * FROM playback_progress WHERE itemKey = :key LIMIT 1")
    suspend fun get(key: String): PlaybackProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: PlaybackProgressEntity)

    @Query("DELETE FROM playback_progress")
    suspend fun deleteAll()
}

@Dao
interface FavoriteRadioDao {
    @Query("SELECT * FROM favorite_radios ORDER BY addedAtMillis DESC")
    fun observeAll(): Flow<List<FavoriteRadioEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(station: FavoriteRadioEntity)

    @Query("DELETE FROM favorite_radios WHERE stationUuid = :uuid")
    suspend fun deleteByUuid(uuid: String)
}
