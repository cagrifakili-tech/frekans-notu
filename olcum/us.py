# Parakeet ATC ince ayarı ile ilk hâlinin ağırlık karışımları: Avrupa sınavı + Amerikan canlı kayıtlar
import io,os,re,json,random,glob,subprocess,sys,copy
import numpy as np, soundfile as sf, pyarrow.parquet as pq, jiwer, torch
from scipy.signal import resample_poly
from huggingface_hub import HfApi,hf_hub_download
OUT=open('sonuc_us.txt','w')
def w(*a): s=' '.join(map(str,a)); print(s,flush=True); OUT.write(s+'\n'); OUT.flush()
D=dict(zip('zero one two three four five six seven eight nine niner oh'.split(),'012345678990'))
T=dict(zip('twenty thirty forty fifty sixty seventy eighty ninety'.split(),'23456789'))
N=dict(zip('ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen'.split(),['1 '+str(i) for i in range(10)]))
def dig(s):
    t=re.sub(r"[^a-z0-9' ]",' ',s.lower().replace('-',' ')).split(); o=[]
    for i,x in enumerate(t):
        if x in D and x!='oh': o.append(D[x])
        elif x in T: o.append(T[x]); (i+1<len(t) and t[i+1] in D and t[i+1]!='zero') or o.append('0')
        elif x in N: o+=N[x].split()
        else: o+=re.sub(r'(\d)',r' \1 ',{'alfa':'alpha','takeoff':'take off','point':'decimal','juliet':'juliett'}.get(x,x)).split()
    return ' '.join(o)
def clips(R,f_):
    L=[]
    for f in sorted(HfApi().list_repo_files(R,repo_type='dataset')):
        if f.endswith('.parquet') and f_ in f: L+=pq.read_table(hf_hub_download(R,f,repo_type='dataset')).to_pylist()
    for r in L:
        x,sr=sf.read(io.BytesIO(r['audio']['bytes']),dtype='float32'); x=x.mean(1) if x.ndim>1 else x
        r['x']=resample_poly(x,16000,sr).astype('float32') if sr!=16000 else x
    return L
eu=clips('jacktol/ATC-ASR-Dataset','test'); random.Random(7).shuffle(eu); eu=eu[:300]
us=[]
for n in ('DAL','ENY3808','GTI8938','KCKB','QTR908','inf'):
    try: us+=clips('adityarra07/live_ATC_'+n,'')
    except Exception as e: w('yok',n,repr(e)[:100])
us=[r for r in us if len(r['x'])>16000][:90]; w('US klip',len(us),'toplam sn',int(sum(len(r['x']) for r in us)/16000))
for k,L in (('eu',eu),('us',us)):
    os.makedirs(k,exist_ok=True)
    for i,r in enumerate(L): sf.write(f'{k}/{i:03d}.wav',r['x'],16000)
def referans():
    from huggingface_hub import snapshot_download
    for M in ('thomaseibner/whisper-large-v3-turbo-us-atc-v3','thomaseibner/whisper-large-v3-turbo-us-atc-v2'):
        F=HfApi().list_repo_files(M); w(M,F[:40])
        bn=[f for f in F if f.endswith('model.bin')]
        try:
            if bn:
                from faster_whisper import WhisperModel
                d=os.path.join(snapshot_download(M),os.path.dirname(bn[0])); m=WhisperModel(d,device='cpu',compute_type='int8',cpu_threads=4)
                return [' '.join(x.text.strip() for x in m.transcribe(r['x'],language='en',beam_size=5,condition_on_previous_text=False)[0]) for r in us]
            from transformers import WhisperProcessor,WhisperForConditionalGeneration
            P=WhisperProcessor.from_pretrained('openai/whisper-large-v3-turbo'); st=[f for f in F if f.endswith('.safetensors')]
            if any('adapter' in f for f in st):
                from peft import PeftModel
                m=PeftModel.from_pretrained(WhisperForConditionalGeneration.from_pretrained('openai/whisper-large-v3-turbo'),M).merge_and_unload()
            else: m=WhisperForConditionalGeneration.from_pretrained(M,subfolder=os.path.dirname(st[0]) if st else '')
            m=m.float().eval(); o=[]
            for r in us:
                f=P(r['x'],sampling_rate=16000,return_tensors='pt').input_features
                with torch.no_grad(): o.append(P.batch_decode(m.generate(f,language='en',task='transcribe',max_new_tokens=200),skip_special_tokens=True)[0])
            return o
        except Exception as e: w('REFERANS OLMADI',M,repr(e)[:300])
    return ['']*len(us)
ref=referans()
import nemo.collections.asr as A
ft=A.models.ASRModel.restore_from(hf_hub_download('qenneth/parakeet-tdt-0.6b-v3-finetuned-for-ATC','parakeet-tdt-0.6b-v3-finetuned-for-ATC.nemo'),map_location='cpu').eval()
bs=A.models.ASRModel.from_pretrained('nvidia/parakeet-tdt-0.6b-v3',map_location='cpu').eval()
a,b=ft.state_dict(),bs.state_dict(); w('ayni sozluk',list(ft.joint.vocabulary)==list(bs.joint.vocabulary),'ayni anahtar',a.keys()==b.keys())
a={k:v.clone() for k,v in a.items()}
def tr(k,n): return [getattr(h,'text',h) for h in ft.transcribe([f'{k}/{i:03d}.wav' for i in range(n)],batch_size=8,verbose=False)]
R={}
for al in (1,.75,.6,.5,.4,.25,0):
    ft.load_state_dict({k:(al*v+(1-al)*b[k] if v.is_floating_point() else v) for k,v in a.items()})
    e,u=tr('eu',len(eu)),tr('us',len(us)); R[al]=u
    w(f'ATC payi {al}: Avrupa WER={100*jiwer.wer([dig(r["text"]) for r in eu],[dig(x) or "x" for x in e]):.2f}  US farki={100*jiwer.wer([dig(x) or "x" for x in ref],[dig(x) or "x" for x in u]):.2f}')
w('ORNEKLER')
for i in range(len(us)):
    w(f'#{i} {len(us[i]["x"])/16000:.0f}sn\n US-WHISPER: {ref[i]}'); [w(f'  {al}: {R[al][i]}') for al in (1,.6,.4,0)]
