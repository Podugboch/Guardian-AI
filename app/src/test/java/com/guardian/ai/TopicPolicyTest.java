package com.guardian.ai;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;
import static org.junit.Assert.*;

public class TopicPolicyTest {
    private HealthSnapshot h() { return new HealthSnapshot(42, 35.5, 9, 100, 3, 8, false, 0, 1); }
    @Test public void remoteCannotSuppressLocalTopic() {
        assertEquals(Arrays.asList("storage", "memory"), TopicPolicy.resolve("storage", null, Arrays.asList("memory")));
    }
    @Test public void unknownRemoteActionIgnored() {
        assertEquals(Arrays.asList("storage"), TopicPolicy.resolve("storage", null, Arrays.asList("delete_files")));
    }
    @Test public void followupRemembersBothTopics() {
        GuardianBrain b = new GuardianBrain();
        b.answer("storage and RAM", h());
        String answer = b.answer("what can I do?", h());
        assertTrue(answer.contains("Data filesystem"));
        assertTrue(answer.contains("System-available RAM"));
        assertTrue(answer.contains("I have not deleted anything"));
    }
    @Test public void broadQuestionUnderstood() {
        assertTrue(new GuardianBrain().answer("What's with my phone?", h()).contains("42%"));
    }
    @Test public void repairIsNotClaimed() {
        assertTrue(new GuardianBrain().answer("Fix the storage issue", h()).contains("I have not deleted anything"));
    }
    @Test public void emptyRemoteIsInvalid() {
        assertFalse(TopicPolicy.valid(Collections.emptyList()));
    }
}
