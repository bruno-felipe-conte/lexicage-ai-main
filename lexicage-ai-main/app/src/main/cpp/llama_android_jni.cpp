#include <jni.h>
#include <algorithm>
#include <atomic>
#include <cctype>
#include <ctime>
#include <memory>
#include <mutex>
#include <string>
#include <vector>
#include <android/log.h>
#include "llama.h"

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

struct LlamaModelInstance {
    llama_model* model = nullptr;
    llama_context* ctx = nullptr;
    const llama_vocab* vocab = nullptr;
    std::string path;
    int n_ctx = 2048;
    int n_threads = 4;
    std::mutex mtx;
    std::atomic<bool> cancel_requested{false};

    ~LlamaModelInstance() {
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

static jstring run_gguf_generation(
    JNIEnv *env,
    jlong context_ptr,
    jstring prompt,
    jint max_tokens,
    jobject callback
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

    // 1. Tokenização do prompt via llama_vocab (llama.cpp v1.0.0)
    std::vector<llama_token> prompt_tokens(prompt_text.length() + 32);
    int n_tokens = llama_tokenize(
        instance->vocab,
        prompt_text.c_str(),
        static_cast<int32_t>(prompt_text.length()),
        prompt_tokens.data(),
        static_cast<int32_t>(prompt_tokens.size()),
        true,
        true
    );
    if (n_tokens < 0) {
        prompt_tokens.resize(static_cast<size_t>(-n_tokens));
        n_tokens = llama_tokenize(
            instance->vocab,
            prompt_text.c_str(),
            static_cast<int32_t>(prompt_text.length()),
            prompt_tokens.data(),
            static_cast<int32_t>(prompt_tokens.size()),
            true,
            true
        );
    }
    if (n_tokens <= 0) {
        LOGW("Prompt vazio ou falha na tokenização");
        return env->NewStringUTF("");
    }
    prompt_tokens.resize(static_cast<size_t>(n_tokens));
    const int32_t max_prompt_tokens = std::max(16, instance->n_ctx - 16);
    if (static_cast<int32_t>(prompt_tokens.size()) > max_prompt_tokens) {
        LOGW("Prompt excede n_ctx (%zu > %d); preservando sufixo mais recente.",
             prompt_tokens.size(), max_prompt_tokens);
        prompt_tokens.erase(
            prompt_tokens.begin(),
            prompt_tokens.end() - max_prompt_tokens
        );
    }

    // 2. Ingestão do prompt em lotes
    const int batch_capacity = 512;
    llama_batch batch = llama_batch_init(batch_capacity, 0, 1);
    llama_memory_clear(llama_get_memory(instance->ctx), true);

    for (size_t i = 0; i < prompt_tokens.size(); ++i) {
        if (instance->cancel_requested.load()) {
            llama_batch_free(batch);
            return env->NewStringUTF("");
        }
        bool is_last = (i == prompt_tokens.size() - 1);
        batch_add_token(batch, prompt_tokens[i], static_cast<llama_pos>(i), is_last);
        if (batch.n_tokens >= batch_capacity || is_last) {
            if (llama_decode(instance->ctx, batch) != 0) {
                LOGE("Falha ao decodificar lote do prompt");
                llama_batch_free(batch);
                return env->NewStringUTF("[Erro GGUF: Falha ao processar prompt]");
            }
            batch.n_tokens = 0;
        }
    }

    // 3. Cadeia de amostragem oficial llama.cpp v1.0.0 (sem alocar logits do vocabulário inteiro)
    auto sparams = llama_sampler_chain_default_params();
    llama_sampler* sampler = llama_sampler_chain_init(sparams);
    llama_sampler_chain_add(sampler, llama_sampler_init_top_k(40));
    llama_sampler_chain_add(sampler, llama_sampler_init_top_p(0.92f, 1));
    llama_sampler_chain_add(
        sampler,
        llama_sampler_init_penalties(llama_vocab_n_tokens(instance->vocab), 64, 1.12f, 0.0f, 0.0f)
    );
    llama_sampler_chain_add(sampler, llama_sampler_init_temp(0.65f));
    uint32_t dynamic_seed = static_cast<uint32_t>(std::time(nullptr)) ^
        static_cast<uint32_t>(prompt_tokens.size() * 2654435761u);
    llama_sampler_chain_add(sampler, llama_sampler_init_dist(dynamic_seed));

    // 4. Loop autoregressivo com emissão token-a-token via callback JNI
    std::string output_accumulated;
    std::string pending_utf8;
    int cur_pos = static_cast<int>(prompt_tokens.size());
    int limit = max_tokens > 0 ? max_tokens : 512;
    int generated_count = 0;

    while (generated_count < limit && cur_pos < instance->n_ctx) {
        if (instance->cancel_requested.load()) {
            LOGI("Inferência GGUF cancelada após %d tokens", generated_count);
            break;
        }

        llama_token new_token_id = llama_sampler_sample(sampler, instance->ctx, -1);
        if (llama_vocab_is_eog(instance->vocab, new_token_id)) {
            break;
        }

        std::string piece = decode_token_piece(instance->vocab, new_token_id);
        if (!piece.empty()) {
            output_accumulated.append(piece);
            pending_utf8.append(piece);
            if (callback != nullptr && onTokenMethod != nullptr) {
                std::string chunk = pop_valid_utf8_prefix(pending_utf8);
                if (!chunk.empty()) {
                    jstring jChunk = env->NewStringUTF(chunk.c_str());
                    if (jChunk != nullptr) {
                        env->CallVoidMethod(callback, onTokenMethod, jChunk);
                        env->DeleteLocalRef(jChunk);
                        if (env->ExceptionCheck()) {
                            LOGW("Exceção lançada no callback onToken; encerrando stream GGUF.");
                            env->ExceptionClear();
                            break;
                        }
                    }
                }
            }
        }

        batch.n_tokens = 0;
        batch_add_token(batch, new_token_id, static_cast<llama_pos>(cur_pos), true);
        if (llama_decode(instance->ctx, batch) != 0) {
            LOGE("Falha ao decodificar token gerado");
            break;
        }
        cur_pos++;
        generated_count++;
    }

    if (!pending_utf8.empty() && callback != nullptr && onTokenMethod != nullptr) {
        std::string tail = pop_valid_utf8_prefix(pending_utf8);
        if (!tail.empty()) {
            jstring jTail = env->NewStringUTF(tail.c_str());
            if (jTail != nullptr) {
                env->CallVoidMethod(callback, onTokenMethod, jTail);
                env->DeleteLocalRef(jTail);
                if (env->ExceptionCheck()) {
                    env->ExceptionClear();
                }
            }
        }
    }

    llama_sampler_free(sampler);
    llama_batch_free(batch);
    LOGI("Inferência GGUF concluída: %d tokens gerados", generated_count);

    std::string safe_output = sanitize_utf8_for_jni(output_accumulated);
    return env->NewStringUTF(safe_output.c_str());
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

JNIEXPORT jlong JNICALL
Java_com_example_data_llm_GgufInferenceEngine_nativeLoadModel(
    JNIEnv *env,
    jobject /* thiz */,
    jstring model_path,
    jint n_ctx,
    jint n_threads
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

    LOGI("Carregando modelo GGUF (llama.cpp v1.0.0) de: %s (ctx: %d, threads: %d)", native_path, n_ctx, n_threads);

    llama_backend_init();

    auto mparams = llama_model_default_params();

    llama_model* model = llama_model_load_from_file(native_path, mparams);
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
    cparams.n_batch = 512;
    cparams.n_ubatch = 256;
    cparams.n_threads = n_threads > 0 ? n_threads : 4;
    cparams.n_threads_batch = std::min(cparams.n_threads + 2, 6);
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
    instance->n_ctx = cparams.n_ctx;
    instance->n_threads = cparams.n_threads;

    env->ReleaseStringUTFChars(model_path, native_path);

    LOGI(
        "Modelo GGUF carregado (llama.cpp v1.0.0): n_ctx=%d, n_threads=%d, n_threads_batch=%d, flash_attn=%d, kv_q8=%d, ptr=%p",
        cparams.n_ctx,
        cparams.n_threads,
        cparams.n_threads_batch,
        used_kv_q8 ? 1 : 0,
        used_kv_q8 ? 1 : 0,
        instance
    );
    return reinterpret_cast<jlong>(instance);
}

JNIEXPORT jstring JNICALL
Java_com_example_data_llm_GgufInferenceEngine_nativeGenerate(
    JNIEnv *env,
    jobject /* thiz */,
    jlong context_ptr,
    jstring prompt,
    jint max_tokens
) {
    return run_gguf_generation(env, context_ptr, prompt, max_tokens, nullptr);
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
    return run_gguf_generation(env, context_ptr, prompt, max_tokens, callback);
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
