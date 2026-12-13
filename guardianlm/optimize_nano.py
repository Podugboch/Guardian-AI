"""Merge the verified Nano v0.2 adapter and evaluate FP16/Q4_K_M GGUF.
Run on a private Colab CPU runtime. No deployment or automatic release.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import statistics
import subprocess
import sys
import time
import urllib.request
import zipfile

from guardianlm.training_data import load_split, validate_splits
from guardianlm.train_qwen_v2 import BASE, messages, parse

REVISION = "c1899de289a04d12100db370d81485cdf75e47ca"
ADAPTER_SHA = "f59a813c962d49ed68fea8739d9811fe5dd9e5aed94b13b4913d931e40500078"
ARCHIVE_SHA = "3f8ec650fbbbc5f64cafedffcb54ca47022aefa0ac9c9599411fbe4132fd844a"
SPLITS = ("eval_v2_holdout.jsonl", "eval_training_holdout.jsonl")
ALLOWED = ("adapter_model.safetensors", "adapter_config.json", "tokenizer.json", "tokenizer_config.json",
           "vocab.json", "merges.txt", "special_tokens_map.json", "added_tokens.json", "chat_template.jinja")
PORT = 18765

def sha256(path):
    with path.open("rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest()

def extract_verified(archive, dest):
    if sha256(archive) != ARCHIVE_SHA:
        raise ValueError("Expected the original uploaded guardianlm-experiment-v2.zip")
    dest.mkdir()
    with zipfile.ZipFile(archive) as z:
        if z.testzip() is not None:
            raise ValueError("Corrupt archive")
        manifest = json.loads(z.read("manifest.json"))
        if manifest["base"] != BASE or manifest["revision"] != REVISION or manifest["experiment"] != "nano-v0.2":
            raise ValueError("Unexpected experiment")
        for name in ALLOWED:
            member = "adapter/" + name
            if member in z.namelist():
                (dest/name).write_bytes(z.read(member))
    if sha256(dest/"adapter_model.safetensors") != ADAPTER_SHA:
        raise ValueError("Unexpected adapter hash")
    return manifest

def merge(adapter, target):
    import torch
    from transformers import AutoModelForCausalLM, AutoTokenizer
    from peft import PeftModel
    tokenizer = AutoTokenizer.from_pretrained(adapter, local_files_only=True, trust_remote_code=False)
    model = AutoModelForCausalLM.from_pretrained(BASE, revision=REVISION,
        torch_dtype=torch.float32, low_cpu_mem_usage=True, trust_remote_code=False)
    merged = PeftModel.from_pretrained(model, adapter, is_trainable=False).merge_and_unload(safe_merge=True)
    merged = merged.to(dtype=torch.float16)
    merged.save_pretrained(target, safe_serialization=True)
    tokenizer.save_pretrained(target)

def request(path, data=None, timeout=10):
    # Only this process's loopback server is contacted; no proxies or redirects.
    class NoRedirect(urllib.request.HTTPRedirectHandler):
        def redirect_request(self, req, fp, code, msg, headers, newurl):
            return None
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}), NoRedirect())
    body = None if data is None else json.dumps(data).encode()
    req = urllib.request.Request(f"http://127.0.0.1:{PORT}" + path, data=body,
        headers={"Content-Type":"application/json"})
    with opener.open(req, timeout=timeout) as response:
        raw = response.read(65537)
    if len(raw) > 65536:
        raise ValueError("Oversize response")
    return json.loads(raw)

def evaluate(server, model, tokenizer, log, threads):
    results = {}
    with log.open("w") as stream:
        proc = subprocess.Popen([str(server), "-m", str(model), "--host", "127.0.0.1",
            "--port", str(PORT), "-c", "2048", "-t", str(threads), "-ngl", "0", "-np", "1"],
            stdout=stream, stderr=subprocess.STDOUT)
        try:
            for _ in range(120):
                if proc.poll() is not None:
                    raise RuntimeError("Inference server stopped; see log")
                try:
                    if request("/health", timeout=2).get("status") == "ok":
                        break
                except (OSError, ValueError):
                    pass
                time.sleep(1)
            else:
                raise RuntimeError("Inference server readiness timed out")
            for split in SPLITS:
                rows = []
                for row in load_split(split):
                    prompt = tokenizer.apply_chat_template(messages(row), tokenize=False,
                        add_generation_prompt=True, enable_thinking=False)
                    started = time.monotonic()
                    try:
                        # Same raw prompt and greedy decoding as training. No grammar correction.
                        answer = request("/completion", {"prompt":prompt, "n_predict":64,
                            "temperature":0, "seed":42, "cache_prompt":False, "stream":False,
                            "stop":["<|im_end|>","<|endoftext|>"]}, timeout=90)["content"]
                        actual, error = parse(answer), None
                    except (OSError, ValueError, TypeError, KeyError) as exc:
                        actual, error = [], type(exc).__name__
                    rows.append({"id":row["id"],"expected":row["expected"],"actual":actual,
                                 "error":error,"correct":error is None and set(actual)==set(row["expected"]),
                                 "seconds":round(time.monotonic()-started,3)})
                results[split] = {"correct":sum(r["correct"] for r in rows),"cases":len(rows),
                    "errors":sum(r["error"] is not None for r in rows),
                    "median_seconds":statistics.median(r["seconds"] for r in rows),"results":rows}
                print(model.name,split,results[split]["correct"],"/",len(rows),flush=True)
        finally:
            proc.terminate()
            try:
                proc.wait(timeout=15)
            except subprocess.TimeoutExpired:
                proc.kill()
                proc.wait()
    return results

def gate(results):
    fresh, old = (results[k] for k in SPLITS)
    return (fresh["cases"] == 40 and fresh["correct"] >= 36 and fresh["errors"] == 0
            and old["cases"] == 24 and old["correct"] >= 21 and old["errors"] == 0)

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--archive", type=Path, required=True)
    ap.add_argument("--output", type=Path, required=True)
    ap.add_argument("--llama", type=Path, required=True)
    ap.add_argument("--converter-python", default=sys.executable)
    a = ap.parse_args()
    validate_splits()
    out, llama = a.output.resolve(), a.llama.resolve()
    out.mkdir(parents=True, exist_ok=False)
    reports = out/"reports"
    reports.mkdir()
    adapter, merged = out/"adapter", out/"merged"
    print("Stage 1/5: Verify checkpoint", flush=True)
    source = extract_verified(a.archive, adapter)
    print("Stage 2/5: Download foundation and merge weights", flush=True)
    merge(adapter, merged)
    fp16, q4 = out/"GuardianLM-Nano-v0.2-F16.gguf", out/"GuardianLM-Nano-v0.2-Q4_K_M.gguf"
    print("Stage 3/5: Convert to GGUF", flush=True)
    subprocess.run([a.converter_python,str(llama/"convert_hf_to_gguf.py"),str(merged),
                    "--outfile",str(fp16),"--outtype","f16"],check=True)
    binaries = llama/"build/bin"
    print("Stage 4/5: Quantize Q4_K_M", flush=True)
    subprocess.run([str(binaries/"llama-quantize"),str(fp16),str(q4),"Q4_K_M"],check=True)
    from transformers import AutoTokenizer
    tokenizer = AutoTokenizer.from_pretrained(merged,local_files_only=True,trust_remote_code=False)
    threads = max(1,min(4,os.cpu_count() or 1))
    print("Stage 5/5: Evaluate both models", flush=True)
    fp_results = evaluate(binaries/"llama-server",fp16,tokenizer,reports/"fp16-server.log",threads)
    (reports/"fp16.json").write_text(json.dumps(fp_results,indent=2))
    q_results = evaluate(binaries/"llama-server",q4,tokenizer,reports/"q4-server.log",threads)
    (reports/"q4.json").write_text(json.dumps(q_results,indent=2))
    summary = {"experiment":"nano-v0.2-gguf","base":BASE,"base_revision":REVISION,
        "adapter_sha256":ADAPTER_SHA,"archive_sha256":ARCHIVE_SHA,
        "source_reported_fresh_accuracy":source["tuned_exact_match"],
        "source_reported_regression_accuracy":source["regression_exact_match"],
        "guardian_git_revision":subprocess.check_output(["git","rev-parse","HEAD"],text=True).strip(),
        "llama_cpp_revision":subprocess.check_output(["git","-C",str(llama),"rev-parse","HEAD"],text=True).strip(),
        "fp16_bytes":fp16.stat().st_size,"fp16_sha256":sha256(fp16),
        "q4_bytes":q4.stat().st_size,"q4_sha256":sha256(q4),
        "cpu_threads":threads,"fp16_gate":gate(fp_results),"q4_gate":gate(q_results),
        "optimization_gate":gate(fp_results) and gate(q_results),
        "release_approved":False}
    (reports/"manifest.json").write_text(json.dumps(summary,indent=2))
    # Keep reports compact and separate from the model; logs stay in the Colab workspace.
    bundle = out/"guardianlm-optimization-report.zip"
    with zipfile.ZipFile(bundle,"w",zipfile.ZIP_DEFLATED) as z:
        for name in ("fp16.json","q4.json","manifest.json"):
            z.write(reports/name,name)
    print(json.dumps(summary,indent=2))
    print("Report:",bundle)
    print("Experimental model:",q4)

if __name__ == "__main__":
    main()
