# Aynı kayıtlarda Parakeet (int8) ile şimdiki Whisper small q8_0 karşılaştırması
import io,os,re,json,random,subprocess,time,collections
import numpy as np, soundfile as sf, pyarrow.parquet as pq, jiwer, sherpa_onnx
from scipy.signal import resample_poly
from huggingface_hub import HfApi,hf_hub_download
OUT=open('sonuc_parakeet.txt','w')
def w(*a): s=' '.join(map(str,a)); print(s,flush=True); OUT.write(s+'\n'); OUT.flush()
R='jacktol/ATC-ASR-Dataset'
fs=sorted(f for f in HfApi().list_repo_files(R,repo_type='dataset') if 'test' in f and f.endswith('.parquet'))
rows=[]
for f in fs: rows+=pq.read_table(hf_hub_download(R,f,repo_type='dataset')).to_pylist()
random.Random(7).shuffle(rows); w('sinav kaydi',len(rows),'ornek id',[r['id'] for r in rows[:5]])
SAY=dict(zip('zero one two three four five six seven eight nine niner'.split(),'01234567899'))
ES={'xray':'x-ray','alfa':'alpha','juliet':'juliett','okay':'ok','goodbye':'good bye','whisky':'whiskey','takeoff':'take off','point':'decimal'}
def dig(s):
    o=[]
    for t in re.sub(r"[^a-z0-9' ]",' ',s.lower()).split():
        t=SAY.get(t,ES.get(t,t)); o+=re.sub(r'(\d)',r' \1 ',t).split()
    return ' '.join(o)
os.makedirs('s',exist_ok=True); X=[]; ref=[]
for r in rows:
    x,sr=sf.read(io.BytesIO(r['audio']['bytes']),dtype='float32'); x=x.mean(1) if x.ndim>1 else x
    if sr!=16000: x=resample_poly(x,16000,sr).astype('float32')
    if not dig(r['text']): continue
    x.astype('<f4').tofile(f's/{len(X):05d}.f32'); X.append(x); ref.append(dig(r['text']))
sn=np.array([len(x)/16000 for x in X]); w('ortalama sure %.1f sn'%sn.mean())
def rapor(ad,h,ms):
    h=[dig(x) or 'x' for x in h]; n=len(h); ms=np.array(ms); w(f'{ad}: n={n} WER={100*jiwer.wer(ref[:n],h):.2f} ort={ms.mean():.0f}ms medyan={np.median(ms):.0f}ms en yavas={ms.max():.0f}ms')
    for a,b in ((0,3),(3,6),(6,99)):
        i=[k for k in range(n) if a<=sn[k]<b]; w(f'   {a}-{b} sn: n={len(i)} WER={100*jiwer.wer([ref[k] for k in i],[h[k] for k in i]):.2f} ort={ms[i].mean():.0f}ms')
    N=lambda s:' '.join(t for t in s.split() if t.isdigit()) or '-'
    w('   yalniz sayilar WER=%.2f'%(100*jiwer.wer([N(x) for x in ref[:n]],[N(x) for x in h]))); return h
def pk(th,**k):
    z=sherpa_onnx.OfflineRecognizer.from_transducer(encoder='m/encoder.int8.onnx',decoder='m/decoder.int8.onnx',joiner='m/joiner.int8.onnx',tokens='m/tokens.txt',num_threads=th,model_type='nemo_transducer',**k)
    H=[];M=[]
    for x in X:
        t=time.perf_counter(); s=z.create_stream(); s.accept_waveform(16000,x); z.decode_stream(s); M.append(1000*(time.perf_counter()-t)); H.append(s.result.text)
    return H,M
w('model MB',{f:os.path.getsize('m/'+f)>>20 for f in os.listdir('m')})
P=rapor('Parakeet int8 2 cekirdek',*pk(2))
n=400; o=subprocess.run(['./b2','g/q8_0.bin','s',str(n),'2'],capture_output=True).stdout.decode('utf8','replace').split('\n')[:n]
W=rapor('Whisper small q8_0 2 cekirdek',[l.split('\t',1)[1] for l in o],[float(l.split('\t',1)[0]) for l in o])
w(f'Ayni ilk {n} kayitta Parakeet WER={100*jiwer.wer(ref[:n],P[:n]):.2f}')
w('ORNEKLER'); [w('DOGRU',ref[k],'\n  PARAKEET',P[k],'\n  WHISPER ',W[k]) for k in range(25)]
