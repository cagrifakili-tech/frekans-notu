#include "whisper.h"
#include <chrono>
#include <cstdio>
#include <cstdlib>
#include <algorithm>
#include <cmath>
#include <vector>
#include <string>
#include <fstream>
#include <sstream>
// b2 model klasor adet thread [ipucu.txt]
int main(int c,char**v){ whisper_log_set([](ggml_log_level,const char*,void*){},nullptr);
  auto cp=whisper_context_default_params(); cp.use_gpu=false; auto*x=whisper_init_from_file_with_params(v[1],cp); if(!x) return 1;
  std::string ip; if(c>5){ std::ifstream f(v[5]); std::stringstream s; s<<f.rdbuf(); ip=s.str(); }
  for(int k=0;k<atoi(v[3]);k++){ char p[256]; snprintf(p,256,"%s/%05d.f32",v[2],k); FILE*f=fopen(p,"rb"); if(!f) break;
    std::vector<float> a(16000*31); a.resize(fread(a.data(),4,a.size(),f)); fclose(f); int n0=a.size();
    int ctx=std::min(1500,std::max(768,(int)std::ceil(n0/16000.0*50)+64)); if(a.size()<17600) a.resize(17600);
    auto q=whisper_full_default_params(WHISPER_SAMPLING_GREEDY); q.n_threads=atoi(v[4]);q.language="en";q.no_context=true;q.no_timestamps=true;q.single_segment=true;q.suppress_blank=true;q.temperature_inc=0;q.max_tokens=16+(int)(a.size()/16000.0*9);q.audio_ctx=ctx;q.print_progress=false; if(!ip.empty()) q.initial_prompt=ip.c_str();
    auto t=std::chrono::steady_clock::now(); whisper_full(x,q,a.data(),a.size()); double ms=std::chrono::duration<double,std::milli>(std::chrono::steady_clock::now()-t).count(); std::string s; for(int i=0;i<whisper_full_n_segments(x);i++) s+=whisper_full_get_segment_text(x,i);
    for(auto&ch:s) if(ch=='\n'||ch=='\t') ch=' '; printf("%.0f\t%s\n",ms,s.c_str()); } }
