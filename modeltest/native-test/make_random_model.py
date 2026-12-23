#!/usr/bin/env python3
"""Writes a model file of random numbers with the shape of Qwen3 or Qwen3.5, for testing the native code without any real model.

    PYTHONPATH=<llama.cpp>/gguf-py python3 make_random_model.py <llama.cpp> qwen3|qwen35 OUT.gguf [--real | --real2b]

The tokenizer is the real one (llama.cpp keeps it in models/ggml-vocab-*.gguf); every weight is random, so what it says means
nothing: the test is that it loads, stays inside the grammar, stops, and gives the same answer twice. --real: the layer sizes of
Qwen3-0.6B / Qwen3.5-0.8B (their config.json), to measure memory and time; 1-2 GB as written, llama-quantize brings it down.
--real2b: Qwen3.5-2B's.
"""
import sys
from pathlib import Path

import numpy as np
from gguf import GGUFReader, GGUFWriter

SMALL = dict(n_layer=4, n_embd=128, n_ff=256, n_head=2, n_kv=1, head=64, ssm_heads=2, ssm_state=32)
REAL = {"qwen3": dict(n_layer=28, n_embd=1024, n_ff=3072, n_head=16, n_kv=8, head=128),
        "qwen35": dict(n_layer=24, n_embd=1024, n_ff=3584, n_head=8, n_kv=2, head=256, ssm_heads=16, ssm_state=128)}
TWO_B = dict(n_layer=24, n_embd=2048, n_ff=6144, n_head=8, n_kv=2, head=256, ssm_heads=16, ssm_state=128)
VOCAB = {"qwen3": ("ggml-vocab-qwen2.gguf", 151936), "qwen35": ("ggml-vocab-qwen35.gguf", 248320)}


def main(llama, arch, out, real, two_b=False):
    p = TWO_B if two_b else REAL[arch] if real else SMALL
    real = real or two_b
    name, n_vocab = VOCAB[arch]
    v = GGUFReader(Path(llama) / "models" / name)
    tokens = [bytes(v.fields["tokenizer.ggml.tokens"].parts[i]) for i in v.fields["tokenizer.ggml.tokens"].data]
    types = [int(v.fields["tokenizer.ggml.token_type"].parts[i][0]) for i in v.fields["tokenizer.ggml.token_type"].data]
    merges = [str(bytes(v.fields["tokenizer.ggml.merges"].parts[i]), "utf-8") for i in v.fields["tokenizer.ggml.merges"].data]
    if real:
        n = len(tokens)
        tokens += [f"[PAD{i}]".encode() for i in range(n, n_vocab)]
        types += [5] * (n_vocab - n)
    n_vocab = len(tokens)
    w = GGUFWriter(out, arch, use_temp_file=real)
    w.add_name("random " + arch)
    w.add_block_count(p["n_layer"]); w.add_context_length(8192); w.add_embedding_length(p["n_embd"]); w.add_feed_forward_length(p["n_ff"])
    w.add_head_count(p["n_head"]); w.add_head_count_kv(p["n_kv"]); w.add_key_length(p["head"]); w.add_value_length(p["head"])
    w.add_layer_norm_rms_eps(1e-6); w.add_rope_freq_base(1e6)
    if arch == "qwen35":
        third = p["head"] // 4 // 2
        w.add_rope_dimension_count(p["head"] // 4)
        w.add_rope_dimension_sections([third - 2 * (third // 3), third // 3, third // 3, 0])
        w.add_ssm_conv_kernel(4); w.add_ssm_inner_size(p["ssm_heads"] * p["ssm_state"]); w.add_ssm_state_size(p["ssm_state"])
        w.add_ssm_time_step_rank(p["ssm_heads"]); w.add_ssm_group_count(p["ssm_heads"]); w.add_uint32("qwen35.full_attention_interval", 4)
    w.add_tokenizer_model("gpt2"); w.add_tokenizer_pre("qwen2" if arch == "qwen3" else "qwen35")
    w.add_token_list(tokens); w.add_token_types(types); w.add_token_merges(merges)
    w.add_eos_token_id(tokens.index(b"<|im_end|>")); w.add_pad_token_id(tokens.index(b"<|endoftext|>")); w.add_add_bos_token(False)

    rng = np.random.default_rng(313)
    e, ff, q, kv = p["n_embd"], p["n_ff"], p["head"] * p["n_head"], p["head"] * p["n_kv"]

    def put(tensor, *shape, one=False, dtype=np.float32):           # shape as ggml writes it: columns first
        a = np.ones(shape[::-1], dtype)
        if not one:                                                  # row blocks: a whole table of 32-bit numbers would not fit
            for i in range(0, len(a), 8192):
                a[i:i + 8192] = rng.standard_normal(a[i:i + 8192].shape, np.float32) * 0.05
        w.add_tensor(tensor, a)

    half = np.float16
    put("token_embd.weight", e, n_vocab, dtype=half)
    put("output_norm.weight", e, one=True)
    for i in range(p["n_layer"]):
        b = f"blk.{i}."
        put(b + "attn_norm.weight", e, one=True)
        if arch == "qwen35":
            put(b + "post_attention_norm.weight", e, one=True)
        else:
            put(b + "ffn_norm.weight", e, one=True)
        if arch == "qwen3" or (i + 1) % 4 == 0:
            put(b + "attn_q.weight", e, q * (2 if arch == "qwen35" else 1), dtype=half)
            put(b + "attn_k.weight", e, kv, dtype=half); put(b + "attn_v.weight", e, kv, dtype=half); put(b + "attn_output.weight", q, e, dtype=half)
            put(b + "attn_q_norm.weight", p["head"], one=True); put(b + "attn_k_norm.weight", p["head"], one=True)
        else:
            h, s = p["ssm_heads"], p["ssm_state"]
            d = h * s
            put(b + "attn_qkv.weight", e, 3 * d, dtype=half); put(b + "attn_gate.weight", e, d, dtype=half)
            put(b + "ssm_conv1d.weight", 4, 3 * d); put(b + "ssm_dt.bias", h); put(b + "ssm_a", h)
            put(b + "ssm_beta.weight", e, h, dtype=half); put(b + "ssm_alpha.weight", e, h, dtype=half)
            put(b + "ssm_norm.weight", s, one=True); put(b + "ssm_out.weight", d, e, dtype=half)
        put(b + "ffn_gate.weight", e, ff, dtype=half); put(b + "ffn_up.weight", e, ff, dtype=half); put(b + "ffn_down.weight", ff, e, dtype=half)
    w.write_header_to_file(); w.write_kv_data_to_file(); w.write_tensors_to_file(); w.close()
    print(f"{out}: {arch}, {p['n_layer']} layers, {n_vocab} tokens, {Path(out).stat().st_size / 1e6:.0f} MB")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2], sys.argv[3], "--real" in sys.argv[4:], "--real2b" in sys.argv[4:])
