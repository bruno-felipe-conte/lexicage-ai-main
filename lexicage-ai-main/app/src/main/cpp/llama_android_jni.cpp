#include <jni.h>
#include <dlfcn.h>
#include <algorithm>
#include <atomic>
#include <cctype>
#include <cstring>
#include <ctime>
#include <memory>
#include <mutex>
#include <string>
#include <vector>
#include <android/log.h>
#include "llama.h"
#include "ggml-backend.h"

#define TAG "LlamaAndroidJNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

static std::mutex g_error_mtx;
static std::string g_last_error;

static void set_last_error(const std::string& msg) {
    std::lock_guard<std::mutex> lock(g_error_mtx);
    g_last_error = msg;
}

static std::string get_last_error() {
    std::lock_guard<std::mutex> lock(g_error_mtx);
    return g_last_error;
}

// ---------------------------------------------------------------------------------------------
// Defaults (idênticos aos valores historicamente fixos no C++; o Kotlin pode sobrescrever via JNI)
// ---------------------------------------------------------------------------------------------
static constexpr int   kDefaultBatch          = 512;
static constexpr int   kDefaultUbatch         = 256;
static constexpr float kDefaultTemperature    = 0.65f;
static constexpr float kDefaultTopP           = 0.92f;
static constexpr int   kDefaultTopK           = 40;
static constexpr float kDefaultMinP           = 0.0f;   // 0 = desativado (comportamento anterior)
static constexpr float kDefaultRepeatPenalty  = 1.12f;
static constexpr int   kDefaultRepeatLastN    = 64;

// Prompt-lookup (n-gram) speculative decoding
static constexpr int   kSpecNgram             = 3;
static constexpr int   kSpecMaxDraft          = 6;

// Streaming JNI em lotes: dispara com >= 8 bytes ou em espaço/pontuação
static constexpr size_t kStreamFlushBytes     = 8;

struct LlamaModelInstance {
    llama_model* model = nullptr;
    llama_context* ctx = nullptr;
    const llama_vocab* vocab = nullptr;
    std::string path;
    int n_ctx = 2048;
    int n_threads = 4;
    int n_batch = kDefaultBatch;
    int n_ubatch = kDefaultUbatch;
    int n_gpu_layers = 0;
    // Remoção parcial de KV (seq_rm com p0 > 0) não é suportada por modelos recorrentes/híbridos
    bool partial_kv_rm_supported = true;
    // Tokens efetivamente presentes no KV cache (seq 0), na ordem das posições 0..N-1.
    std::vector<llama_token> cached_tokens;
    std::mutex mtx;
    std::atomic<bool> cancel_requested{false};

    ~LlamaModelInstance() {
        cached_tokens.clear();
        if (ctx) {
            llama_free(ctx);
            ctx = nullptr;
        }
        if (model) {
            llama_model_free(model);
            model = nullptr;
        }
        vocab = nullptr;
    }
};

struct SamplingConfig {
    float temperature = kDefaultTemperature;
    float top_p = kDefaultTopP;
    int32_t top_k = kDefaultTopK;
    float min_p = kDefaultMinP;
    float repeat_penalty = kDefaultRepeatPenalty;
    int32_t repeat_last_n = kDefaultRepeatLastN;
    int64_t seed = -1; // < 0 = seed dinâmica (tempo ^ tamanho do prompt), como antes
};

struct GenerationOptions {
    SamplingConfig sampling;
    bool speculative = false;   // P16(a): desligado por padrão
    bool use_kv_cache = true;   // P11: reuso de prefixo
    int32_t keep_head_tokens = -1; // #12: < 0 = automático
};

static void batch_add_token(llama_batch & batch, llama_token id, llama_pos pos, bool logits) {
    batch.token[batch.n_tokens] = id;
    batch.pos[batch.n_tokens] = pos;
    batch.n_seq_id[batch.n_tokens] = 1;
    batch.seq_id[batch.n_tokens][0] = 0;
    batch.logits[batch.n_tokens] = logits ? 1 : 0;
    batch.n_tokens++;
}

static std::string to_lower_ascii(std::string s) {
    std::transform(s.begin(), s.end(), s.begin(), [](unsigned char c) {
        return static_cast<char>(std::tolower(c));
    });
    return s;
}

static std::string read_model_meta_str(const llama_model* model, const char* key, size_t max_len = 256) {
    if (!model || !key) return "";
    std::vector<char> buf(max_len, 0);
    int32_t res = llama_model_meta_val_str(model, key, buf.data(), buf.size());
    if (res <= 0) return "";
    if (static_cast<size_t>(res) >= buf.size()) {
        buf.assign(static_cast<size_t>(res) + 1, 0);
        res = llama_model_meta_val_str(model, key, buf.data(), buf.size());
        if (res <= 0) return "";
    }
    return std::string(buf.data(), static_cast<size_t>(res));
}

static std::string pop_valid_utf8_prefix(std::string& pending) {
    std::string ready;
    size_t i = 0;
    while (i < pending.size()) {
        unsigned char c = static_cast<unsigned char>(pending[i]);
        size_t len = 0;
        if ((c & 0x80) == 0x00) {
            len = 1;
        } else if ((c & 0xE0) == 0xC0) {
            len = 2;
        } else if ((c & 0xF0) == 0xE0) {
            len = 3;
        } else if ((c & 0xF8) == 0xF0) {
            len = 4;
        } else {
            i += 1;
            continue;
        }

        if (i + len > pending.size()) {
            break;
        }

        bool valid_continuation = true;
        for (size_t k = 1; k < len; ++k) {
            if ((static_cast<unsigned char>(pending[i + k]) & 0xC0) != 0x80) {
                valid_continuation = false;
                break;
            }
        }

        if (!valid_continuation) {
            i += 1;
            continue;
        }

        if (len == 1 && c == 0x00) {
            i += 1;
            continue;
        }
        if (len == 2 && c < 0xC2) {
            i += 1;
            continue;
        }
        if (len == 3) {
            uint32_t cp = ((c & 0x0F) << 12) |
                ((static_cast<unsigned char>(pending[i + 1]) & 0x3F) << 6) |
                (static_cast<unsigned char>(pending[i + 2]) & 0x3F);
            if (cp < 0x800 || (cp >= 0xD800 && cp <= 0xDFFF)) {
                i += 1;
                continue;
            }
        }
        if (len == 4) {
            uint32_t cp = ((c & 0x07) << 18) |
                ((static_cast<unsigned char>(pending[i + 1]) & 0x3F) << 12) |
                ((static_cast<unsigned char>(pending[i + 2]) & 0x3F) << 6) |
                (static_cast<unsigned char>(pending[i + 3]) & 0x3F);
            if (cp < 0x10000 || cp > 0x10FFFF) {
                i += 1;
                continue;
            }
        }

        ready.append(pending, i, len);
        i += len;
    }

    pending.erase(0, i);
    return ready;
}

static std::string sanitize_utf8_for_jni(const std::string& input) {
    std::string copy = input;
    return pop_valid_utf8_prefix(copy);
}

static std::string decode_token_piece(const llama_vocab* vocab, llama_token token_id) {
    char piece_buf[128];
    int piece_len = llama_token_to_piece(vocab, token_id, piece_buf, sizeof(piece_buf), 0, false);
    if (piece_len > 0) {
        return std::string(piece_buf, static_cast<size_t>(piece_len));
    }
    if (piece_len < 0) {
        std::vector<char> dyn_buf(static_cast<size_t>(-piece_len));
        int retry_len = llama_token_to_piece(
            vocab,
            token_id,
            dyn_buf.data(),
            static_cast<int32_t>(dyn_buf.size()),
            0,
            false
        );
        if (retry_len > 0) {
            return std::string(dyn_buf.data(), static_cast<size_t>(retry_len));
        }
    }
    return "";
}

static bool tokenize_text(const llama_vocab* vocab, const std::string& text, std::vector<llama_token>& out) {
    out.assign(text.length() + 32, 0);
    int n_tokens = llama_tokenize(
        vocab,
        text.c_str(),
        static_cast<int32_t>(text.length()),
        out.data(),
        static_cast<int32_t>(out.size()),
        true,
        true
    );
    if (n_tokens < 0) {
        out.resize(static_cast<size_t>(-n_tokens));
        n_tokens = llama_tokenize(
            vocab,
            text.c_str(),
            static_cast<int32_t>(text.length()),
            out.data(),
            static_cast<int32_t>(out.size()),
            true,
            true
        );
    }
    if (n_tokens < 0) {
        out.clear();
        return false;
    }
    out.resize(static_cast<size_t>(n_tokens));
    return true;
}

// ---------------------------------------------------------------------------------------------
// Backends ggml dinâmicos (GGML_BACKEND_DL + GGML_CPU_ALL_VARIANTS)
// ---------------------------------------------------------------------------------------------

static std::mutex g_backend_mtx;
static bool g_backends_loaded = false;
static std::string g_backend_summary;
static std::string g_native_lib_dir;

static void llama_log_to_logcat(enum ggml_log_level level, const char* text, void* /* user_data */) {
    if (!text) return;
    if (level == GGML_LOG_LEVEL_ERROR) {
        __android_log_print(ANDROID_LOG_ERROR, "llama.cpp", "%s", text);
    } else if (level == GGML_LOG_LEVEL_WARN) {
        __android_log_print(ANDROID_LOG_WARN, "llama.cpp", "%s", text);
    }
}

static std::string library_path_of(const void* addr) {
    Dl_info info{};
    if (addr == nullptr || dladdr(addr, &info) == 0 || info.dli_fname == nullptr) {
        return "";
    }
    return std::string(info.dli_fname);
}

static std::string file_name_of(const std::string& path) {
    const size_t slash = path.find_last_of('/');
    return slash == std::string::npos ? path : path.substr(slash + 1);
}

// Diretório onde a própria libllama_android.so foi carregada (fallback quando o Kotlin
// não informa nativeLibraryDir). Retorna vazio se a lib está mapeada dentro do APK.
static std::string self_library_dir() {
    const std::string path = library_path_of(reinterpret_cast<const void*>(&self_library_dir));
    if (path.empty() || path.find("!/") != std::string::npos) return "";
    const size_t slash = path.find_last_of('/');
    if (slash == std::string::npos) return "";
    return path.substr(0, slash);
}

static std::string describe_backends() {
    std::string out;
    ggml_backend_reg_t cpu_reg = ggml_backend_reg_by_name("CPU");
    if (cpu_reg == nullptr) {
        out = "CPU=ausente";
    } else {
        out = "CPU";
        const std::string lib = file_name_of(library_path_of(cpu_reg));
        if (!lib.empty()) {
            out += " [" + lib + "]";
        }
        auto get_features = reinterpret_cast<ggml_backend_get_features_t>(
            ggml_backend_reg_get_proc_address(cpu_reg, "ggml_backend_get_features"));
        if (get_features != nullptr) {
            std::string feats;
            for (ggml_backend_feature* f = get_features(cpu_reg); f != nullptr && f->name != nullptr; ++f) {
                if (!feats.empty()) feats += ",";
                feats += f->name;
                if (f->value != nullptr && std::strcmp(f->value, "1") != 0) {
                    feats += "=";
                    feats += f->value;
                }
            }
            if (!feats.empty()) {
                out += " features=" + feats;
            }
        }
    }
    const size_t n_dev = ggml_backend_dev_count();
    std::string gpus;
    for (size_t i = 0; i < n_dev; ++i) {
        ggml_backend_dev_t dev = ggml_backend_dev_get(i);
        const auto type = ggml_backend_dev_type(dev);
        if (type == GGML_BACKEND_DEVICE_TYPE_GPU || type == GGML_BACKEND_DEVICE_TYPE_IGPU) {
            if (!gpus.empty()) gpus += ",";
            const char* name = ggml_backend_dev_name(dev);
            const char* desc = ggml_backend_dev_description(dev);
            gpus += name ? name : "?";
            if (desc) {
                gpus += "(";
                gpus += desc;
                gpus += ")";
            }
        }
    }
    out += "; GPU=" + (gpus.empty() ? std::string("nenhuma") : gpus);
    out += "; devices=" + std::to_string(n_dev);
    return out;
}

static bool has_gpu_device() {
    return ggml_backend_dev_by_type(GGML_BACKEND_DEVICE_TYPE_GPU) != nullptr ||
           ggml_backend_dev_by_type(GGML_BACKEND_DEVICE_TYPE_IGPU) != nullptr;
}

// Carrega os backends ggml (uma vez por processo). Deve rodar antes de llama_backend_init().
static std::string ensure_backends_loaded(const std::string& dir_hint) {
    std::lock_guard<std::mutex> lock(g_backend_mtx);
    if (!dir_hint.empty()) {
        g_native_lib_dir = dir_hint;
    }
    if (g_backends_loaded && ggml_backend_dev_count() > 0) {
        return g_backend_summary;
    }

    llama_log_set(llama_log_to_logcat, nullptr);

    const std::string dir = g_native_lib_dir.empty() ? self_library_dir() : g_native_lib_dir;
    if (!dir.empty()) {
        ggml_backend_load_all_from_path(dir.c_str());
    }

    // Fallback por soname (APK com libs não extraídas ou diretório não enumerável):
    // variantes da mais recente para a mais antiga; ggml_backend_load rejeita as não suportadas (score 0).
    if (ggml_backend_reg_by_name("CPU") == nullptr) {
        static const char* kCpuVariants[] = {
            "libggml-cpu-android_armv9.2_2.so",
            "libggml-cpu-android_armv9.2_1.so",
            "libggml-cpu-android_armv9.0_1.so",
            "libggml-cpu-android_armv8.6_1.so",
            "libggml-cpu-android_armv8.2_2.so",
            "libggml-cpu-android_armv8.2_1.so",
            "libggml-cpu-android_armv8.0_1.so",
            "libggml-cpu.so",
        };
        for (const char* name : kCpuVariants) {
            if (ggml_backend_load(name) != nullptr) {
                break;
            }
        }
    }
#ifdef LEXICAGE_HAS_OPENCL
    if (ggml_backend_reg_by_name("OpenCL") == nullptr) {
        ggml_backend_load("libggml-opencl.so");
    }
#endif

    llama_backend_init();

    g_backends_loaded = ggml_backend_dev_count() > 0;
    g_backend_summary = describe_backends();
    LOGI("Backends ggml carregados (dir='%s'): %s", dir.c_str(), g_backend_summary.c_str());
    return g_backend_summary;
}

// ---------------------------------------------------------------------------------------------
// KV cache helpers (P11)
// ---------------------------------------------------------------------------------------------

static void invalidate_kv_cache(LlamaModelInstance* instance) {
    instance->cached_tokens.clear();
    if (instance->ctx) {
        llama_memory_clear(llama_get_memory(instance->ctx), true);
    }
}

// Reconstrói o KV a partir de cached_tokens (usado se uma remoção parcial falhar).
static bool resync_kv_from_cached(LlamaModelInstance* instance, llama_batch& batch, int batch_capacity) {
    llama_memory_clear(llama_get_memory(instance->ctx), true);
    const std::vector<llama_token>& toks = instance->cached_tokens;
    size_t i = 0;
    while (i < toks.size()) {
        batch.n_tokens = 0;
        while (i < toks.size() && batch.n_tokens < batch_capacity) {
            const bool is_last = (i + 1 == toks.size()) || (batch.n_tokens + 1 == batch_capacity);
            batch_add_token(batch, toks[i], static_cast<llama_pos>(i), is_last);
            ++i;
        }
        if (llama_decode(instance->ctx, batch) != 0) {
            return false;
        }
    }
    return true;
}

// Prompt-lookup: procura a ocorrência mais recente do último n-grama no histórico e propõe
// os tokens que vieram depois dela.
static void build_ngram_draft(
    const std::vector<llama_token>& hist,
    int ngram,
    int max_draft,
    std::vector<llama_token>& out
) {
    out.clear();
    const int n = static_cast<int>(hist.size());
    if (ngram <= 0 || max_draft <= 0 || n <= ngram) return;
    const llama_token* pattern = hist.data() + (n - ngram);
    for (int i = n - ngram - 1; i >= 0; --i) {
        bool match = true;
        for (int k = 0; k < ngram; ++k) {
            if (hist[static_cast<size_t>(i + k)] != pattern[k]) {
                match = false;
                break;
            }
        }
        if (!match) continue;
        const int start = i + ngram;
        const int count = std::min(max_draft, n - start);
        if (count > 0) {
            out.assign(hist.begin() + start, hist.begin() + start + count);
        }
        return;
    }
}

static llama_sampler* build_sampler(const llama_vocab* vocab, const SamplingConfig& cfg, size_t prompt_size, int n_ctx) {
    auto sparams = llama_sampler_chain_default_params();
    llama_sampler* sampler = llama_sampler_chain_init(sparams);
    // top_k primeiro (mesma ordem da cadeia histórica: top_k, top_p, penalties, temp, dist)
    if (cfg.top_k > 0) {
        llama_sampler_chain_add(sampler, llama_sampler_init_top_k(cfg.top_k));
    }
    if (cfg.top_p > 0.0f && cfg.top_p <= 1.0f) {
        llama_sampler_chain_add(sampler, llama_sampler_init_top_p(cfg.top_p, 1));
    }
    if (cfg.min_p > 0.0f && cfg.min_p < 1.0f) {
        llama_sampler_chain_add(sampler, llama_sampler_init_min_p(cfg.min_p, 1));
    }
    int32_t last_n = cfg.repeat_last_n < 0 ? n_ctx : cfg.repeat_last_n;
    if (last_n != 0 && cfg.repeat_penalty > 0.0f && cfg.repeat_penalty != 1.0f) {
        llama_sampler_chain_add(
            sampler,
            llama_sampler_init_penalties(llama_vocab_n_tokens(vocab), last_n, cfg.repeat_penalty, 0.0f, 0.0f)
        );
    }
    if (!(cfg.temperature > 0.0f)) {
        // temperatura <= 0 (ou NaN): decodificação gulosa determinística
        llama_sampler_chain_add(sampler, llama_sampler_init_greedy());
    } else {
        llama_sampler_chain_add(sampler, llama_sampler_init_temp(cfg.temperature));
        uint32_t seed = cfg.seed >= 0
            ? static_cast<uint32_t>(cfg.seed)
            : (static_cast<uint32_t>(std::time(nullptr)) ^ static_cast<uint32_t>(prompt_size * 2654435761u));
        llama_sampler_chain_add(sampler, llama_sampler_init_dist(seed));
    }
    return sampler;
}

static jstring run_gguf_generation(
    JNIEnv *env,
    jlong context_ptr,
    jstring prompt,
    jint max_tokens,
    jobject callback,
    const GenerationOptions& opts
) {
    if (context_ptr == 0) {
        LOGE("run_gguf_generation: ponteiro de contexto inválido (0)");
        return env->NewStringUTF("[Erro GGUF: Contexto nativo nulo]");
    }

    auto* instance = reinterpret_cast<LlamaModelInstance*>(context_ptr);
    std::lock_guard<std::mutex> lock(instance->mtx);
    instance->cancel_requested.store(false);

    if (!instance->model || !instance->ctx || !instance->vocab) {
        LOGE("run_gguf_generation: modelo ou contexto nulo");
        return env->NewStringUTF("[Erro GGUF: Modelo não inicializado]");
    }

    if (!prompt) {
        return env->NewStringUTF("");
    }

    jmethodID onTokenMethod = nullptr;
    if (callback != nullptr) {
        jclass cbClass = env->GetObjectClass(callback);
        if (cbClass != nullptr) {
            onTokenMethod = env->GetMethodID(cbClass, "onToken", "(Ljava/lang/String;)V");
            if (env->ExceptionCheck()) {
                LOGW("Falha ao localizar onToken(String) no callback GGUF; prosseguindo sem stream.");
                env->ExceptionClear();
                onTokenMethod = nullptr;
            }
            env->DeleteLocalRef(cbClass);
        }
    }

    const char* prompt_str = env->GetStringUTFChars(prompt, nullptr);
    if (!prompt_str) {
        return env->NewStringUTF("");
    }
    std::string prompt_text(prompt_str);
    env->ReleaseStringUTFChars(prompt, prompt_str);

    // 1. Tokenização do prompt via llama_vocab
    std::vector<llama_token> prompt_tokens;
    if (!tokenize_text(instance->vocab, prompt_text, prompt_tokens) || prompt_tokens.empty()) {
        LOGW("Prompt vazio ou falha na tokenização");
        return env->NewStringUTF("");
    }

    // #12: truncamento preserva o início (system prompt) e o fim (turno atual), cortando o meio.
    const int32_t max_prompt_tokens = std::max(16, instance->n_ctx - 16);
    bool truncated = false;
    if (static_cast<int32_t>(prompt_tokens.size()) > max_prompt_tokens) {
        int32_t head = opts.keep_head_tokens >= 0
            ? opts.keep_head_tokens
            : std::min<int32_t>(max_prompt_tokens / 2, 512);
        const int32_t tail_min = std::max<int32_t>(1, max_prompt_tokens / 4);
        head = std::max<int32_t>(0, std::min<int32_t>(head, max_prompt_tokens - tail_min));
        const int32_t tail = max_prompt_tokens - head;
        LOGW("Prompt excede n_ctx (%zu > %d); preservando %d tokens iniciais e %d finais (meio cortado).",
             prompt_tokens.size(), max_prompt_tokens, head, tail);
        std::vector<llama_token> trimmed;
        trimmed.reserve(static_cast<size_t>(max_prompt_tokens));
        trimmed.insert(trimmed.end(), prompt_tokens.begin(), prompt_tokens.begin() + head);
        trimmed.insert(trimmed.end(), prompt_tokens.end() - tail, prompt_tokens.end());
        prompt_tokens.swap(trimmed);
        truncated = true;
    }

    // 2. P11: reuso do prefixo comum no KV cache
    llama_memory_t mem = llama_get_memory(instance->ctx);
    std::vector<llama_token>& cached = instance->cached_tokens;
    size_t n_keep = 0;
    if (opts.use_kv_cache && !truncated && !cached.empty()) {
        const size_t max_common = std::min(cached.size(), prompt_tokens.size());
        while (n_keep < max_common && cached[n_keep] == prompt_tokens[n_keep]) {
            ++n_keep;
        }
        // Recuar pelo menos 1 token para que o último token do prompt seja re-decodificado (logits).
        if (n_keep >= prompt_tokens.size()) {
            n_keep = prompt_tokens.size() - 1;
        }
        if (n_keep > 0) {
            // Modelos com SWA podem ter descartado posições antigas: só reusar se ainda estão no cache.
            const llama_pos pos_min = llama_memory_seq_pos_min(mem, 0);
            const int32_t n_swa = llama_model_n_swa(instance->model);
            const llama_pos pos_min_thold = std::max<llama_pos>(0, static_cast<llama_pos>(n_keep) - n_swa);
            if (pos_min < 0 || pos_min > pos_min_thold) {
                n_keep = 0;
            }
        }
    }
    if (n_keep > 0) {
        if (!llama_memory_seq_rm(mem, 0, static_cast<llama_pos>(n_keep), -1)) {
            LOGW("llama_memory_seq_rm parcial não suportado; limpando KV cache.");
            n_keep = 0;
        }
    }
    if (n_keep == 0) {
        llama_memory_clear(mem, true);
    }
    cached.resize(n_keep);
    if (n_keep > 0) {
        LOGI("KV-cache: reaproveitando %zu/%zu tokens do prefixo.", n_keep, prompt_tokens.size());
    }

    // 3. Ingestão do restante do prompt em lotes do tamanho n_batch da instância (#16)
    // Nunca exceder o n_batch EFETIVO do contexto (llama_decode faz GGML_ASSERT n_tokens <= n_batch).
    const int ctx_batch = static_cast<int>(llama_n_batch(instance->ctx));
    const int batch_capacity = std::max(1, ctx_batch > 0 ? std::min(instance->n_batch, ctx_batch) : instance->n_batch);
    llama_batch batch = llama_batch_init(batch_capacity, 0, 1);

    size_t ingest_pos = n_keep;
    while (ingest_pos < prompt_tokens.size()) {
        if (instance->cancel_requested.load()) {
            llama_batch_free(batch);
            return env->NewStringUTF("");
        }
        batch.n_tokens = 0;
        const size_t chunk_start = ingest_pos;
        while (ingest_pos < prompt_tokens.size() && batch.n_tokens < batch_capacity) {
            const bool is_last = (ingest_pos == prompt_tokens.size() - 1);
            batch_add_token(batch, prompt_tokens[ingest_pos], static_cast<llama_pos>(ingest_pos), is_last);
            ++ingest_pos;
        }
        if (llama_decode(instance->ctx, batch) != 0) {
            LOGE("Falha ao decodificar lote do prompt");
            invalidate_kv_cache(instance);
            llama_batch_free(batch);
            return env->NewStringUTF("[Erro GGUF: Falha ao processar prompt]");
        }
        cached.insert(cached.end(),
                      prompt_tokens.begin() + static_cast<std::ptrdiff_t>(chunk_start),
                      prompt_tokens.begin() + static_cast<std::ptrdiff_t>(ingest_pos));
    }

    // 4. Cadeia de amostragem (#13: parâmetros via JNI, defaults = valores históricos)
    llama_sampler* sampler = build_sampler(instance->vocab, opts.sampling, prompt_tokens.size(), instance->n_ctx);

    // 5. Loop autoregressivo com emissão via callback JNI em lotes (#15)
    std::string output_accumulated;
    std::string pending_utf8;
    std::string stream_buf;
    bool callback_ok = (callback != nullptr && onTokenMethod != nullptr);
    bool first_flush = true;

    auto flush_stream = [&](bool force) -> bool {
        if (!callback_ok || stream_buf.empty()) return true;
        if (!force && !first_flush) {
            const unsigned char last = static_cast<unsigned char>(stream_buf.back());
            const bool boundary = last < 0x80 && (std::isspace(last) || std::ispunct(last));
            if (stream_buf.size() < kStreamFlushBytes && !boundary) return true;
        }
        jstring jChunk = env->NewStringUTF(stream_buf.c_str());
        stream_buf.clear();
        first_flush = false; // o primeiro trecho sai imediatamente (TTFT)
        if (jChunk == nullptr) {
            if (env->ExceptionCheck()) {
                env->ExceptionClear();
                callback_ok = false;
                return false;
            }
            return true;
        }
        env->CallVoidMethod(callback, onTokenMethod, jChunk);
        env->DeleteLocalRef(jChunk);
        if (env->ExceptionCheck()) {
            LOGW("Exceção lançada no callback onToken; encerrando stream GGUF.");
            env->ExceptionClear();
            callback_ok = false;
            return false;
        }
        return true;
    };

    auto emit_token = [&](llama_token tok) -> bool {
        std::string piece = decode_token_piece(instance->vocab, tok);
        if (piece.empty()) return true;
        output_accumulated.append(piece);
        if (!callback_ok) return true;
        pending_utf8.append(piece);
        stream_buf.append(pop_valid_utf8_prefix(pending_utf8));
        return flush_stream(false);
    };

    const int limit = max_tokens > 0 ? max_tokens : 512;
    int generated_count = 0;
    bool spec_enabled = opts.speculative && instance->partial_kv_rm_supported;
    std::vector<llama_token> history;
    if (spec_enabled) {
        history = prompt_tokens;
        history.reserve(prompt_tokens.size() + static_cast<size_t>(limit) + 1);
    }
    std::vector<llama_token> draft;
    int spec_drafted = 0;
    int spec_accepted = 0;
    bool stop = false;
    llama_token next_token = LLAMA_TOKEN_NULL; // já amostrado (e aceito pelo sampler), ainda não decodificado

    while (!stop) {
        const int cur_pos = static_cast<int>(cached.size());
        if (generated_count >= limit || cur_pos >= instance->n_ctx) {
            break;
        }
        if (instance->cancel_requested.load()) {
            LOGI("Inferência GGUF cancelada após %d tokens", generated_count);
            break;
        }

        llama_token tok = next_token;
        next_token = LLAMA_TOKEN_NULL;
        if (tok == LLAMA_TOKEN_NULL) {
            tok = llama_sampler_sample(sampler, instance->ctx, -1);
        }
        if (llama_vocab_is_eog(instance->vocab, tok)) {
            break;
        }
        if (!emit_token(tok)) {
            break;
        }
        if (spec_enabled) {
            history.push_back(tok);
        }
        generated_count++;
        if (generated_count >= limit) {
            break; // não decodifica o último token (saída idêntica; KV permanece consistente)
        }

        // P16(a): rascunho por prompt-lookup
        draft.clear();
        if (spec_enabled) {
            const int max_draft = std::min(
                std::min(kSpecMaxDraft, limit - generated_count),
                std::min(instance->n_ctx - cur_pos - 1, batch_capacity - 1)
            );
            if (max_draft > 0) {
                build_ngram_draft(history, kSpecNgram, max_draft, draft);
            }
        }

        batch.n_tokens = 0;
        batch_add_token(batch, tok, static_cast<llama_pos>(cur_pos), true);
        for (size_t d = 0; d < draft.size(); ++d) {
            batch_add_token(batch, draft[d], static_cast<llama_pos>(cur_pos + 1 + static_cast<int>(d)), true);
        }

        if (llama_decode(instance->ctx, batch) != 0) {
            if (draft.empty()) {
                LOGE("Falha ao decodificar token gerado");
                invalidate_kv_cache(instance);
                break;
            }
            // Fallback: desliga o speculative e decodifica só o token atual
            LOGW("Decodificação especulativa falhou; voltando à decodificação normal.");
            spec_enabled = false;
            draft.clear();
            if (!llama_memory_seq_rm(mem, 0, static_cast<llama_pos>(cur_pos), -1) &&
                !resync_kv_from_cached(instance, batch, batch_capacity)) {
                invalidate_kv_cache(instance);
                break;
            }
            batch.n_tokens = 0;
            batch_add_token(batch, tok, static_cast<llama_pos>(cur_pos), true);
            if (llama_decode(instance->ctx, batch) != 0) {
                LOGE("Falha ao decodificar token gerado");
                invalidate_kv_cache(instance);
                break;
            }
        }
        cached.push_back(tok);

        if (draft.empty()) {
            continue; // próximo token será amostrado dos logits do último decode (idx -1)
        }

        // Verificação: amostra posição a posição com o mesmo sampler (idêntico ao caminho normal).
        spec_drafted += static_cast<int>(draft.size());
        size_t accepted = 0;
        llama_token sampled = llama_sampler_sample(sampler, instance->ctx, 0);
        while (accepted < draft.size()) {
            if (sampled != draft[accepted] || llama_vocab_is_eog(instance->vocab, sampled)) {
                break;
            }
            if (!emit_token(sampled)) {
                stop = true;
                break;
            }
            history.push_back(sampled);
            cached.push_back(sampled); // KV desta posição já foi calculado com o prefixo correto
            generated_count++;
            accepted++;
            if (generated_count >= limit) {
                stop = true;
                break;
            }
            sampled = llama_sampler_sample(sampler, instance->ctx, static_cast<int32_t>(accepted));
        }
        spec_accepted += static_cast<int>(accepted);

        // Remove do KV os rascunhos rejeitados (posições >= cached.size())
        if (cached.size() < static_cast<size_t>(cur_pos) + 1 + draft.size()) {
            if (!llama_memory_seq_rm(mem, 0, static_cast<llama_pos>(cached.size()), -1)) {
                LOGW("seq_rm parcial falhou no speculative; ressincronizando KV e voltando ao modo normal.");
                spec_enabled = false;
                if (!resync_kv_from_cached(instance, batch, batch_capacity)) {
                    LOGE("Falha ao ressincronizar KV cache");
                    invalidate_kv_cache(instance);
                    break;
                }
            }
        }
        if (!stop) {
            next_token = sampled;
        }
    }

    if (callback_ok) {
        stream_buf.append(pop_valid_utf8_prefix(pending_utf8));
        flush_stream(true);
    }

    llama_sampler_free(sampler);
    llama_batch_free(batch);
    if (opts.speculative) {
        LOGI("Speculative (prompt-lookup): %d/%d rascunhos aceitos", spec_accepted, spec_drafted);
    }
    LOGI("Inferência GGUF concluída: %d tokens gerados (kv=%zu)", generated_count, cached.size());

    std::string safe_output = sanitize_utf8_for_jni(output_accumulated);
    return env->NewStringUTF(safe_output.c_str());
}

static llama_load_mode select_load_mode(bool use_mmap, bool use_mlock, bool gpu_offload) {
    const bool mmap_ok = use_mmap && llama_supports_mmap();
    const bool mlock_ok = use_mlock && llama_supports_mlock();
    if (mmap_ok) {
        if (mlock_ok) return LLAMA_LOAD_MODE_MMAP_MLOCK;
        // Com GPU, AUTO desliga o mmap se o dispositivo não o suportar.
        return gpu_offload ? LLAMA_LOAD_MODE_AUTO : LLAMA_LOAD_MODE_MMAP;
    }
    return mlock_ok ? LLAMA_LOAD_MODE_MLOCK : LLAMA_LOAD_MODE_NONE;
}

// #17: decodifica 1 token (BOS) logo após criar o contexto para aquecer pesos/kernels e limpa o KV.
static void warmup_context(LlamaModelInstance* instance) {
    if (!instance->ctx || !instance->model || llama_model_has_encoder(instance->model)) return;
    llama_token tok = llama_vocab_bos(instance->vocab);
    if (tok == LLAMA_TOKEN_NULL) tok = llama_vocab_eos(instance->vocab);
    if (tok == LLAMA_TOKEN_NULL) return;
    const int64_t t0 = ggml_time_us();
    llama_batch b = llama_batch_init(1, 0, 1);
    batch_add_token(b, tok, 0, true);
    const int rc = llama_decode(instance->ctx, b);
    llama_batch_free(b);
    llama_memory_clear(llama_get_memory(instance->ctx), true);
    llama_synchronize(instance->ctx);
    llama_perf_context_reset(instance->ctx);
    instance->cached_tokens.clear();
    LOGI("Warmup GGUF: rc=%d em %.1f ms", rc, static_cast<double>(ggml_time_us() - t0) / 1000.0);
}

static jlong load_model_impl(
    JNIEnv* env,
    jstring model_path,
    jint n_ctx,
    jint n_threads,
    jint n_threads_batch,
    jint n_batch,
    jint n_ubatch,
    jint n_gpu_layers,
    bool use_mmap,
    bool use_mlock
) {
    set_last_error("");
    if (!model_path) {
        set_last_error("Caminho do arquivo GGUF nulo.");
        LOGE("nativeLoadModel: model_path nulo");
        return 0;
    }

    const char *native_path = env->GetStringUTFChars(model_path, nullptr);
    if (!native_path) {
        set_last_error("Falha ao ler caminho UTF-8 do modelo.");
        return 0;
    }

    // P1: carrega backends dinâmicos (variante de CPU ideal) antes de llama_backend_init().
    const std::string backend_summary = ensure_backends_loaded("");
    if (ggml_backend_dev_count() == 0) {
        std::string msg = "Nenhum backend ggml carregado (libggml-cpu-*.so ausente do APK?). " + backend_summary;
        set_last_error(msg);
        LOGE("%s", msg.c_str());
        env->ReleaseStringUTFChars(model_path, native_path);
        return 0;
    }
    llama_backend_init();

    const int threads = n_threads > 0 ? n_threads : 4;
    // P4: prefill usa os mesmos núcleos de performance que o decode (sem núcleos LITTLE)
    const int threads_batch = n_threads_batch > 0 ? n_threads_batch : threads;
    const int batch_size = n_batch > 0 ? n_batch : kDefaultBatch;
    const int ubatch_size = std::min(n_ubatch > 0 ? n_ubatch : kDefaultUbatch, batch_size);

    int gpu_layers = n_gpu_layers;
    if (gpu_layers != 0 && !has_gpu_device()) {
        LOGW("n_gpu_layers=%d solicitado, mas nenhum dispositivo GPU disponível; usando CPU.", gpu_layers);
        gpu_layers = 0;
    }

    LOGI("Carregando modelo GGUF de: %s (ctx: %d, threads: %d/%d, batch: %d/%d, gpu_layers: %d, mmap: %d, mlock: %d) backends: %s",
         native_path, n_ctx, threads, threads_batch, batch_size, ubatch_size, gpu_layers,
         use_mmap ? 1 : 0, use_mlock ? 1 : 0, backend_summary.c_str());

    // Lista vazia (terminada em NULL) = nenhum dispositivo de offload → CPU pura.
    static ggml_backend_dev_t kCpuOnlyDevices[1] = { nullptr };

    auto mparams = llama_model_default_params();
    mparams.n_gpu_layers = gpu_layers;
    mparams.devices = gpu_layers == 0 ? kCpuOnlyDevices : nullptr;
    mparams.load_mode = select_load_mode(use_mmap, use_mlock, gpu_layers != 0);

    llama_model* model = llama_model_load_from_file(native_path, mparams);
    if (!model && gpu_layers != 0) {
        LOGW("Falha ao carregar com offload de GPU (%d camadas); tentando somente CPU.", gpu_layers);
        gpu_layers = 0;
        mparams.n_gpu_layers = 0;
        mparams.devices = kCpuOnlyDevices;
        mparams.load_mode = select_load_mode(use_mmap, use_mlock, false);
        model = llama_model_load_from_file(native_path, mparams);
    }
    if (!model) {
        std::string msg = "llama_model_load_from_file falhou para " + std::string(native_path) +
            " (arquivo corrompido, arquitetura não suportada ou falta de RAM).";
        set_last_error(msg);
        LOGE("%s", msg.c_str());
        env->ReleaseStringUTFChars(model_path, native_path);
        return 0;
    }

    auto cparams = llama_context_default_params();
    cparams.n_ctx = n_ctx > 0 ? n_ctx : 2048;
    // llama.cpp reduz n_batch para min(n_ctx, n_batch) em modelos causais e n_ubatch para
    // min(n_batch, n_ubatch). Fazemos o mesmo clamp aqui para que os valores pedidos já sejam
    // coerentes; o valor EFETIVO é relido do contexto após a criação (llama_n_batch/llama_n_ubatch).
    const int clamped_batch = std::max(1, std::min(batch_size, static_cast<int>(cparams.n_ctx)));
    const int clamped_ubatch = std::max(1, std::min(ubatch_size, clamped_batch));
    cparams.n_batch = static_cast<uint32_t>(clamped_batch);
    cparams.n_ubatch = static_cast<uint32_t>(clamped_ubatch);
    cparams.n_threads = threads;
    cparams.n_threads_batch = threads_batch;
    cparams.flash_attn_type = LLAMA_FLASH_ATTN_TYPE_ENABLED;
    cparams.type_k = GGML_TYPE_Q8_0;
    cparams.type_v = GGML_TYPE_Q8_0;

    bool used_kv_q8 = true;
    llama_context* ctx = llama_init_from_model(model, cparams);
    if (!ctx) {
        LOGW("llama_init_from_model com flash_attn+kv_q8 falhou; tentando fallback padrao (ctx=%d).", cparams.n_ctx);
        used_kv_q8 = false;
        auto cparams_fallback = llama_context_default_params();
        cparams_fallback.n_ctx = cparams.n_ctx;
        cparams_fallback.n_batch = cparams.n_batch;
        cparams_fallback.n_ubatch = cparams.n_ubatch;
        cparams_fallback.n_threads = cparams.n_threads;
        cparams_fallback.n_threads_batch = cparams.n_threads_batch;
        cparams_fallback.flash_attn_type = LLAMA_FLASH_ATTN_TYPE_AUTO;
        ctx = llama_init_from_model(model, cparams_fallback);
    }
    if (!ctx) {
        std::string msg = "llama_init_from_model falhou ao alocar KV cache (ctx=" +
            std::to_string(cparams.n_ctx) + ") — RAM livre insuficiente.";
        set_last_error(msg);
        LOGE("%s", msg.c_str());
        llama_model_free(model);
        env->ReleaseStringUTFChars(model_path, native_path);
        return 0;
    }

    auto* instance = new LlamaModelInstance();
    instance->model = model;
    instance->ctx = ctx;
    instance->vocab = llama_model_get_vocab(model);
    instance->path = native_path;
    // Usa os valores EFETIVOS do contexto: llama_decode aborta (GGML_ASSERT) se um batch
    // tiver mais tokens que o n_batch efetivo, então batch_capacity nunca pode excedê-lo.
    instance->n_ctx = static_cast<int>(cparams.n_ctx);
    instance->n_threads = cparams.n_threads;
    {
        const int requested_batch = static_cast<int>(cparams.n_batch);
        const int effective_batch_raw = static_cast<int>(llama_n_batch(ctx));
        int effective_batch = effective_batch_raw > 0 ? std::min(effective_batch_raw, requested_batch) : requested_batch;
        effective_batch = std::max(1, std::min(effective_batch, instance->n_ctx));
        const int effective_ubatch_raw = static_cast<int>(llama_n_ubatch(ctx));
        int effective_ubatch = effective_ubatch_raw > 0 ? effective_ubatch_raw : static_cast<int>(cparams.n_ubatch);
        effective_ubatch = std::max(1, std::min(effective_ubatch, effective_batch));
        if (effective_batch != requested_batch || effective_ubatch != static_cast<int>(cparams.n_ubatch)) {
            LOGW("n_batch/n_ubatch ajustados pelo contexto: pedido %d/%d -> efetivo %d/%d (n_ctx=%d).",
                 requested_batch, static_cast<int>(cparams.n_ubatch),
                 effective_batch, effective_ubatch, instance->n_ctx);
        }
        instance->n_batch = effective_batch;
        instance->n_ubatch = effective_ubatch;
    }
    instance->n_gpu_layers = gpu_layers;
    instance->partial_kv_rm_supported = !(llama_model_is_recurrent(model) || llama_model_is_hybrid(model));

    env->ReleaseStringUTFChars(model_path, native_path);

    warmup_context(instance);

    LOGI(
        "Modelo GGUF carregado: n_ctx=%d, n_threads=%d, n_threads_batch=%d, n_batch=%d, n_ubatch=%d, gpu_layers=%d, flash_attn=%d, kv_q8=%d, ptr=%p",
        cparams.n_ctx,
        cparams.n_threads,
        cparams.n_threads_batch,
        instance->n_batch,
        instance->n_ubatch,
        gpu_layers,
        used_kv_q8 ? 1 : 0,
        used_kv_q8 ? 1 : 0,
        instance
    );
    return reinterpret_cast<jlong>(instance);
}

extern "C" {

JNIEXPORT jstring JNICALL
Java_com_example_data_llm_GgufInferenceEngine_nativeGetLastError(
    JNIEnv *env,
    jobject /* thiz */
) {
    std::string err = sanitize_utf8_for_jni(get_last_error());
    return env->NewStringUTF(err.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_example_data_llm_GgufInferenceEngine_nativeInitBackends(
    JNIEnv *env,
    jobject /* thiz */,
    jstring native_lib_dir
) {
    std::string dir;
    if (native_lib_dir) {
        const char* raw = env->GetStringUTFChars(native_lib_dir, nullptr);
        if (raw) {
            dir = raw;
            env->ReleaseStringUTFChars(native_lib_dir, raw);
        }
    }
    std::string summary = sanitize_utf8_for_jni(ensure_backends_loaded(dir));
    return env->NewStringUTF(summary.c_str());
}

// Assinatura legada (mantida para compatibilidade binária).
JNIEXPORT jlong JNICALL
Java_com_example_data_llm_GgufInferenceEngine_nativeLoadModel(
    JNIEnv *env,
    jobject /* thiz */,
    jstring model_path,
    jint n_ctx,
    jint n_threads
) {
    return load_model_impl(env, model_path, n_ctx, n_threads, n_threads, kDefaultBatch, kDefaultUbatch, 0, true, false);
}

JNIEXPORT jlong JNICALL
Java_com_example_data_llm_GgufInferenceEngine_nativeLoadModelEx(
    JNIEnv *env,
    jobject /* thiz */,
    jstring model_path,
    jint n_ctx,
    jint n_threads,
    jint n_threads_batch,
    jint n_batch,
    jint n_ubatch,
    jint n_gpu_layers,
    jboolean use_mmap,
    jboolean use_mlock
) {
    return load_model_impl(
        env, model_path, n_ctx, n_threads, n_threads_batch, n_batch, n_ubatch, n_gpu_layers,
        use_mmap == JNI_TRUE, use_mlock == JNI_TRUE
    );
}

JNIEXPORT jstring JNICALL
Java_com_example_data_llm_GgufInferenceEngine_nativeGenerate(
    JNIEnv *env,
    jobject /* thiz */,
    jlong context_ptr,
    jstring prompt,
    jint max_tokens
) {
    GenerationOptions opts;
    return run_gguf_generation(env, context_ptr, prompt, max_tokens, nullptr, opts);
}

JNIEXPORT jstring JNICALL
Java_com_example_data_llm_GgufInferenceEngine_nativeGenerateStreamEx(
    JNIEnv *env,
    jobject /* thiz */,
    jlong context_ptr,
    jstring prompt,
    jint max_tokens,
    jobject callback,
    jfloat temperature,
    jfloat top_p,
    jint top_k,
    jfloat min_p,
    jfloat repeat_penalty,
    jint repeat_last_n,
    jint seed,
    jboolean speculative,
    jboolean use_kv_cache,
    jint keep_head_tokens
) {
    GenerationOptions opts;
    opts.sampling.temperature = temperature;
    opts.sampling.top_p = top_p;
    opts.sampling.top_k = top_k;
    opts.sampling.min_p = min_p;
    opts.sampling.repeat_penalty = repeat_penalty;
    opts.sampling.repeat_last_n = repeat_last_n;
    opts.sampling.seed = seed;
    opts.speculative = speculative == JNI_TRUE;
    opts.use_kv_cache = use_kv_cache == JNI_TRUE;
    opts.keep_head_tokens = keep_head_tokens;
    return run_gguf_generation(env, context_ptr, prompt, max_tokens, callback, opts);
}

JNIEXPORT jint JNICALL
Java_com_example_data_llm_GgufInferenceEngine_nativeCountTokens(
    JNIEnv *env,
    jobject /* thiz */,
    jlong context_ptr,
    jstring text
) {
    if (context_ptr == 0 || !text) return -1;
    auto* instance = reinterpret_cast<LlamaModelInstance*>(context_ptr);
    std::lock_guard<std::mutex> lock(instance->mtx);
    if (!instance->vocab) return -1;
    const char* raw = env->GetStringUTFChars(text, nullptr);
    if (!raw) return -1;
    std::string str(raw);
    env->ReleaseStringUTFChars(text, raw);
    std::vector<llama_token> tokens;
    if (!tokenize_text(instance->vocab, str, tokens)) return -1;
    return static_cast<jint>(tokens.size());
}

JNIEXPORT void JNICALL
Java_com_example_data_llm_GgufInferenceEngine_nativeClearKvCache(
    JNIEnv * /* env */,
    jobject /* thiz */,
    jlong context_ptr
) {
    if (context_ptr == 0) return;
    auto* instance = reinterpret_cast<LlamaModelInstance*>(context_ptr);
    std::lock_guard<std::mutex> lock(instance->mtx);
    invalidate_kv_cache(instance);
}

JNIEXPORT jstring JNICALL
Java_com_example_data_llm_GgufInferenceEngine_nativeFormatChatTemplate(
    JNIEnv *env,
    jobject /* thiz */,
    jlong context_ptr,
    jstring system_prompt,
    jstring user_prompt
) {
    if (context_ptr == 0 || !user_prompt) {
        return env->NewStringUTF("");
    }
    auto* instance = reinterpret_cast<LlamaModelInstance*>(context_ptr);
    std::lock_guard<std::mutex> lock(instance->mtx);
    if (!instance->model) {
        return env->NewStringUTF("");
    }

    std::string sys_str;
    if (system_prompt) {
        const char* raw_sys = env->GetStringUTFChars(system_prompt, nullptr);
        if (raw_sys) {
            sys_str = raw_sys;
            env->ReleaseStringUTFChars(system_prompt, raw_sys);
        }
    }
    const char* raw_usr = env->GetStringUTFChars(user_prompt, nullptr);
    if (!raw_usr) {
        return env->NewStringUTF("");
    }
    std::string usr_str(raw_usr);
    env->ReleaseStringUTFChars(user_prompt, raw_usr);

    const std::string arch = to_lower_ascii(read_model_meta_str(instance->model, "general.architecture", 128));
    const std::string model_name = to_lower_ascii(read_model_meta_str(instance->model, "general.name", 256));
    const char* raw_tmpl = llama_model_chat_template(instance->model, nullptr);
    const std::string meta_template = raw_tmpl ? std::string(raw_tmpl) : read_model_meta_str(instance->model, "tokenizer.chat_template", 8192);

    const bool is_gemma =
        arch.find("gemma") != std::string::npos ||
        meta_template.find("<start_of_turn>") != std::string::npos;

    const bool is_qwen3 =
        arch.find("qwen3") != std::string::npos ||
        model_name.find("qwen3") != std::string::npos;

    bool should_suppress_think = false;
    if (is_qwen3) {
        const bool has_explicit_think =
            sys_str.find("/think") != std::string::npos ||
            usr_str.find("/think") != std::string::npos;
        const bool has_no_think =
            sys_str.find("/no_think") != std::string::npos ||
            usr_str.find("/no_think") != std::string::npos;
        if (!has_explicit_think && !has_no_think) {
            sys_str = sys_str.empty() ? "/no_think" : ("/no_think\n" + sys_str);
            should_suppress_think = true;
        } else if (has_no_think && !has_explicit_think) {
            should_suppress_think = true;
        }
    }

    std::vector<llama_chat_message> messages;
    std::string merged_user;
    if (is_gemma) {
        merged_user = sys_str.empty() ? usr_str : (sys_str + "\n\n" + usr_str);
        messages.push_back(llama_chat_message{ "user", merged_user.c_str() });
    } else {
        if (!sys_str.empty()) {
            messages.push_back(llama_chat_message{ "system", sys_str.c_str() });
        }
        messages.push_back(llama_chat_message{ "user", usr_str.c_str() });
    }

    auto apply_template = [&](const char* tmpl_str) -> std::string {
        if (!tmpl_str || tmpl_str[0] == '\0') return "";
        size_t alloc_size = std::max<size_t>(256, (sys_str.size() + usr_str.size()) * 2 + 128);
        std::vector<char> formatted(alloc_size, 0);
        int32_t res = llama_chat_apply_template(
            tmpl_str,
            messages.data(),
            messages.size(),
            true,
            formatted.data(),
            static_cast<int32_t>(formatted.size())
        );
        if (res > static_cast<int32_t>(formatted.size())) {
            formatted.assign(static_cast<size_t>(res) + 1, 0);
            res = llama_chat_apply_template(
                tmpl_str,
                messages.data(),
                messages.size(),
                true,
                formatted.data(),
                static_cast<int32_t>(formatted.size())
            );
        }
        if (res <= 0) return "";
        return std::string(formatted.data(), static_cast<size_t>(res));
    };

    std::string out = apply_template(meta_template.empty() ? nullptr : meta_template.c_str());
    if (out.empty()) {
        LOGW("Template GGUF ausente ou não reconhecido; aplicando fallback ChatML.");
        out = apply_template("chatml");
    }
    if (out.empty()) {
        return env->NewStringUTF("");
    }
    if (is_qwen3 && should_suppress_think) {
        const std::string assistant_prefix = "<|im_start|>assistant\n";
        const size_t last_pos = out.rfind(assistant_prefix);
        if (last_pos != std::string::npos && last_pos + assistant_prefix.size() == out.size()) {
            const std::string tail = out.substr(last_pos);
            if (tail.find("<think>") == std::string::npos) {
                out.append("<think>\n\n</think>\n");
            }
        }
    }
    std::string safe_out = sanitize_utf8_for_jni(out);
    return env->NewStringUTF(safe_out.c_str());
}

JNIEXPORT void JNICALL
Java_com_example_data_llm_GgufInferenceEngine_nativeCancelGeneration(
    JNIEnv * /* env */,
    jobject /* thiz */,
    jlong context_ptr
) {
    if (context_ptr == 0) return;
    auto* instance = reinterpret_cast<LlamaModelInstance*>(context_ptr);
    instance->cancel_requested.store(true);
}

JNIEXPORT jstring JNICALL
Java_com_example_data_llm_GgufInferenceEngine_nativeGenerateStream(
    JNIEnv *env,
    jobject /* thiz */,
    jlong context_ptr,
    jstring prompt,
    jint max_tokens,
    jobject callback
) {
    GenerationOptions opts;
    return run_gguf_generation(env, context_ptr, prompt, max_tokens, callback, opts);
}

JNIEXPORT void JNICALL
Java_com_example_data_llm_GgufInferenceEngine_nativeFreeModel(
    JNIEnv * /* env */,
    jobject /* thiz */,
    jlong context_ptr
) {
    if (context_ptr == 0) return;
    auto* instance = reinterpret_cast<LlamaModelInstance*>(context_ptr);
    instance->cancel_requested.store(true);
    {
        std::lock_guard<std::mutex> lock(instance->mtx);
    }
    delete instance;
    LOGI("Instância de modelo GGUF liberada.");
}

} // extern "C"
