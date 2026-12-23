import io,os,re,json,random,subprocess,sys,collections,difflib
import numpy as np, soundfile as sf, pyarrow.parquet as pq, jiwer
from scipy.signal import resample_poly
from huggingface_hub import HfApi,hf_hub_download
MOD=sys.argv[1]; OUT=open(f'sonuc_{MOD}.txt','w')
def w(*a): s=' '.join(map(str,a)); print(s,flush=True); OUT.write(s+'\n'); OUT.flush()
R='Jzuluaga/uwb_atcc'
fs=sorted(f for f in HfApi().list_repo_files(R,repo_type='dataset') if f.endswith('.parquet')); w(fs)
def yukle(sp,ses):
    rows=[]
    for f in fs:
        if sp in f: rows+=pq.read_table(hf_hub_download(R,f,repo_type='dataset'),columns=None if ses else ['id','text','segment_start_time','segment_end_time']).to_pylist()
    for r in rows:
        p=r['id'].split('_'); r['kim']=p[-1]; r['rec']=p[1] if len(p)>4 else r['id']; r['ms']=int(float(p[-3])*10) if p[-3].isdigit() else 0
    return rows
SAY=dict(zip('zero one two three four five six seven eight nine niner'.split(),'01234567899'))
def dig(s):
    s=re.sub(r"[^a-z0-9' ]",' ',s.lower()); o=[]
    for t in s.split():
        t=SAY.get(t,t); t={'xray':'x-ray','alfa':'alpha','okay':'ok','goodbye':'good bye'}.get(t,t)
        if t.isdigit(): o+=list(t)
        else: o+=re.sub(r'(\d)',r' \1 ',t).split() if any(c.isdigit() for c in t) else t.split()
    return ' '.join(o)
def java(rows,texts,ad):
    with open(ad+'.tsv','w') as f:
        for r,t in zip(rows,texts): f.write(f"{r['kim']}\t{r['rec']}\t{r['ms']}\t{re.sub(chr(9)+'|'+chr(10),' ',t)}\n")
    subprocess.run(['java','-cp','cls','com.frekans.notu.Eval',ad+'.tsv',ad+'.out'],check=True)
    return [l.rstrip('\n').split('\t') for l in open(ad+'.out')]
def rol(ad,rows,p,es=1.5):
    y=np.array([1 if r['kim']=='AT' else 0 for r in rows]); p=np.array(p); e=np.abs(p)>=es; d=(p>=0)==(y==1)
    w(f"{ad}: n={len(y)} ATC orani={y.mean():.3f} dogruluk={d.mean():.3f} | ATC dogru={d[y==1].mean():.3f} pilot dogru={d[y==0].mean():.3f} | emin oran={e.mean():.3f} eminken dogru={d[e].mean():.3f}")
def sirala(rows): return sorted([r for r in rows if r['kim'] in('AT','PI')],key=lambda r:(r['rec'],r['ms']))
from sklearn.feature_extraction.text import CountVectorizer
from sklearn.linear_model import LogisticRegression
if MOD=='rol':
    tr,te=yukle('train',0),yukle('test',0)
    w('etiket',collections.Counter(r['kim'] for r in tr),collections.Counter(r['kim'] for r in te)); w('ornek id',[r['id'] for r in tr[:4]])
    tr,te=sirala(tr),sirala(te); a,b=java(tr,[r['text'] for r in tr],'tr'),java(te,[r['text'] for r in te],'te')
    rol('kural tek',te,[float(x[1]) for x in b]); rol('kural baglam',te,[float(x[0]) for x in b])
    hep=sirala(tr+te); h=java(hep,[r['text'] for r in hep],'hep'); rol('kural baglam TAM sira (train+test)',hep,[float(x[0]) for x in h])
    f=lambda x:'^ '+x[2]+' $'
    for mn in (5,15,30):
        cv=CountVectorizer(ngram_range=(1,3),min_df=mn,token_pattern=r'\S+',lowercase=False,binary=True); X=cv.fit_transform(map(f,a)); m=LogisticRegression(C=0.3,max_iter=2000).fit(X,[r['kim']=='AT' for r in tr])
        z=m.decision_function(cv.transform(map(f,b))); w('min_df',mn,'ozellik',len(cv.vocabulary_)); rol('ogrenilmis',te,z,1)
        for q in (.2,.4,.7): rol(f'birlesik {q}',te,z+q*np.array([float(x[1]) for x in b]),1)
    ad=cv.get_feature_names_out(); i=np.argsort(m.coef_[0]); w('EN PILOT',[f"{ad[k]}:{m.coef_[0][k]:.2f}" for k in i[:90]]); w('EN ATC',[f"{ad[k]}:{m.coef_[0][k]:.2f}" for k in i[::-1][:90]]); w('sabit',m.intercept_)
    y=[r['kim']=='AT' for r in te]; w('KURAL YANLISLARI')
    ya=[(r,x) for r,x in zip(te,b) if (float(x[1])>=0)!=(r['kim']=='AT')]; random.Random(3).shuffle(ya)
    for r,x in ya[:90]: w(r['kim'],x[1][:5],'|',x[2],'|',r['text'][:110])
    d=[(r['text'],x[4]) for r,x in zip(tr,a) if '*' in x[4]]; w('INSAN YAZISINDA DEGISTIRILEN',len(d),'/',len(tr)); [w(x) for x in d[:40]]
else:
    te=yukle('test',1); te=[r for r in te if r['kim'] in('AT','PI')]; tr=yukle('train',1); tr=[r for r in tr if r['kim'] in('AT','PI')]
    random.Random(5).shuffle(te); random.Random(5).shuffle(tr); te,tr=te[:700],tr[:900]
    def ses(rows,kl):
        os.makedirs(kl,exist_ok=True)
        for i,r in enumerate(rows):
            x,sr=sf.read(io.BytesIO(r['audio']['bytes']),dtype='float32'); x=x.mean(1) if x.ndim>1 else x
            if sr!=16000: x=resample_poly(x,16000,sr).astype('float32')
            x.astype('<f4').tofile(f'{kl}/{i:05d}.f32')
    ses(te,'te_s'); ses(tr,'tr_s')
    def run(kl,n,*ip): return subprocess.run(['./b2','g/q8_0.bin',kl,str(n),'4',*ip],capture_output=True).stdout.decode('utf8','replace').split('\n')[:n]
    ref=[dig(r['text']) for r in te]; h=run('te_s',len(te))
    W=lambda H,n=None:100*jiwer.wer(ref[:n],[dig(x) or 'x' for x in H][:n])
    w(f'WER ham {W(h):.2f}'); o=java(te,h,'asr'); w(f'WER kalip duzeltmesi {W([x[3] for x in o]):.2f}'); rol('ASR metninde rol, kural tek',te,[float(x[1]) for x in o])
    w('DUZELTILENLER'); [w(r['text'],'||',x[4]) for r,x in zip(te,o) if '*' in x[4]]
    P={'kisa':'monitor ground contact tower hold short of runway line up and wait','uzun':'contact approach monitor ground tower departure descend climb flight level heading runway cleared to land take off taxi via holding point squawk qnh localizer established wind degrees knots'}
    for k,t in P.items():
        open(k+'.txt','w').write(t); w(f'WER ipucu {k} (250): {W(run("te_s",250,k+".txt"),250):.2f}  ipucusuz: {W(h,250):.2f}')
    ht=run('tr_s',len(tr)); C=collections.Counter()
    for r,x in list(zip(tr,ht)):
        A,B=dig(r['text']).split(),dig(x).split()
        for op,i1,i2,j1,j2 in difflib.SequenceMatcher(None,A,B,False).get_opcodes():
            if op=='replace' and i2-i1<=3 and j2-j1<=3: C[(' '.join(B[j1:j2]),' '.join(A[i1:i2]),)]+=1
    w('SIK KARISTIRMALAR (yazilan -> dogrusu)'); [w(n,a,'->',b) for (a,b),n in C.most_common(260)]
