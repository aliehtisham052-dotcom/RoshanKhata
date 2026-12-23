#include "engine.h"

#include <algorithm>
#include <chrono>
#include <cmath>
#include <mutex>

#include "ggml-backend.h"

namespace mt {

namespace {

// llama.cpp says why a file cannot be loaded only in its log ("unknown model architecture: ..."), so its error lines are kept.
std::mutex log_lock;
std::string log_tail;

void keep_errors(ggml_log_level level, const char * text, void *) {
    static bool in_error = false;
    if (level == GGML_LOG_LEVEL_ERROR) in_error = true;
    else if (level != GGML_LOG_LEVEL_CONT) in_error = false;
    if (!in_error) return;
    std::lock_guard<std::mutex> l(log_lock);
    log_tail += text;
    if (log_tail.size() > 2000) log_tail.erase(0, log_tail.size() - 2000);
}

std::string take_errors(const char * otherwise) {
    std::lock_guard<std::mutex> l(log_lock);
    std::string s = log_tail.empty() ? otherwise : log_tail;
    log_tail.clear();
    return s;
}

double since(std::chrono::steady_clock::time_point t) {
    return std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - t).count();
}

// The last 16 bytes of a kept file: a mark and the length of what stands before it.
constexpr uint64_t SEAL = 0x3154504b544d3331ull;

bool seal(const std::string & path) {
    FILE * f = std::fopen(path.c_str(), "ab");
    if (f == nullptr) return false;
    std::fseek(f, 0, SEEK_END);
    const uint64_t tail[2] = {SEAL, (uint64_t) std::ftell(f)};
    const bool ok = std::fwrite(tail, sizeof tail, 1, f) == 1;
    return std::fclose(f) == 0 && ok;
}

bool has_seal(const std::string & path) {
    FILE * f = std::fopen(path.c_str(), "rb");
    if (f == nullptr) return false;
    uint64_t tail[2] = {0, 0};
    bool ok = std::fseek(f, -(long) sizeof tail, SEEK_END) == 0;
    const long at = std::ftell(f);
    ok = ok && std::fread(tail, sizeof tail, 1, f) == 1 && tail[0] == SEAL && tail[1] == (uint64_t) at;
    std::fclose(f);
    return ok;
}

constexpr int SHARED = 0;     // the sequence that holds the shared text
constexpr int WORK = 1;       // the sequence of the question being answered

}  // namespace

const char * name(Status s) {
    switch (s) {
        case Status::OK: return "OK";
        case Status::STOPPED: return "STOPPED";
        case Status::TIMEOUT: return "TIMEOUT";
        case Status::TOO_LONG: return "TOO_LONG";
        default: return "FAILED";
    }
}

int64_t Engine::now_ms() const {
    return std::chrono::duration_cast<std::chrono::milliseconds>(std::chrono::steady_clock::now().time_since_epoch()).count();
}

bool Engine::abort_now(void * self) {
    auto * e = static_cast<Engine *>(self);
    const int64_t d = e->deadline_.load();
    return e->stop_.load() || (d != 0 && e->now_ms() >= d);
}

bool Engine::load_cpu(const char * lib_dir, std::string & error) {
    static std::once_flag once;
    std::call_once(once, [&] {
        llama_log_set(keep_errors, nullptr);
        ggml_backend_load_all_from_path(lib_dir);
        llama_backend_init();
    });
    if (ggml_backend_dev_by_type(GGML_BACKEND_DEVICE_TYPE_CPU) == nullptr) {
        error = take_errors("no CPU code for this phone was found");
        return false;
    }
    return true;
}

Status Engine::open(FILE * file, const Progress & progress, std::string & error) {
    close();
    take_errors("");
    struct Watch { Engine * e; const Progress * p; } watch{this, &progress};
    llama_model_params p = llama_model_default_params();
    p.n_gpu_layers = 0;
    // Read, not mapped: the weights are repacked for the phone's CPU as they come, so a mapped file would be in memory twice.
    p.load_mode = LLAMA_LOAD_MODE_NONE;
    p.progress_callback_user_data = &watch;
    p.progress_callback = [](float f, void * u) {
        auto * w = static_cast<Watch *>(u);
        if (*w->p) (*w->p)(f);
        return !w->e->stop_.load();
    };
    try {
        model_ = llama_model_load_from_file_ptr(file, p);
    } catch (const std::exception & x) {
        error = x.what();
        return Status::FAILED;
    }
    if (model_ == nullptr) {
        if (stop_.load()) return Status::STOPPED;
        error = take_errors("the model could not be loaded");
        return Status::FAILED;
    }
    vocab_ = llama_model_get_vocab(model_);
    return Status::OK;
}

std::vector<int32_t> Engine::tokenize(const std::string & text, bool start) const {
    if (vocab_ == nullptr) return {};
    std::vector<int32_t> out(text.size() + 8);
    const int n = llama_tokenize(vocab_, text.data(), (int32_t) text.size(), out.data(), (int32_t) out.size(), start, true);
    out.resize(n > 0 ? n : 0);
    return out;
}

Status Engine::prime(const std::string & prefix, const std::string & grammar, int threads, int max_out, const std::string & keep,
                     const Progress & progress, std::string & error) {
    if (model_ == nullptr) { error = "no model"; return Status::FAILED; }
    if (ctx_ != nullptr) { llama_free(ctx_); ctx_ = nullptr; }
    if (grammar_ != nullptr) { llama_sampler_free(grammar_); grammar_ = nullptr; }
    take_errors("");
    const std::vector<int32_t> tokens = tokenize(prefix, true);
    if (tokens.empty()) { error = "the shared text could not be read"; return Status::FAILED; }
    n_prefix_ = (int) tokens.size();
    max_out_ = max_out;

    llama_context_params c = llama_context_default_params();
    // Only as long as needed: every kept token costs memory. 256 tokens are left for the sentence itself.
    const int room = n_prefix_ + 256 + max_out;
    c.n_ctx = (uint32_t) ((room + 255) / 256 * 256);
    c.n_batch = c.n_ubatch = (uint32_t) n_batch_;
    c.n_seq_max = 2;
    // Only the last token's scores are read; the default would hold n_batch rows of 150,000. Never under n_seq_max: llama.cpp aborts.
    c.n_outputs_max = c.n_seq_max;
    c.kv_unified = true;          // the question's sequence shares the kept text
    c.n_threads = c.n_threads_batch = threads;
    c.abort_callback = abort_now;
    c.abort_callback_data = this;
    c.no_perf = true;
    try {
        ctx_ = llama_init_from_model(model_, c);
        if (ctx_ != nullptr) grammar_ = llama_sampler_init_grammar(vocab_, grammar.c_str(), "root");
    } catch (const std::exception & x) {
        error = x.what();
        return Status::FAILED;
    }
    if (ctx_ == nullptr) { error = take_errors("not enough memory for the model's working space"); return Status::FAILED; }
    if (grammar_ == nullptr) { error = take_errors("the answer's grammar was refused"); return Status::FAILED; }
    n_ctx_ = (int) llama_n_ctx(ctx_);

    deadline_.store(0);
    from_kept_ = !keep.empty() && take_kept(keep, tokens);
    if (from_kept_) { if (progress) progress(1.0f); return stop_.load() ? Status::STOPPED : Status::OK; }
    for (int at = 0; at < n_prefix_; at += n_batch_) {
        const int n = std::min(n_batch_, n_prefix_ - at);
        const Status s = decode({tokens.begin() + at, tokens.begin() + at + n}, at, SHARED, false);
        if (s != Status::OK) { error = take_errors("reading the shared text failed"); n_prefix_ = 0; return s; }
        if (progress) progress((float) (at + n) / (float) n_prefix_);
    }
    if (!keep.empty()) {
        // Written whole under another name first: a phone that ends the app in the middle leaves no half file behind.
        const std::string part = keep + ".part";
        if (llama_state_seq_save_file(ctx_, part.c_str(), SHARED, tokens.data(), tokens.size()) == 0 || !seal(part) || std::rename(part.c_str(), keep.c_str()) != 0)
            std::remove(part.c_str());
    }
    return Status::OK;
}

// The shared text as kept in a file, when it is this very text. Anything else (another text, a cut or foreign file) is not taken.
bool Engine::take_kept(const std::string & keep, const std::vector<int32_t> & tokens) {
    // Only a file that was written to its end: llama.cpp aborts the whole app on one that was cut.
    if (!has_seal(keep)) { std::remove(keep.c_str()); return false; }
    std::vector<int32_t> held(tokens.size() + 1);
    size_t n = 0;
    bool ok = false;
    try {
        ok = llama_state_seq_load_file(ctx_, keep.c_str(), SHARED, held.data(), held.size(), &n) != 0;
    } catch (const std::exception &) { ok = false; }
    held.resize(ok ? n : 0);
    if (ok && held == tokens && llama_memory_seq_pos_max(llama_get_memory(ctx_), SHARED) == (int) tokens.size() - 1) return true;
    llama_memory_clear(llama_get_memory(ctx_), true);
    std::remove(keep.c_str());
    take_errors("");
    return false;
}

Status Engine::decode(const std::vector<int32_t> & tokens, int pos, int seq, bool want_logits) {
    llama_batch b = llama_batch_init((int32_t) tokens.size(), 0, 1);
    b.n_tokens = (int32_t) tokens.size();
    for (int i = 0; i < b.n_tokens; i++) {
        b.token[i] = tokens[i];
        b.pos[i] = pos + i;
        b.n_seq_id[i] = 1;
        b.seq_id[i][0] = seq;
        b.logits[i] = want_logits && i == b.n_tokens - 1;
    }
    int r;
    try { r = llama_decode(ctx_, b); } catch (const std::exception &) { r = -1; }
    llama_batch_free(b);
    if (r == 0) return Status::OK;
    if (stop_.load()) return Status::STOPPED;
    if (r == 2) return Status::TIMEOUT;
    return Status::FAILED;
}

// The best next token the grammar allows, looked for in wider and wider nets: the best of all, the best 256, the best 8192, then
// every one (about 150,000: a fifth of a second). The grammar only takes tokens away, so the best one left in a net of the best is the
// best one there is: the same token as putting all of them through at once.
int32_t Engine::pick(llama_sampler * grammar) {
    const float * logits = llama_get_logits_ith(ctx_, -1);
    if (logits == nullptr) return -1;
    const int n = llama_vocab_n_tokens(vocab_);
    all_.resize(n);
    for (int i = 0; i < n; i++) all_[i] = {i, logits[i], 0.0f};
    auto better = [](const llama_token_data & a, const llama_token_data & b) { return a.logit != b.logit ? a.logit > b.logit : a.id < b.id; };
    for (int net : {1, 256, 8192, n}) {
        if (net < n) std::nth_element(all_.begin(), all_.begin() + net - 1, all_.end(), better);
        net_.assign(all_.begin(), all_.begin() + std::min(net, n));
        llama_token_data_array a{net_.data(), net_.size(), -1, false};
        llama_sampler_apply(grammar, &a);
        const llama_token_data * ok = nullptr;
        for (size_t i = 0; i < a.size; i++) if (a.data[i].logit != -INFINITY && (ok == nullptr || better(a.data[i], *ok))) ok = &a.data[i];
        if (ok != nullptr) return ok->id;
    }
    return -1;
}

Answer Engine::ask(const std::string & rest, int64_t limit_ms, std::string & error) {
    if (ctx_ == nullptr || n_prefix_ == 0) { error = "the model is not ready"; return {}; }
    return run(tokenize(rest, false), n_prefix_, grammar_, max_out_, limit_ms, error);
}

Answer Engine::tell(const std::string & prompt, const std::string & grammar, int max_out, int64_t limit_ms, std::string & error) {
    if (ctx_ == nullptr || n_prefix_ == 0) { error = "the model is not ready"; return {}; }
    llama_sampler * g = nullptr;
    try { g = llama_sampler_init_grammar(vocab_, grammar.c_str(), "root"); } catch (const std::exception &) { g = nullptr; }
    if (g == nullptr) { error = take_errors("the grammar was refused"); return {}; }
    const Answer a = run(tokenize(prompt, true), 0, g, max_out, limit_ms, error);
    llama_sampler_free(g);
    return a;
}

// `from` = where the words stand: after the kept text (a question), or at the start of a sequence of their own (0).
Answer Engine::run(const std::vector<int32_t> & tokens, int from, llama_sampler * grammar, int max_out, int64_t limit_ms, std::string & error) {
    Answer out;
    take_errors("");
    const auto t0 = std::chrono::steady_clock::now();
    deadline_.store(limit_ms > 0 ? now_ms() + limit_ms : 0);
    out.tokens_in = (int) tokens.size();
    // The kept text keeps its room either way.
    if (tokens.empty() || n_prefix_ + out.tokens_in + max_out > n_ctx_) {
        error = "the sentence is too long";
        out.status = Status::TOO_LONG;
        return out;
    }
    llama_memory_t mem = llama_get_memory(ctx_);
    // A question gets a copy of the kept text's state. qwen3.5 has recurrent layers whose state cannot be cut back to an earlier
    // word, so it never touches the kept sequence itself.
    llama_memory_seq_rm(mem, WORK, -1, -1);
    if (from > 0) llama_memory_seq_cp(mem, SHARED, WORK, -1, -1);
    llama_sampler_reset(grammar);

    Status s = Status::OK;
    for (int at = 0; at < out.tokens_in && s == Status::OK; at += n_batch_) {
        const int n = std::min(n_batch_, out.tokens_in - at);
        s = decode({tokens.begin() + at, tokens.begin() + at + n}, from + at, WORK, at + n == out.tokens_in);
    }
    out.ms_read = since(t0);
    const auto t1 = std::chrono::steady_clock::now();
    int pos = from + out.tokens_in;
    while (s == Status::OK) {
        const int32_t t = pick(grammar);
        if (t < 0) { error = "the grammar allows no word here"; s = Status::FAILED; break; }
        if (llama_vocab_is_eog(vocab_, t)) break;
        if (out.tokens_out >= max_out) { s = Status::TOO_LONG; error = "the answer did not end"; break; }
        char piece[256];
        const int n = llama_token_to_piece(vocab_, t, piece, sizeof piece, 0, false);
        if (n > 0) out.text.append(piece, n);
        out.tokens_out++;
        try { llama_sampler_accept(grammar, t); } catch (const std::exception & x) { error = x.what(); s = Status::FAILED; break; }
        if (abort_now(this)) { s = stop_.load() ? Status::STOPPED : Status::TIMEOUT; break; }
        s = decode({t}, pos++, WORK, true);
    }
    llama_memory_seq_rm(mem, WORK, -1, -1);
    deadline_.store(0);
    out.ms_write = since(t1);
    out.status = s;
    if (s == Status::FAILED && error.empty()) error = take_errors("the model stopped with an error");
    return out;
}

std::string Engine::describe() const {
    if (model_ == nullptr) return "";
    char b[256] = {0};
    llama_model_desc(model_, b, sizeof b);
    return b;
}

std::string Engine::chat_template() const {
    const char * t = model_ == nullptr ? nullptr : llama_model_chat_template(model_, nullptr);
    return t == nullptr ? "" : t;
}

void Engine::close() {
    if (grammar_ != nullptr) llama_sampler_free(grammar_);
    if (ctx_ != nullptr) llama_free(ctx_);
    if (model_ != nullptr) llama_model_free(model_);
    grammar_ = nullptr; ctx_ = nullptr; model_ = nullptr; vocab_ = nullptr;
    n_prefix_ = n_ctx_ = 0;
}

}  // namespace mt
