package com.guardian.ai;

import java.util.Locale;

public final class GuardianBrain {
    private String lastTopic = "";
    private static String bytes(long n) {
        return n < 0 ? "unavailable" : String.format(Locale.US, "%.1f GB", n / 1_000_000_000.0);
    }
    private static String battery(HealthSnapshot h) {
        return "Battery: " + (h.batteryPercent < 0 ? "unavailable" : h.batteryPercent + "%")
            + ". Battery temperature: " + (Double.isNaN(h.batteryCelsius) ? "unavailable" :
                String.format(Locale.US, "%.1f degrees Celsius", h.batteryCelsius)) + ".";
    }
    private static String storage(HealthSnapshot h) { return CapacityText.storage(h); }
    private static String memory(HealthSnapshot h) { return CapacityText.memory(h); }
    private static String thermal(HealthSnapshot h) {
        return h.thermalStatus < 0 ? "System thermal status is unavailable on this device."
            : h.severeThermal() ? "Android reports severe or higher thermal stress. Stop demanding tasks and let the phone cool naturally."
            : "Android thermal status: " + new String[]{"none","light","moderate"}[h.thermalStatus] + ".";
    }
    public String summary(HealthSnapshot h) {
        return battery(h) + "\n" + storage(h) + "\n" + memory(h) + "\n" + thermal(h);
    }
    private java.util.List<String> previous = new java.util.ArrayList<>();
    public java.util.List<String> context() { return new java.util.ArrayList<>(previous); }
    public void clearContext() { previous.clear(); }
    public String answer(String message, HealthSnapshot h) {
        return answerWithTopics(message, h, null);
    }
    public String answerWithTopics(String message, HealthSnapshot h, java.util.List<String> remote) {
        java.util.List<String> topics = TopicPolicy.resolve(message, previous, remote);
        if (topics.isEmpty())
            return "I can help with your phone's battery, storage, memory, temperature and health. What would you like to check?";
        previous = new java.util.ArrayList<>(topics);
        java.util.List<String> answers = new java.util.ArrayList<>();
        boolean all = topics.contains("summary");
        if (all || topics.contains("battery")) answers.add(battery(h));
        if (all || topics.contains("storage")) answers.add(storage(h));
        if (all || topics.contains("memory")) answers.add(memory(h));
        if (all || topics.contains("thermal")) answers.add(thermal(h));
        if (topics.contains("security")) answers.add("I cannot verify whether your phone is infected. These readings are not a malware scan. Use Android's supported security tools.");
        String q = message.toLowerCase(Locale.ROOT);
        boolean followup = q.matches("(?s).*\\b(why|help|what can i do|tell me more|fix)\\b.*");
        if ((followup || TopicPolicy.asksAction(message)) && (all || topics.contains("storage")))
            answers.add("I have not deleted anything. Tap Resolve storage issue to start a guided review. I will measure available space before opening Android storage settings with your approval, then measure again when you return. You choose what to remove.");
        if (followup && (all || topics.contains("battery")))
            answers.add("Tap Review battery usage to see Android’s battery information. Compare usage over a longer period; I cannot attribute drain to individual apps yet.");
        if ((all || topics.contains("thermal")) && h.severeThermal())
            answers.add("Pause intensive tasks and charging if practical, move the phone away from heat, and let it cool naturally. If it remains unusually hot, stop using it and seek device support.");
        if (followup && (all || topics.contains("memory")))
            answers.add("Review active workloads. These readings alone cannot establish the cause of slowness.");
        if ((all || topics.contains("storage")) && h.lowStorage() && !(followup || TopicPolicy.asksAction(message)))
            answers.add("Storage is low. Tap Resolve storage issue for a guided review and a before-and-after measurement.");
        if (TopicPolicy.asksAction(message) && !(all || topics.contains("storage")))
            answers.add("I have not changed any device settings or performed a repair.");
        return String.join("\n", answers);
    }
}
