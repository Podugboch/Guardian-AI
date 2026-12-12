package com.guardian.ai;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import java.util.List;

@Dao
public interface HealthDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) void insert(HealthEntry entry);
    @Query("SELECT MAX(timestamp) FROM health_samples") Long latest();
    @Query("SELECT * FROM health_samples WHERE timestamp >= :start AND timestamp <= :end ORDER BY timestamp ASC")
    List<HealthEntry> between(long start, long end);
    @Query("DELETE FROM health_samples WHERE timestamp < :cutoff OR timestamp > :now")
    void prune(long cutoff, long now);
    @Query("DELETE FROM health_samples WHERE timestamp NOT IN (SELECT timestamp FROM health_samples ORDER BY timestamp DESC LIMIT 1000)")
    void cap();
    @Query("DELETE FROM health_samples") void clear();
}
