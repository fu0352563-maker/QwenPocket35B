#include <jni.h>
#include <string>
#include <vector>
#include <mutex>
#include <algorithm>
#include "llama.h"

static llama_model * g_model = nullptr;
static llama_context * g_ctx = nullptr;
static const llama_vocab * g_vocab = nullptr;
static std::mutex g_mutex;
static std::string g_status = "llama.cpp 已链接，等待加载 GGUF";

static void release_model() {
    if (g_ctx) { llama_free(g_ctx); g_ctx = nullptr; }
    if (g_model) { llama_model_free(g_model); g_model = nullptr; }
    g_vocab = nullptr;
}
static std::string from_jstring(JNIEnv * env, jstring value) {
    const char * p = env->GetStringUTFChars(value, nullptr);
    std::string s = p ? p : "";
    if (p) env->ReleaseStringUTFChars(value, p);
    return s;
}
extern "C" JNIEXPORT jstring JNICALL
Java_com_qwenpocket_NativeBridge_status(JNIEnv * env, jclass) {
    std::lock_guard<std::mutex> lock(g_mutex);
    return env->NewStringUTF(g_status.c_str());
}
extern "C" JNIEXPORT jstring JNICALL
Java_com_qwenpocket_NativeBridge_loadModel(JNIEnv * env, jclass, jstring jpath) {
    std::lock_guard<std::mutex> lock(g_mutex);
    release_model();
    const std::string path = from_jstring(env, jpath);
    llama_backend_init();
    llama_model_params mp = llama_model_default_params();
    mp.n_gpu_layers = 0;
    g_model = llama_model_load_from_file(path.c_str(), mp);
    if (!g_model) {
        g_status = "模型加载失败：可能是文件格式不兼容或内存不足（35B 对 8GB RAM 极度吃紧）";
        return env->NewStringUTF(g_status.c_str());
    }
    llama_context_params cp = llama_context_default_params();
    cp.n_ctx = 512;
    cp.n_batch = 128;
    cp.n_ubatch = 64;
    cp.n_threads = 4;
    cp.n_threads_batch = 4;
    g_ctx = llama_init_from_model(g_model, cp);
    if (!g_ctx) {
        release_model();
        g_status = "模型权重已读入，但上下文创建失败：设备内存不足";
        return env->NewStringUTF(g_status.c_str());
    }
    g_vocab = llama_model_get_vocab(g_model);
    g_status = "模型已加载；CPU 推理就绪（实验）";
    return env->NewStringUTF(g_status.c_str());
}
extern "C" JNIEXPORT jstring JNICALL
Java_com_qwenpocket_NativeBridge_generate(JNIEnv * env, jclass, jstring jprompt, jint max_tokens) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_model || !g_ctx || !g_vocab) return env->NewStringUTF("请先成功加载 GGUF 模型。");
    const std::string prompt = from_jstring(env, jprompt);
    std::vector<llama_token> tokens(prompt.size() + 32);
    int n = llama_tokenize(g_vocab, prompt.c_str(), (int) prompt.size(), tokens.data(), (int) tokens.size(), true, true);
    if (n < 0) {
        tokens.resize((size_t)(-n));
        n = llama_tokenize(g_vocab, prompt.c_str(), (int) prompt.size(), tokens.data(), (int) tokens.size(), true, true);
    }
    if (n <= 0) return env->NewStringUTF("输入分词失败。");
    tokens.resize((size_t)n);
    llama_memory_clear(llama_get_memory(g_ctx), true);
    llama_batch batch = llama_batch_get_one(tokens.data(), (int32_t)tokens.size());
    if (llama_decode(g_ctx, batch) != 0) return env->NewStringUTF("提示词计算失败：上下文或内存不足。");
    llama_sampler_chain_params sp = llama_sampler_chain_default_params();
    llama_sampler * sampler = llama_sampler_chain_init(sp);
    llama_sampler_chain_add(sampler, llama_sampler_init_temp(0.7f));
    llama_sampler_chain_add(sampler, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));
    std::string output;
    const int limit = std::max(1, std::min((int)max_tokens, 256));
    for (int i = 0; i < limit; ++i) {
        llama_token id = llama_sampler_sample(sampler, g_ctx, -1);
        if (llama_vocab_is_eog(g_vocab, id)) break;
        char piece[512];
        int count = llama_token_to_piece(g_vocab, id, piece, sizeof(piece), 0, true);
        if (count > 0) output.append(piece, (size_t)count);
        batch = llama_batch_get_one(&id, 1);
        if (llama_decode(g_ctx, batch) != 0) break;
    }
    llama_sampler_free(sampler);
    return env->NewStringUTF(output.c_str());
}
