// The model test app's own small layer over llama.cpp's public C API (llama.h). No Android and no JNI here, so the same file
// is compiled and tested on a computer (modeltest/native-test). One engine, one question at a time; only stop() may be called
// from another thread.
#pragma once
#include <atomic>
#include <cstdint>
#include <cstdio>
#include <functional>
#include <string>
#include <vector>

#include "llama.h"


namespace mt {

enum class Status { OK = 0, STOPPED = 1, TIMEOUT = 2, FAILED = 3, TOO_LONG = 4 };
const char * name(Status s);

struct Answer {
    Status status = Status::FAILED;
    std::string text;      // the json the grammar forced (cut off when status is not OK)
    int tokens_in = 0;     // tokens of this sentence (the shared beginning is not counted: it is read once)
    int tokens_out = 0;
    double ms_read = 0;    // reading the sentence
    double ms_write = 0;   // writing the answer
};

class Engine {
public:
    using Progress = std::function<void(float)>;   // 0..1, on the calling thread

    Engine() = default;
    ~Engine() { close(); }
    Engine(const Engine &) = delete;
    Engine & operator=(const Engine &) = delete;

    // Loads the CPU code for this phone from `lib_dir` (once per process). False when none fits.
    static bool load_cpu(const char * lib_dir, std::string & error);

    // Reads the model from an open file (the caller keeps and closes it). Weights are read into memory, never written.
    Status open(FILE * file, const Progress & progress, std::string & error);
    // Reads the text every question shares (rules, meanings, examples) once and keeps it. `keep` names a file for it as read: taken
    // when it holds this very text for this model's shape, written when not; empty = read anew. One file per model (the caller names it).
    Status prime(const std::string & prefix, const std::string & grammar, int threads, int max_out, const std::string & keep,
                 const Progress & progress, std::string & error);
    bool from_kept() const { return from_kept_; }
    // One question: `rest` is what follows the shared text. Greedy, held to the grammar.
    Answer ask(const std::string & rest, int64_t limit_ms, std::string & error);
    // A few words of the model's own about `prompt` alone: the shared text is neither read nor touched. Held to `grammar`.
    Answer tell(const std::string & prompt, const std::string & grammar, int max_out, int64_t limit_ms, std::string & error);
    void stop() { stop_.store(true); }         // ends the running call as soon as the current step ends
    void clear_stop() { stop_.store(false); }
    void close();

    int prefix_tokens() const { return n_prefix_; }
    int context_tokens() const { return n_ctx_; }
    std::string describe() const;               // "qwen3 0.6B Q4_K - Medium", from the file itself
    std::string chat_template() const;          // as it stands in the file; empty for none
    std::vector<int32_t> tokenize(const std::string & text, bool start) const;

private:
    Status decode(const std::vector<int32_t> & tokens, int pos, int seq, bool want_logits);
    bool take_kept(const std::string & keep, const std::vector<int32_t> & tokens);
    Answer run(const std::vector<int32_t> & tokens, int from, llama_sampler * grammar, int max_out, int64_t limit_ms, std::string & error);
    int32_t pick(llama_sampler * grammar);
    static bool abort_now(void * self);
    int64_t now_ms() const;

    llama_model * model_ = nullptr;
    llama_context * ctx_ = nullptr;
    llama_sampler * grammar_ = nullptr;
    const llama_vocab * vocab_ = nullptr;
    bool from_kept_ = false;
    int n_prefix_ = 0, n_ctx_ = 0, max_out_ = 0, n_batch_ = 128;
    std::vector<llama_token_data> all_, net_;   // pick()'s lists, kept so that no word costs a new one
    std::atomic<bool> stop_{false};
    std::atomic<int64_t> deadline_{0};          // 0 = none
};

}  // namespace mt
