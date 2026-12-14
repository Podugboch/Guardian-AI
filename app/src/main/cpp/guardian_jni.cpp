#include <jni.h>
#include "llama.h"
#include <atomic>
#include <chrono>
#include <memory>
#include <mutex>
#include <string>
#include <vector>

namespace {
using Clock = std::chrono::steady_clock;
std::mutex work;
std::once_flag init;
struct Deadline {
    Clock::time_point end;
    bool expired() const { return Clock::now() >= end; }
};
bool abort_decode(void *p) { return static_cast<Deadline*>(p)->expired(); }
bool loading(float, void *p) { return !abort_decode(p); }
jbyteArray bytes(JNIEnv *env, const std::string &s) {
    jbyteArray result = env->NewByteArray(static_cast<jsize>(s.size()));
    if (result && !s.empty()) env->SetByteArrayRegion(result,0,static_cast<jsize>(s.size()),reinterpret_cast<const jbyte*>(s.data()));
    return result;
}
}
extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_guardian_ai_NativeResearchActivity_runNative(JNIEnv *env, jclass, jstring path, jbyteArray prompt) {
    std::unique_lock<std::mutex> guard(work,std::try_to_lock);
    if (!guard.owns_lock() || !path || !prompt) return nullptr;
    try {
        auto length=env->GetArrayLength(prompt);
        if (length<1 || length>8192) return nullptr;
        std::string text(length,'\0');
        env->GetByteArrayRegion(prompt,0,length,reinterpret_cast<jbyte*>(text.data()));
        if(env->ExceptionCheck()) return nullptr;
        const char *raw=env->GetStringUTFChars(path,nullptr);
        if(!raw) return nullptr;
        std::string file(raw);
        env->ReleaseStringUTFChars(path,raw);
        Deadline deadline{Clock::now()+std::chrono::seconds(45)};
        std::call_once(init,[]{llama_backend_init();});
        auto mp=llama_model_default_params();
        mp.n_gpu_layers=0;
        mp.progress_callback=loading;
        mp.progress_callback_user_data=&deadline;
        using Model=std::unique_ptr<llama_model,decltype(&llama_model_free)>;
        Model model(llama_model_load_from_file(file.c_str(),mp),llama_model_free);
        if(!model || deadline.expired()) return nullptr;
        const auto *vocab=llama_model_get_vocab(model.get());
        std::vector<llama_token> tokens(1984);
        int n=llama_tokenize(vocab,text.data(),length,tokens.data(),tokens.size(),false,true);
        if(n<1 || n>1984) return nullptr;
        auto cp=llama_context_default_params();
        cp.n_ctx=2048; cp.n_batch=2048; cp.n_ubatch=128;
        cp.n_threads=2; cp.n_threads_batch=2;
        cp.abort_callback=abort_decode; cp.abort_callback_data=&deadline;
        using Context=std::unique_ptr<llama_context,decltype(&llama_free)>;
        Context context(llama_init_from_model(model.get(),cp),llama_free);
        if(!context || deadline.expired()) return nullptr;
        if(llama_decode(context.get(),llama_batch_get_one(tokens.data(),n))!=0) return nullptr;
        using Sampler=std::unique_ptr<llama_sampler,decltype(&llama_sampler_free)>;
        Sampler sampler(llama_sampler_init_greedy(),llama_sampler_free);
        if(!sampler) return nullptr;
        std::string output;
        for(int i=0;i<64;i++){
            if(deadline.expired()) return nullptr;
            auto token=llama_sampler_sample(sampler.get(),context.get(),-1);
            if(llama_vocab_is_eog(vocab,token)) return bytes(env,output);
            char piece[512];
            int size=llama_token_to_piece(vocab,token,piece,sizeof(piece),0,false);
            if(size<0 || output.size()+size>4096) return nullptr;
            output.append(piece,size);
            if(llama_decode(context.get(),llama_batch_get_one(&token,1))!=0) return nullptr;
        }
        return nullptr; // no successful completion if generation reached its limit
    }catch(...){return nullptr;}
}
