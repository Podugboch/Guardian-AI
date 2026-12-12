"""Pure, evidence-based device health assessment. No I/O or device actions."""
from dataclasses import dataclass
from math import isfinite
from typing import Any

@dataclass(frozen=True)
class Telemetry:
    schema_version: int
    timestamp_ms: int
    battery_percent: int | None
    battery_celsius: float | None
    storage_free_bytes: int | None
    storage_total_bytes: int | None
    memory_free_bytes: int | None
    memory_total_bytes: int | None
    low_memory: bool | None
    thermal_status: int | None

    def __post_init__(self):
        if type(self.schema_version) is not int or self.schema_version != 1:
            raise ValueError("unsupported telemetry version")
        if type(self.timestamp_ms) is not int or self.timestamp_ms <= 0:
            raise ValueError("invalid timestamp")
        for key, maximum in (("battery_percent", 100), ("thermal_status", 6)):
            value = getattr(self, key)
            if value is not None and (type(value) is not int or not 0 <= value <= maximum):
                raise ValueError(f"invalid {key}")
        if self.battery_celsius is not None and (
            type(self.battery_celsius) not in (int, float) or not isfinite(self.battery_celsius)
            or not -100 <= self.battery_celsius <= 150
        ):
            raise ValueError("invalid temperature")
        for prefix in ("storage", "memory"):
            free = getattr(self, prefix + "_free_bytes")
            total = getattr(self, prefix + "_total_bytes")
            if free is not None and (type(free) is not int or free < 0):
                raise ValueError(f"invalid {prefix} free bytes")
            if total is not None and (type(total) is not int or total <= 0):
                raise ValueError(f"invalid {prefix} total bytes")
            if free is not None and total is not None and free > total:
                raise ValueError(f"{prefix} free exceeds total")
        if self.low_memory is not None and type(self.low_memory) is not bool:
            raise ValueError("invalid memory pressure flag")

def diagnose(t: Telemetry, now_ms: int) -> dict[str, Any]:
    """Only measured evidence supports findings; missing/stale data is not healthy data."""
    age = now_ms - t.timestamp_ms
    if age < -30_000 or age > 300_000:
        return {"status": "stale", "timestamp_ms": t.timestamp_ms, "findings": [],
                "unknown": ["fresh_device_telemetry"], "summary": "Refresh device readings before diagnosing."}
    findings = []
    unknown = []
    if t.storage_free_bytes is None or t.storage_total_bytes is None:
        unknown.append("storage")
    elif t.storage_free_bytes * 10 < t.storage_total_bytes:
        findings.append({"code": "low_storage", "severity": "warning",
                         "evidence": {"free_bytes": t.storage_free_bytes, "total_bytes": t.storage_total_bytes},
                         "recommendation": "Review large or unused files in Android storage settings."})
    if t.thermal_status is None:
        unknown.append("thermal")
    elif t.thermal_status >= 3:
        findings.append({"code": "thermal_stress", "severity": "urgent",
                         "evidence": {"thermal_status": t.thermal_status},
                         "recommendation": "Pause demanding tasks and let the phone cool naturally."})
    if t.low_memory is None:
        unknown.append("memory_pressure")
    elif t.low_memory:
        findings.append({"code": "memory_pressure", "severity": "warning",
                         "evidence": {"low_memory": True},
                         "recommendation": "Review active workloads. The cause has not been established."})
    if t.battery_percent is None:
        unknown.append("battery_level")
    elif t.battery_percent <= 15:
        findings.append({"code": "low_charge", "severity": "info",
                         "evidence": {"battery_percent": t.battery_percent},
                         "recommendation": "Charge the device when practical."})
    if t.battery_celsius is None:
        unknown.append("battery_temperature")
    if t.memory_free_bytes is None or t.memory_total_bytes is None:
        unknown.append("memory_capacity")
    status = "attention" if findings else "limited" if unknown else "no_flags"
    return {"status": status, "timestamp_ms": t.timestamp_ms, "findings": findings, "unknown": unknown,
            "summary": "Device indicators assessed; these readings do not establish malware status or battery health."}
