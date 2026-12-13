"""Experimental supervised LoRA training. Requires a CUDA GPU; no paid API."""
import argparse
import json
import random
import time
from pathlib import Path
from guardianlm.training_data import load_split, validate_splits

BASE = "Qwen/Qwen3-0.6B"
SYSTEM = ("Classify phone health questions into the smallest relevant set of topics: "
          "battery (charge or power), storage (file space), memory (RAM or slowness), "
          "thermal (heat), security (suspected malware), summary (overall health alone). "
          "Use previous topics only for vague follow-ups. Output only JSON with a topics array. "
          "Never execute actions.")

def messages(row):
    return [{"role":"system","content":SYSTEM},
            {"role":"user","content":json.dumps({"question":row["message"],"previous_topics":row["previous"]})}]

def parse(text):
    from intelligence.conversation import TOPICS
    value = json.loads(text.strip())
    if not isinstance(value, dict) or set(value) != {"topics"}:
        raise ValueError("Invalid output")
    topics = value["topics"]
    if (not isinstance(topics, list) or not topics or any(t not in TOPICS for t in topics)
            or len(set(topics)) != len(topics) or ("summary" in topics and len(topics) != 1)):
        raise ValueError("Invalid topics")
    return topics

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--output", default="guardianlm-run")
    ap.add_argument("--epochs", type=int, default=2, choices=range(1,6))
    ap.add_argument("--revision", default="c1899de289a04d12100db370d81485cdf75e47ca")
    args = ap.parse_args()
    counts = validate_splits()
    import torch
    from transformers import AutoModelForCausalLM, AutoTokenizer, set_seed
    from peft import LoraConfig, get_peft_model
    if not torch.cuda.is_available():
        raise SystemExit("CUDA GPU required. In Colab choose a GPU runtime, then retry.")
    set_seed(42)
    random.seed(42)
    out = Path(args.output)
    out.mkdir(parents=True, exist_ok=False)
    tokenizer = AutoTokenizer.from_pretrained(BASE, revision=args.revision, trust_remote_code=False)
    model = AutoModelForCausalLM.from_pretrained(BASE, revision=args.revision,
        torch_dtype=torch.float16, trust_remote_code=False).to("cuda")
    revision = getattr(model.config, "_commit_hash", None) or args.revision
    train = load_split("train_topics.jsonl") + load_split("train_topics_v2_extra.jsonl")
    holdout = load_split("eval_v2_holdout.jsonl")
    regression = load_split("eval_training_holdout.jsonl")
    def prompt(row):
        ids = tokenizer.apply_chat_template(messages(row), tokenize=True, add_generation_prompt=True, enable_thinking=False)
        return torch.tensor([ids], dtype=torch.long, device="cuda")
    @torch.no_grad()
    def evaluate(net, cases):
        net.eval()
        rows = []
        for row in cases:
            start = time.monotonic()
            ids = prompt(row)
            try:
                output = net.generate(ids, attention_mask=torch.ones_like(ids), max_new_tokens=64,
                    do_sample=False, pad_token_id=tokenizer.eos_token_id)
                prediction = parse(tokenizer.decode(output[0, ids.shape[1]:], skip_special_tokens=True))
                error = None
            except (ValueError, TypeError, KeyError):
                prediction, error = [], "invalid_output"
            rows.append({"id":row["id"],"expected":row["expected"],"actual":prediction,"error":error,
                         "correct":error is None and set(prediction)==set(row["expected"]),
                         "seconds":round(time.monotonic()-start,3)})
        return {"exact_match":sum(r["correct"] for r in rows)/len(rows),
                "errors":sum(r["error"] is not None for r in rows),"results":rows}
    baseline = evaluate(model, holdout)
    (out/"baseline.json").write_text(json.dumps(baseline,indent=2))
    model = get_peft_model(model, LoraConfig(r=8,lora_alpha=16,lora_dropout=.05,
        target_modules=["q_proj","k_proj","v_proj","o_proj"],task_type="CAUSAL_LM"))
    model.print_trainable_parameters()
    model.config.use_cache = False
    # PEFT normally upcasts adapter parameters; explicitly ensure optimizer uses FP32 trainable weights.
    for param in model.parameters():
        if param.requires_grad:
            param.data = param.data.float()
    optimizer = torch.optim.AdamW([p for p in model.parameters() if p.requires_grad],lr=5e-5)
    losses = []
    for epoch in range(args.epochs):
        model.train()
        random.shuffle(train)
        for row in train:
            prefix = prompt(row)
            target = tokenizer.encode(json.dumps({"topics":row["expected"]},separators=(",",":")),
                                      add_special_tokens=False) + [tokenizer.eos_token_id]
            suffix = torch.tensor([target],dtype=torch.long,device="cuda")
            ids = torch.cat([prefix,suffix],dim=1)
            labels = ids.clone()
            labels[:,:prefix.shape[1]] = -100
            optimizer.zero_grad(set_to_none=True)
            with torch.autocast("cuda",dtype=torch.float16):
                loss = model(input_ids=ids,attention_mask=torch.ones_like(ids),labels=labels).loss
            if not torch.isfinite(loss):
                raise RuntimeError("Nonfinite loss; training aborted")
            loss.backward()
            torch.nn.utils.clip_grad_norm_([p for p in model.parameters() if p.requires_grad],1.0,error_if_nonfinite=True)
            optimizer.step()
            losses.append(float(loss.detach()))
        print(f"Epoch {epoch+1}: loss={sum(losses[-len(train):])/len(train):.4f}",flush=True)
    model.config.use_cache = True
    model.save_pretrained(out/"adapter",safe_serialization=True)
    tokenizer.save_pretrained(out/"adapter")
    tuned = evaluate(model, holdout)
    regression_result = evaluate(model, regression)
    (out/"regression.json").write_text(json.dumps(regression_result,indent=2))
    (out/"tuned.json").write_text(json.dumps(tuned,indent=2))
    manifest = {"experiment":"nano-v0.2","training_examples":len(train),"holdout_examples":len(holdout),
                "regression_exact_match":regression_result["exact_match"],"regression_errors":regression_result["errors"],
                "learning_rate":5e-5,"base":BASE,"revision":revision,"dataset_counts":counts,"epochs":args.epochs,
                "seed":42,"gpu":torch.cuda.get_device_name(0),"baseline_exact_match":baseline["exact_match"],
                "tuned_exact_match":tuned["exact_match"],"baseline_errors":baseline["errors"],"tuned_errors":tuned["errors"],
                "training_losses":losses,"release_approved":False}
    (out/"manifest.json").write_text(json.dumps(manifest,indent=2))
    print(json.dumps({k:v for k,v in manifest.items() if k!="training_losses"},indent=2))

if __name__ == "__main__":
    main()
