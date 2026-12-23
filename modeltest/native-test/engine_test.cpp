// The native layer on a computer, with a model of random numbers (make_random_model.py): no phone and no real model needed.
//   engine_test LIB_DIR MODEL.gguf ASSETS_DIR [threads] [sentences] [longest answer]
// It proves: the file loads through an open descriptor; the shared text and the sentence give the same words apart as in one piece;
// every finished answer is inside the grammar's shape; the same sentence gives the same answer again after other sentences, after a
// stop and after a time-out (the kept text is not spoiled); stop and time-out really end the call. A real answer needs a real model.
#include <atomic>
#include <chrono>
#include <cstring>
#include <fstream>
#include <iostream>
#include <sstream>
#include <thread>

#include "../src/main/cpp/engine.h"

static int faults = 0;
#define CHECK(ok, what) do { if (!(ok)) { faults++; std::cout << "FAIL " << what << "\n"; } } while (0)

static std::string file(const std::string & p) { std::ifstream f(p, std::ios::binary); std::stringstream s; s << f.rdbuf(); return s.str(); }

static long status_kb(const char * key) {
    std::ifstream f("/proc/self/status");
    for (std::string l; std::getline(f, l);) if (l.rfind(key, 0) == 0) return std::stol(l.substr(strlen(key)));
    return -1;
}

int main(int argc, char ** argv) {
    if (argc < 4) { std::cerr << "engine_test LIB_DIR MODEL ASSETS [threads] [sentences] [longest answer]\n"; return 2; }
    const std::string assets = std::string(argv[3]) + "/";
    const int threads = argc > 4 ? atoi(argv[4]) : 2;
    const size_t limit = argc > 5 ? (size_t) atoi(argv[5]) : 6;
    const std::string shared = file(assets + "prompt.txt"), before = file(assets + "prompt_before.txt"), after = file(assets + "prompt_after.txt"),
                      grammar = file(assets + "grammar.gbnf");
    const int max_out = argc > 6 ? atoi(argv[6]) : 48;   // random numbers never end a string by themselves
    std::string error;
    CHECK(mt::Engine::load_cpu(argv[1], error), "cpu library: " << error);
    mt::Engine e;

    FILE * bad = fopen((assets + "labels.tsv").c_str(), "rb");
    CHECK(e.open(bad, {}, error) == mt::Status::FAILED && !error.empty(), "a file that is no model must be refused with a reason");
    std::cout << "not a model: " << error.substr(0, 120) << "\n";
    fclose(bad);

    FILE * f = fopen(argv[2], "rb");
    int steps = 0;
    const auto t0 = std::chrono::steady_clock::now();
    CHECK(e.open(f, [&](float) { steps++; }, error) == mt::Status::OK, "open: " << error);
    fclose(f);
    CHECK(steps > 0, "loading reports its progress");
    const auto t1 = std::chrono::steady_clock::now();
    const mt::Status primed = e.prime(shared, grammar, threads, max_out, "", {}, error);
    CHECK(primed == mt::Status::OK, "prime: " << error);
    if (faults) return 1;
    const auto t2 = std::chrono::steady_clock::now();
    auto s = [](auto a, auto b) { return std::chrono::duration<double>(b - a).count(); };
    std::cout << e.describe() << ": load " << s(t0, t1) << " s, shared text " << e.prefix_tokens() << " tokens in " << s(t1, t2) << " s, context "
              << e.context_tokens() << "\n";

    std::vector<std::string> said = {"Karim ne 500 diye", "اکرم نے 1200 روپے ادا کیے", "करीम को 700 दिए", "how much did we sell today so far 🙂", "Bilal 1100", "x"};
    if (said.size() > limit) said.resize(limit);
    std::vector<std::string> first;
    double read = 0, write = 0; int in = 0, out = 0;
    for (const auto & x : said) {
        const std::string rest = before + x + after;
        std::vector<int32_t> a = e.tokenize(shared, true);
        for (int32_t t : e.tokenize(rest, false)) a.push_back(t);
        CHECK(a == e.tokenize(shared + rest, true), "the text in two pieces gives other words than in one: " << x);
        const mt::Answer r = e.ask(rest, 0, error);
        CHECK(r.status == mt::Status::OK || r.status == mt::Status::TOO_LONG, "ask: " << mt::name(r.status) << " " << error);
        CHECK(r.text.rfind("{", 0) == 0 && r.text.find("\"meaning\":") != std::string::npos, "outside the grammar: " << r.text);
        if (r.status == mt::Status::OK) CHECK(r.text.back() == '}', "a finished answer is not closed: " << r.text);
        first.push_back(r.text);
        read += r.ms_read; write += r.ms_write; in += r.tokens_in; out += r.tokens_out;
        std::cout << mt::name(r.status) << " " << r.tokens_in << "+" << r.tokens_out << " tokens, " << r.text.substr(0, 110) << "\n";
    }
    std::cout << "sentence: " << in * 1000.0 / read << " tokens/s read, " << out * 1000.0 / write << " tokens/s written\n";

    auto same = [&](const char * when) {
        const mt::Answer r = e.ask(before + said[0] + after, 0, error);
        CHECK(r.text == first[0], "another answer to the same sentence " << when);
    };
    same("after the others");
    // The model's own words about a text of its own: the kept text is neither read nor spoiled.
    const std::string words = "root ::= [^\\x00-\\x1f{}<>|]{8,240}";
    const mt::Answer own = e.tell(before + "Result: 500" + after, words, 24, 0, error);
    CHECK((own.status == mt::Status::OK || own.status == mt::Status::TOO_LONG) && !own.text.empty(), "tell: " << mt::name(own.status) << " " << error);
    CHECK(own.text.find_first_of("{}<>|\n") == std::string::npos, "tell is outside its grammar: " << own.text);
    CHECK(e.tell(before + "Result: 500" + after, words, 24, 0, error).text == own.text, "tell says something else the second time");
    same("after the model's own words");
    CHECK(e.tell(before + "Result: 500" + after, words, 24, 1, error).status == mt::Status::TIMEOUT, "tell keeps the time limit");
    same("after its time-out");
    const auto tl = std::chrono::steady_clock::now();
    mt::Answer late = e.ask(before + said[0] + after, 1, error);
    CHECK(late.status == mt::Status::TIMEOUT, "1 ms must be too short, got " << mt::name(late.status));
    std::cout << "a time-out ends in " << s(tl, std::chrono::steady_clock::now()) * 1000 << " ms\n";
    same("after a time-out");
    for (int wait : {0, 3, 15, 40}) {
        std::thread stopper([&] { std::this_thread::sleep_for(std::chrono::milliseconds(wait)); e.stop(); });
        const mt::Answer r = e.ask(before + said[1 % said.size()] + after, 0, error);
        stopper.join();
        CHECK(r.status == mt::Status::STOPPED || r.status == mt::Status::OK || r.status == mt::Status::TOO_LONG, "stop: " << mt::name(r.status));
        CHECK(e.ask(before + said[0] + after, 0, error).status == mt::Status::STOPPED, "a stop holds until it is cleared");
        e.clear_stop();
        same("after a stop");
    }
    CHECK(e.ask(before + std::string(4000, 'k') + after, 0, error).status == mt::Status::TOO_LONG, "a page is not a sentence");
    same("after a page");
    // Stopped while the shared text is read, then loaded again.
    CHECK(e.prime(shared, grammar, threads, max_out, "", [&](float) { e.stop(); }, error) == mt::Status::STOPPED, "stop while reading the shared text");
    e.clear_stop();
    CHECK(e.prime(shared, "root ::= (", threads, 200, "", {}, error) == mt::Status::FAILED, "a broken grammar is said");
    CHECK(e.prime(shared, grammar, threads, max_out, "", {}, error) == mt::Status::OK, "prime again: " << error);
    same("after reading the shared text again");
    // The shared text kept in a file: written, taken again, and never taken when it is cut or of another text.
    const std::string kept = std::string(argv[2]) + ".kept";
    std::remove(kept.c_str());
    CHECK(e.prime(shared, grammar, threads, max_out, kept, {}, error) == mt::Status::OK && !e.from_kept(), "first time: read, not taken");
    same("while it is written to a file");
    const auto tk = std::chrono::steady_clock::now();
    CHECK(e.prime(shared, grammar, threads, max_out, kept, {}, error) == mt::Status::OK && e.from_kept(), "second time: taken from the file");
    std::cout << "taken from " << file(kept).size() / 1000000 << " MB in " << s(tk, std::chrono::steady_clock::now()) << " s\n";
    same("taken from the file");
    e.ask(before + said[1 % said.size()] + after, 0, error);
    same("taken from the file, after another");
    CHECK(e.prime(shared + "x", grammar, threads, max_out, kept, {}, error) == mt::Status::OK && !e.from_kept(), "another text must not be taken");
    { std::string all = file(kept); std::ofstream(kept, std::ios::binary) << all.substr(0, all.size() / 2); }
    CHECK(e.prime(shared, grammar, threads, max_out, kept, {}, error) == mt::Status::OK && !e.from_kept(), "half a file must not be taken");
    same("after half a file");
    std::remove(kept.c_str());
    std::cout << "peak " << status_kb("VmHWM:") / 1024 << " MB, now " << status_kb("VmRSS:") / 1024 << " MB\n";
    e.close();
    std::cout << "after close " << status_kb("VmRSS:") / 1024 << " MB\n";
    CHECK(e.ask("x", 0, error).status == mt::Status::FAILED, "a closed model answers nothing");
    std::cout << (faults ? "FAILED " : "OK ") << faults << " faults\n";
    return faults ? 1 : 0;
}
