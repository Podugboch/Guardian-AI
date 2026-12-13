"""Evidence-bound conversational planning. Model output is never executable."""
import re
from typing import Protocol
from intelligence.diagnostics import Telemetry, diagnose
from intelligence.device_tools import evidence_for

TOPICS = ("battery", "storage", "memory", "thermal", "security", "summary")
PATTERNS = {
    "battery": r"\b(battery|charge|charging|power)\b",
    "storage": r"\b(storage|space|disk|files)\b",
    "memory": r"\b(memory|ram|slow|lag|performance)\b",
    "thermal": r"\b(hot|heat|temperature|thermal|overheat\w*)\b",
    "security": r"\b(malware|virus|security|infect\w*|threat)\b",
    "summary": r"\b(health|status|diagnose|summary)\b",
}
class TopicPlanner(Protocol):
    def topics(self, message: str, previous: tuple[str, ...]) -> list[str]: ...

def local_topics(message: str, previous: tuple[str, ...]) -> list[str]:
    topics = [k for k, v in PATTERNS.items() if re.search(v, message, re.I)]
    if topics:
        return topics
    if re.search(r"\b(why|more|fix|help|what can i do|what about it)\b", message, re.I):
        return [t for t in previous if t in TOPICS] or ["summary"]
    return ["summary"]

def respond(message: str, telemetry: Telemetry, now_ms: int,
            previous: tuple[str, ...] = (), planner: TopicPlanner | None = None) -> dict:
    if not isinstance(message, str) or not 1 <= len(message.strip()) <= 2000:
        raise ValueError("invalid message")
    if len(previous) > len(TOPICS) or any(t not in TOPICS for t in previous):
        raise ValueError("invalid conversation context")
    assessment = diagnose(telemetry, now_ms)
    if assessment["status"] == "stale":
        return {"reply": assessment["summary"], "topics": [], "mode": "local",
                "assessment": assessment, "suggested_actions": [], "evidence": {}}
    topics = local_topics(message, previous)
    mode = "local"
    if planner is not None:
        try:
            proposed = planner.topics(message, previous)
            if (isinstance(proposed, list) and 1 <= len(proposed) <= len(TOPICS)
                    and all(isinstance(t, str) and t in TOPICS for t in proposed)):
                # Explicitly requested topics cannot be dropped by the planner.
                explicit = [k for k, v in PATTERNS.items() if re.search(v, message, re.I)]
                topics = list(dict.fromkeys(explicit + proposed))
                mode = "model_routed"
        except Exception:
            pass
    def amount(n): return "unavailable" if n is None else f"{n/1e9:.1f} GB"
    def value(n, unit): return "unavailable" if n is None else f"{n}{unit}"
    t = telemetry
    statements = {
        "battery": f"Battery level is {value(t.battery_percent, '%')}. Battery temperature is {value(t.battery_celsius, ' C')}.",
        "storage": f"Data filesystem has {amount(t.storage_free_bytes)} available of {amount(t.storage_total_bytes)}. This is not retail capacity.",
        "memory": f"System-available RAM is {amount(t.memory_free_bytes)} of {amount(t.memory_total_bytes)} kernel-accessible RAM.",
        "thermal": "Android thermal status is " + (str(t.thermal_status) if t.thermal_status is not None else "unavailable") + ".",
        "security": "I cannot determine malware status from these measurements.",
    }
    visible = list(statements) if "summary" in topics else topics
    reply = " ".join(statements[k] for k in visible)
    mapping = {"low_storage": "storage", "thermal_stress": "thermal", "memory_pressure": "memory", "low_charge": "battery"}
    findings = [f for f in assessment["findings"] if mapping[f["code"]] in visible]
    if findings:
        reply += " " + " ".join(f["recommendation"] for f in findings)
    # No automatic device actions. These are human-readable suggestions only.
    return {"reply": reply, "topics": topics, "mode": mode, "assessment": assessment,
            "suggested_actions": [], "evidence": {k: evidence_for(k, t) for k in visible}}
