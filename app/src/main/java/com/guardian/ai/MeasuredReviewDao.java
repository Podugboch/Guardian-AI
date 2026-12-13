package com.guardian.ai;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import java.util.List;

@Dao
public interface MeasuredReviewDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) long insert(MeasuredReviewEntry entry);
    @Query("SELECT * FROM measured_reviews ORDER BY timestamp DESC, id DESC LIMIT 20")
    List<MeasuredReviewEntry> recent();
    @Query("DELETE FROM measured_reviews WHERE timestamp < :cutoff OR timestamp > :now")
    void prune(long cutoff, long now);
    @Query("DELETE FROM measured_reviews WHERE id NOT IN (SELECT id FROM measured_reviews ORDER BY timestamp DESC, id DESC LIMIT 200)")
    void cap();
    @Query("DELETE FROM measured_reviews") void clear();
}
