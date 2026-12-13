package com.guardian.ai;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "measured_reviews")
public class MeasuredReviewEntry {
    @PrimaryKey @NonNull public String id = "";
    public long timestamp, beforeBytes, afterBytes, totalBytes;
    @NonNull public String outcome = "";
}
