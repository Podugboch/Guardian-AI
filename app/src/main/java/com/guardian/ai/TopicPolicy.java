package com.guardian.ai;

import java.util.*;
import java.util.regex.Pattern;

public final class TopicPolicy {
    private TopicPolicy() {}
    private static final List<String> ALLOWED = Arrays.asList("battery", "storage", "memory", "thermal", "security", "summary");
    private static boolean match(String q, String pattern) {
        return Pattern.compile("\\b(" + pattern + ")\\b", Pattern.CASE_INSENSITIVE).matcher(q).find();
    }
    public static List<String> explicit(String q) {
        List<String> out = new ArrayList<>();
        if (match(q, "battery|charge|charging|power")) out.add("battery");
        if (match(q, "storage|space|disk|files|junk")) out.add("storage");
        if (match(q, "ram|memory|slow|lag|performance|speed")) out.add("memory");
        if (match(q, "slow|lag|performance|speed") && !out.contains("storage")) out.add("storage");
        if (match(q, "hot|heat|overheating|temperature|thermal|warm")) out.add("thermal");
        if (match(q, "virus|malware|hack|threat|security|antivirus|infected")) out.add("security");
        if (match(q, "health|status|doing|check|diagnose|summary") && out.isEmpty()) out.add("summary");
        if (q.toLowerCase(Locale.ROOT).matches("(?s).*(what.s with|what.s wrong with|how is|how.s) my phone.*") && out.isEmpty()) out.add("summary");
        return out;
    }
    public static boolean valid(List<String> topics) {
        return topics != null && !topics.isEmpty() && topics.size() <= ALLOWED.size()
            && ALLOWED.containsAll(topics) && new HashSet<>(topics).size() == topics.size();
    }
    public static List<String> resolve(String q, List<String> previous, List<String> remote) {
        LinkedHashSet<String> out = new LinkedHashSet<>(explicit(q));
        if (valid(remote)) out.addAll(remote);
        if (out.isEmpty() && match(q, "why|more|help|fix|what can i do|what about it") && valid(previous)) out.addAll(previous);
        if (out.isEmpty() && match(q, "delete|clean|remove|uninstall")) out.add("storage");
        return new ArrayList<>(out);
    }
    public static boolean asksAction(String q) {
        return match(q, "fix|delete|clean|remove|uninstall|optimize|repair|free up");
    }
}
