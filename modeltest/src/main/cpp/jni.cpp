// The door between Kotlin (ModelNative) and engine.cpp. Text crosses as UTF-8 bytes, never as jstring: the JVM's own "modified
// UTF-8" would break an emoji and refuse a character the model cut in half.
#include <jni.h>
#include <unistd.h>

#include <string>

#include "engine.h"

namespace {

std::string bytes(JNIEnv * env, jbyteArray a) {
    const jsize n = env->GetArrayLength(a);
    std::string s((size_t) n, '\0');
    env->GetByteArrayRegion(a, 0, n, reinterpret_cast<jbyte *>(&s[0]));
    return s;
}

jbyteArray bytes(JNIEnv * env, const std::string & s) {
    jbyteArray a = env->NewByteArray((jsize) s.size());
    if (a != nullptr) env->SetByteArrayRegion(a, 0, (jsize) s.size(), reinterpret_cast<const jbyte *>(s.data()));
    return a;
}

// "STATUS\ttokens in\ttokens out\tms reading\tms writing\terror on one line\n" and then the model's text as it is.
std::string pack(const mt::Answer & a, std::string error) {
    for (char & c : error) if (c == '\t' || c == '\n' || c == '\r') c = ' ';
    char head[160];
    snprintf(head, sizeof head, "%s\t%d\t%d\t%.1f\t%.1f\t", mt::name(a.status), a.tokens_in, a.tokens_out, a.ms_read, a.ms_write);
    return head + error + "\n" + a.text;
}

std::string pack(mt::Status s, const std::string & error, int tokens = 0) {
    mt::Answer a;
    a.status = s;
    a.tokens_in = tokens;
    return pack(a, error);
}

mt::Engine * of(jlong h) { return reinterpret_cast<mt::Engine *>(h); }

mt::Engine::Progress progress(JNIEnv * env, jobject listener) {
    jmethodID on = env->GetMethodID(env->GetObjectClass(listener), "onProgress", "(F)V");
    if (on == nullptr) { env->ExceptionClear(); return {}; }
    return [env, listener, on](float f) {
        env->CallVoidMethod(listener, on, f);
        if (env->ExceptionCheck()) env->ExceptionClear();
    };
}

}  // namespace

#define MT(name) Java_com_innovation313_modeltest_ModelNative_##name

extern "C" JNIEXPORT jlong JNICALL MT(create)(JNIEnv *, jobject) { return reinterpret_cast<jlong>(new mt::Engine()); }

extern "C" JNIEXPORT jbyteArray JNICALL MT(open)(JNIEnv * env, jobject, jlong h, jbyteArray lib_dir, jint fd, jobject listener) {
    std::string error;
    if (!mt::Engine::load_cpu(bytes(env, lib_dir).c_str(), error)) return bytes(env, pack(mt::Status::FAILED, error));
    const int mine = dup(fd);
    if (mine < 0 || lseek(mine, 0, SEEK_SET) != 0) {
        if (mine >= 0) ::close(mine);
        return bytes(env, pack(mt::Status::FAILED, "the file is not on the phone itself (it cannot be read from the start)"));
    }
    FILE * f = fdopen(mine, "rb");
    if (f == nullptr) { ::close(mine); return bytes(env, pack(mt::Status::FAILED, "the file could not be opened")); }
    const mt::Status s = of(h)->open(f, progress(env, listener), error);
    fclose(f);
    return bytes(env, pack(s, error));
}

extern "C" JNIEXPORT jbyteArray JNICALL MT(prime)(JNIEnv * env, jobject, jlong h, jbyteArray prefix, jbyteArray grammar, jint threads,
                                                  jint max_out, jbyteArray keep, jobject listener) {
    std::string error;
    const mt::Status s = of(h)->prime(bytes(env, prefix), bytes(env, grammar), threads, max_out, bytes(env, keep), progress(env, listener), error);
    return bytes(env, pack(s, error, of(h)->prefix_tokens()));
}

extern "C" JNIEXPORT jbyteArray JNICALL MT(ask)(JNIEnv * env, jobject, jlong h, jbyteArray rest, jlong limit_ms) {
    std::string error;
    const mt::Answer a = of(h)->ask(bytes(env, rest), limit_ms, error);
    return bytes(env, pack(a, error));
}

extern "C" JNIEXPORT jbyteArray JNICALL MT(tell)(JNIEnv * env, jobject, jlong h, jbyteArray prompt, jbyteArray grammar, jint max_out, jlong limit_ms) {
    std::string error;
    const mt::Answer a = of(h)->tell(bytes(env, prompt), bytes(env, grammar), max_out, limit_ms, error);
    return bytes(env, pack(a, error));
}

extern "C" JNIEXPORT jbyteArray JNICALL MT(describe)(JNIEnv * env, jobject, jlong h) { return bytes(env, of(h)->describe()); }
extern "C" JNIEXPORT jbyteArray JNICALL MT(template)(JNIEnv * env, jobject, jlong h) { return bytes(env, of(h)->chat_template()); }
extern "C" JNIEXPORT void JNICALL MT(stop)(JNIEnv *, jobject, jlong h) { of(h)->stop(); }
extern "C" JNIEXPORT void JNICALL MT(clearStop)(JNIEnv *, jobject, jlong h) { of(h)->clear_stop(); }
extern "C" JNIEXPORT void JNICALL MT(close)(JNIEnv *, jobject, jlong h) { of(h)->close(); }
extern "C" JNIEXPORT void JNICALL MT(destroy)(JNIEnv *, jobject, jlong h) { delete of(h); }
