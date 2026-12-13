# Phase 3 — guided storage recovery (0.2.1)
Prior PR #3 CI passed on 7543eb2. This increment adds the first user-directed maintenance workflow, not a privileged cleaner.

Ask Guardian to fix storage or tap Resolve storage issue. Local diagnostic reasoning recommends the workflow for low storage. Review current space, approve opening Android's storage screen, choose what to remove yourself, return, and tap Measure result. Guardian compares immediate available bytes on the same data filesystem before and after the review. It reports signed net change, a provisional 10 MB material-change threshold, and whether low storage remains. Reject missing, inconsistent, stale, future or non-increasing-time samples. Review expires after 30 minutes; process recreation invalidates the in-memory authorization. No automatic deletion, app killing, root, accessibility service, broad file permissions, or remote command execution. The net change is not causal proof of repair. No persisted measured maintenance log yet; existing history and self-reported feedback remain unchanged.

## Verification
CI must pass. On the phone: check low-storage suggestion, cancel approval, approve opening settings, return without deleting (no material change or an honest measured change), repeat after manually removing a known nonessential file, confirm warning remains when appropriate, restart/rotate to confirm old approval is not reused. Test offline and with optional test backend. Do not delete personal files to test. Verify other features, version in Details, and unchanged branding.

## Next
Persist measured maintenance events with separate consent and retention; implement user-directed battery review with appropriate observation window (not an instant drain verdict), richer model-generated evidence-grounded dialogue, and provision a private authenticated backend after selecting a provider. No provider credentials or deployment configured here. Full device maintenance remains a staged capability.
