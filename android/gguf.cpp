#include <jni.h>
#include "llama.h"
#include <vector>
#include <string>
#include <memory>
#include <mutex>
extern "C" JNIEXPORT jbyteArray JNICALL Java_it_dona70778_neurotron_Main_generate(JNIEnv* e,jclass,jstring path,jbyteArray input){
 static std::mutex guard;
 std::lock_guard<std::mutex> l(guard);
 static bool initialized=false;
 if(!initialized){llama_backend_init();initialized=true;}
 auto file=e->GetStringUTFChars(path,nullptr);
 auto params=llama_model_default_params();
 params.n_gpu_layers=0;
 std::unique_ptr<llama_model,decltype(&llama_model_free)> m(llama_model_load_from_file(file,params),llama_model_free);
 e->ReleaseStringUTFChars(path,file);
 if(!m)return nullptr;
 auto vocab=llama_model_get_vocab(m.get());
 int size=e->GetArrayLength(input);
 std::string raw(size,' ');
 e->GetByteArrayRegion(input,0,size,(jbyte*)raw.data());
 std::vector<llama_token> ids(1792);
 int n=llama_tokenize(vocab,raw.data(),size,ids.data(),ids.size(),true,true);
 if(n<1)return nullptr;
 auto cp=llama_context_default_params();
 cp.n_ctx=2048;cp.n_batch=2048;cp.n_threads=4;cp.n_threads_batch=4;
 std::unique_ptr<llama_context,decltype(&llama_free)> ctx(llama_init_from_model(m.get(),cp),llama_free);
 if(!ctx)return nullptr;
 auto batch=llama_batch_get_one(ids.data(),n);
 std::unique_ptr<llama_sampler,decltype(&llama_sampler_free)> sm(llama_sampler_init_greedy(),llama_sampler_free);
 std::string answer;
 llama_token tok;
 for(int i=0;i<256;i++){
  if(llama_decode(ctx.get(),batch))return nullptr;
  tok=llama_sampler_sample(sm.get(),ctx.get(),-1);
  if(llama_vocab_is_eog(vocab,tok))break;
  char piece[512];
  int len=llama_token_to_piece(vocab,tok,piece,sizeof(piece),0,false);
  if(len<0)return nullptr;
  answer.append(piece,len);
  batch=llama_batch_get_one(&tok,1);
 }
 auto out=e->NewByteArray(answer.size());
 e->SetByteArrayRegion(out,0,answer.size(),(jbyte*)answer.data());
 return out;
}
