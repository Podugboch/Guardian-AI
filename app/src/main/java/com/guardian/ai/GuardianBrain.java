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
    public String answer(String message, HealthSnapshot h) {
        String q = message.toLowerCase(Locale.ROOT).trim();
        if (q.matches(".*\\b(virus|malware|hack|threat|security|antivirus)\\b.*")) {
            lastTopic = "security";
            return "I do not have malware scanning capability in this version and cannot verify whether your phone is infected. Use Android's supported security tools.";
        }
        if (q.matches(".*\\b(delete|clean|remove|junk|uninstall)\\b.*")) {
            lastTopic = "storage";
            return storage(h) + " I cannot delete personal files or other apps' data. Open storage settings to review files yourself.";
        }
        boolean batteryRequested = q.matches("(?s).*\\b(battery|charging|charge|power)\\b.*");
        boolean storageRequested = q.matches("(?s).*\\b(storage|space|disk)\\b.*");
        boolean memoryRequested = q.matches("(?s).*\\b(ram|memory)\\b.*");
        boolean thermalRequested = q.matches("(?s).*\\b(hot|heat|overheating|temperature|thermal|warm)\\b.*");
        int count = (batteryRequested ? 1 : 0) + (storageRequested ? 1 : 0) +
            (memoryRequested ? 1 : 0) + (thermalRequested ? 1 : 0);
        if (count > 1) {
            java.util.List<String> answers = new java.util.ArrayList<>();
            if (batteryRequested) answers.add(battery(h));
            if (storageRequested) answers.add(storage(h));
            if (memoryRequested) answers.add(memory(h));
            if (thermalRequested) answers.add(thermal(h));
            lastTopic = "summary";
            return String.join("\n", answers);
        }
        if (batteryRequested) { lastTopic = "battery"; return battery(h); }
        if (memoryRequested && !q.matches("(?s).*\\b(slow|performance|lag|speed)\\b.*")) {
            lastTopic = "performance"; return memory(h);
        }
        if (q.matches(".*\\b(storage|space|disk)\\b.*")) { lastTopic = "storage"; return storage(h); }
        if (q.matches(".*\\b(hot|heat|overheating|temperature|thermal|warm)\\b.*")) { lastTopic = "thermal"; return thermal(h) + " " + battery(h); }
        if (q.matches(".*\\b(slow|performance|lag|ram|memory|speed)\\b.*")) {
            lastTopic = "performance";
            return memory(h) + " " + storage(h) + " These readings alone cannot establish the cause of slowness.";
        }
        if (q.matches(".*\\b(health|status|doing|check|diagnose|summary)\\b.*")) { lastTopic = "summary"; return summary(h); }
        if (q.matches(".*\\b(why|help|fix|what can i do|tell me more)\\b.*")) {
            switch (lastTopic) {
                case "storage": return storage(h) + " Review downloads and unused apps through storage settings.";
                case "battery": return battery(h) + " Check Android battery usage to identify high consumption; I cannot attribute drain to individual apps yet.";
                case "thermal": return thermal(h) + " Avoid intensive tasks while the device is hot.";
                case "performance": return memory(h) + " " + storage(h) + " Check whether the slowdown persists after closing demanding tasks.";
                case "security": return "I cannot verify malware. Review Android's security settings and trusted app sources.";
                default: break;
            }
        }
        return "I can check your battery, storage, memory and thermal status. Ask me how your phone is doing. I use local diagnostic rules, not a general AI model yet.";
    }
}
