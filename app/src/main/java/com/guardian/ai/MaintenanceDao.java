package com.guardian.ai;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import java.util.List;

@Dao
public interface MaintenanceDao {
    @Insert void insert(MaintenanceEntry entry);
    @Query("SELECT * FROM maintenance_events ORDER BY timestamp DESC, id DESC LIMIT 20")
    List<MaintenanceEntry> recent();
    @Query("DELETE FROM maintenance_events WHERE timestamp < :cutoff OR timestamp > :now")
    void prune(long cutoff, long now);
    @Query("DELETE FROM maintenance_events WHERE id NOT IN (SELECT id FROM maintenance_events ORDER BY timestamp DESC, id DESC LIMIT 200)")
    void cap();
    @Query("DELETE FROM maintenance_events") void clear();
}
