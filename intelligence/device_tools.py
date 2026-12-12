"""Typed read-only views over validated telemetry. No device execution."""
from intelligence.diagnostics import Telemetry

def evidence_for(topic: str, t: Telemetry) -> dict:
    if topic == "battery":
        return {"battery_percent": t.battery_percent, "battery_celsius": t.battery_celsius}
    if topic == "storage":
        return {"filesystem_free_bytes": t.storage_free_bytes, "filesystem_total_bytes": t.storage_total_bytes}
    if topic == "memory":
        return {"system_available_bytes": t.memory_free_bytes, "kernel_accessible_bytes": t.memory_total_bytes,
                "low_memory": t.low_memory}
    if topic == "thermal":
        return {"thermal_status": t.thermal_status}
    if topic == "security":
        return {"malware_status": "unknown"}
    raise ValueError("unknown read-only topic")
