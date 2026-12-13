# GuardianLM LM1
First research increment: benchmark open-weight instruction models on local hardware, before fine-tuning or Android inference. No trained GuardianLM weights yet. Gemma 3 270M (Gemma terms) and Qwen3 0.6B (Apache 2.0) are candidates, not a final selection. Review upstream terms before redistribution. The Ollama adapter classifies topics; deterministic device telemetry and policy still produce answers. No model-controlled actions, no raw telemetry sent to the model, no cloud fallback.

## Local Linux setup
Install Ollama from https://docs.ollama.com/linux and keep its service on loopback. Pull gemma3:270m first. From the repository root, on Python 3.11+:
```sh
ollama pull gemma3:270m
python3 -m guardianlm.evaluate --model rules
python3 -m guardianlm.evaluate --model gemma3:270m
# Optional second candidate:
ollama pull qwen3:0.6b
python3 -m guardianlm.evaluate --model qwen3:0.6b
```
The 16 synthetic cases measure exact topic match, errors and wall-clock latency; not training data or a reliable estimate of general ability. Expand separate held-out tests before choosing a foundation. The evaluator uses no third-party Python packages. Timeouts and invalid results are recorded, not counted as successful model predictions.

Backend runs on the same host as Ollama (not in the default Docker container, where loopback differs). Set GUARDIAN_MODEL_PROVIDER=ollama and GUARDIAN_OLLAMA_MODEL=gemma3:270m, plus existing development token; follow existing local API instructions. Model processing still requires allow_model=true. Default is local Ollama; old external adapter is available only when explicitly selected with GUARDIAN_MODEL_PROVIDER=openai_compatible. Never expose Ollama or the shared-token development API to the public internet. Android HTTPS connection and native on-device inference are separate future steps.

## Next
Run baseline and candidate benchmark on actual hardware; collect runtime RAM, disk and latency. Design independently held-out evaluation data and curated supervised examples; select a base with suitable license and performance. Fine-tune using appropriate hardware, quantize and evaluate on-device overhead before Android integration. Do not call prompted base models proprietary trained weights.

## Phone-only workflow
GuardianLM Evaluation runs on standard Ubuntu GitHub-hosted runners when model-related files change on the development branch or main; manual dispatch is available after the workflow reaches the default branch. No phone installation required. Separate jobs benchmark rules, Gemma 3 270M and Qwen3 0.6B with the same synthetic cases. The temporary Ollama service binds to loopback and disables cloud features. Runtime version, model digest/manifest, CPU and memory details, raw results and comparison are retained as artifacts for seven days. The installer downloads the current official Linux distribution; the recorded version and digest aid reproducibility, but this initial workflow is not version-pinned. No weights or user data are uploaded. A 25-minute job cap limits resource usage; model evaluation timeouts are 60s, with latency over the backend's current 8s timeout counted separately. Do not infer Android speed from hosted CPU results. The comparison reports missing data rather than inventing a score. This workflow is for repository-related testing, not ongoing inference or training.
