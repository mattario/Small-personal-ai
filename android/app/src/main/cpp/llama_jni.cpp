#include <jni.h>

#include "llama.h"

#include <algorithm>
#include <mutex>
#include <string>
#include <vector>

namespace {

std::mutex runtime_mutex;
llama_model * model = nullptr;
llama_context * context = nullptr;
bool backend_initialized = false;
constexpr uint32_t context_tokens = 2048;

void throw_state(JNIEnv * env, const char * message) {
    jclass exception = env->FindClass("java/lang/IllegalStateException");
    if (exception != nullptr) {
        env->ThrowNew(exception, message);
    }
}

void unload_model() {
    if (context != nullptr) {
        llama_free(context);
        context = nullptr;
    }
    if (model != nullptr) {
        llama_model_free(model);
        model = nullptr;
    }
    if (backend_initialized) {
        llama_backend_free();
        backend_initialized = false;
    }
}

std::string format_chat(const llama_model * current_model, const std::string & prompt) {
    const std::string system =
        "You are Pocket Academic, an offline academic assistant. Be clear about uncertainty. "
        "You may answer from your existing model knowledge, but distinguish it from the user's "
        "documents. When numbered local excerpts are provided, use only those excerpts for "
        "document-specific claims and cite only their numbers. Never invent citations.";
    const llama_chat_message messages[] = {
        {"system", system.c_str()},
        {"user", prompt.c_str()},
    };
    const char * chat_template = llama_model_chat_template(current_model, nullptr);
    if (chat_template != nullptr) {
        const int32_t required = llama_chat_apply_template(
            chat_template, messages, 2, true, nullptr, 0);
        if (required >= 0) {
            std::vector<char> buffer(static_cast<size_t>(required) + 1);
            const int32_t written = llama_chat_apply_template(
                chat_template, messages, 2, true, buffer.data(), buffer.size());
            if (written >= 0) {
                return std::string(buffer.data(), static_cast<size_t>(written));
            }
        }
    }
    return "System: " + system + "\nUser: " + prompt + "\nAssistant:";
}

jstring to_java_string(JNIEnv * env, const std::string & value) {
    jbyteArray bytes = env->NewByteArray(static_cast<jsize>(value.size()));
    if (bytes == nullptr) return nullptr;
    env->SetByteArrayRegion(
        bytes, 0, static_cast<jsize>(value.size()),
        reinterpret_cast<const jbyte *>(value.data()));
    jclass string_class = env->FindClass("java/lang/String");
    jmethodID constructor = env->GetMethodID(
        string_class, "<init>", "([BLjava/lang/String;)V");
    jstring charset = env->NewStringUTF("UTF-8");
    return static_cast<jstring>(env->NewObject(string_class, constructor, bytes, charset));
}

}  // namespace

extern "C" JNIEXPORT jboolean JNICALL
Java_com_mattario_studyassistant_LlamaNative_nativeLoadModel(
    JNIEnv * env, jobject, jstring path, jint threads) {
    std::lock_guard<std::mutex> lock(runtime_mutex);
    unload_model();

    const char * model_path = env->GetStringUTFChars(path, nullptr);
    if (model_path == nullptr) {
        throw_state(env, "Could not read the selected model path.");
        return JNI_FALSE;
    }

    llama_backend_init();
    backend_initialized = true;
    llama_model_params model_params = llama_model_default_params();
    model_params.n_gpu_layers = 0;
    model_params.use_mmap = true;
    model = llama_model_load_from_file(model_path, model_params);
    env->ReleaseStringUTFChars(path, model_path);
    if (model == nullptr) {
        unload_model();
        throw_state(env, "llama.cpp could not load this GGUF model.");
        return JNI_FALSE;
    }

    llama_context_params context_params = llama_context_default_params();
    context_params.n_ctx = context_tokens;
    context_params.n_batch = context_tokens;
    context_params.n_ubatch = 256;
    context_params.n_threads = std::max(1, static_cast<int>(threads));
    context_params.n_threads_batch = context_params.n_threads;
    context = llama_init_from_model(model, context_params);
    if (context == nullptr) {
        unload_model();
        throw_state(env, "Could not allocate the model context. Try a smaller model.");
        return JNI_FALSE;
    }
    return JNI_TRUE;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_mattario_studyassistant_LlamaNative_nativeGenerate(
    JNIEnv * env, jobject, jstring input, jint max_tokens) {
    std::lock_guard<std::mutex> lock(runtime_mutex);
    if (model == nullptr || context == nullptr) {
        throw_state(env, "Load a local GGUF model before sending a message.");
        return nullptr;
    }

    const char * prompt_chars = env->GetStringUTFChars(input, nullptr);
    if (prompt_chars == nullptr) {
        throw_state(env, "Could not read the prompt.");
        return nullptr;
    }
    const std::string prompt = format_chat(model, prompt_chars);
    env->ReleaseStringUTFChars(input, prompt_chars);

    const llama_vocab * vocab = llama_model_get_vocab(model);
    const int32_t token_limit = std::clamp(static_cast<int32_t>(max_tokens), 1, 256);
    const int32_t prompt_token_count = -llama_tokenize(
        vocab, prompt.c_str(), static_cast<int32_t>(prompt.size()), nullptr, 0, true, true);
    if (prompt_token_count <= 0 ||
        prompt_token_count + token_limit >= static_cast<int32_t>(context_tokens)) {
        throw_state(env, "The conversation is too long for the 2048-token mobile context.");
        return nullptr;
    }

    std::vector<llama_token> prompt_tokens(static_cast<size_t>(prompt_token_count));
    if (llama_tokenize(
            vocab, prompt.c_str(), static_cast<int32_t>(prompt.size()),
            prompt_tokens.data(), prompt_tokens.size(), true, true) < 0) {
        throw_state(env, "Could not tokenize the prompt.");
        return nullptr;
    }

    llama_kv_self_clear(context);
    llama_batch batch = llama_batch_get_one(
        prompt_tokens.data(), static_cast<int32_t>(prompt_tokens.size()));
    llama_sampler_chain_params sampler_params = llama_sampler_chain_default_params();
    llama_sampler * sampler = llama_sampler_chain_init(sampler_params);
    if (sampler == nullptr) {
        throw_state(env, "Could not initialize the local sampler.");
        return nullptr;
    }
    llama_sampler_chain_add(sampler, llama_sampler_init_greedy());

    std::string output;
    int32_t generated = 0;
    int32_t position = 0;
    llama_token next_token = LLAMA_TOKEN_NULL;
    while (generated < token_limit && position + batch.n_tokens < context_tokens) {
        if (llama_decode(context, batch) != 0) {
            llama_sampler_free(sampler);
            throw_state(env, "llama.cpp failed while evaluating the prompt.");
            return nullptr;
        }
        position += batch.n_tokens;
        next_token = llama_sampler_sample(sampler, context, -1);
        llama_sampler_accept(sampler, next_token);
        if (llama_vocab_is_eog(vocab, next_token)) {
            break;
        }

        char piece[512];
        const int32_t piece_size = llama_token_to_piece(
            vocab, next_token, piece, sizeof(piece), 0, true);
        if (piece_size < 0) {
            llama_sampler_free(sampler);
            throw_state(env, "llama.cpp could not decode a generated token.");
            return nullptr;
        }
        output.append(piece, static_cast<size_t>(piece_size));
        batch = llama_batch_get_one(&next_token, 1);
        ++generated;
    }
    llama_sampler_free(sampler);
    return to_java_string(env, output);
}

extern "C" JNIEXPORT void JNICALL
Java_com_mattario_studyassistant_LlamaNative_nativeUnloadModel(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> lock(runtime_mutex);
    unload_model();
}
