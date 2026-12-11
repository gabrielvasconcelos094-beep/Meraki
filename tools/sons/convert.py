# Uso: SONS_DIR=<pasta com zip3/raw (mp3 originais) e conv/> python3 -I convert.py ; depois codificar: ffmpeg -i x.wav -c:a libvorbis -b:a 32k -ar 32000 -ac 1 x.ogg
import numpy as np, subprocess, sys, os, json
SP=os.environ.get('SONS_DIR', '.') + '/'
SRC=SP+'zip3/raw/'; OUT=SP+'conv/'
SR=48000
STAT="nature_rain nature_heavy_rain rain_on_puddle rain_on_roof rain_on_tent rain_on_umbrella rain_on_window nature_water_flow nature_sea ocean waterfall under_water snow nature_wind wind_leaves nature_forest grassland farm animal_cricket animal_frog cicada animal_bird cat_purring whale brown_noise pink_noise white_noise cafe crowd cars_passing construction_site dryer hair_dryer vacuum_cleaner instrument_aircraft instrument_car instrument_fan nature_firewood instrument_train".split()
SPARSE="animal_owl bird2 bird3 loon seagull wolf nature_thunder nature_dripping meditation_bell instrument_keyborad wind_chime".split()
RHYTHM="instrument_clock heartbeat wiper".split()
MUSIC="guzheng harp violin harmony hope_for_better look_within sleep_tight".split()
CAP_S=75.0; CAP_STAT=40.0; CAP_MUSIC=60.0; CAP_SPARSE=60.0

def load(n):
    raw=subprocess.run(['ffmpeg','-v','error','-i',SRC+n+'.mp3','-ac','2','-ar',str(SR),'-f','f32le','-'],capture_output=True).stdout
    x=np.frombuffer(raw,dtype=np.float32).reshape(-1,2)
    return x
rms=lambda v: float(np.sqrt(np.mean(v.astype(np.float64)**2))+1e-12)
def mono(st):
    l,r=st[:,0],st[:,1]; m=(l+r)/2
    ratio=rms(m)/((rms(l)+rms(r))/2)
    if ratio<0.7:
        m=l if rms(l)>=rms(r) else r   # fase cancela: usa o canal mais forte
    return m.astype(np.float32),ratio
def env(x,w=0.1):
    k=int(SR*w); n=len(x)//k
    return np.sqrt((x[:n*k].reshape(n,k)**2).mean(1)),k
def steady(x,frac=0.6):
    e,k=env(x); med=np.median(e[e>0.001]) if (e>0.001).any() else 1
    ok=np.where(e>=frac*med)[0]
    a=ok[0]*k; b=(ok[-1]+1)*k
    # recua um pouco das pontas
    a+=int(0.1*SR); b-=int(0.1*SR)
    return a,b
def bake(s,C):
    L=len(s); C=min(C,L//3)
    t=np.arange(C)/C
    head=s[:C]*np.sin(t*np.pi/2)+s[L-C:]*np.cos(t*np.pi/2)
    return np.concatenate([head,s[C:L-C]]).astype(np.float32)
def trim_silence(x,thr=0.002,keep=1.0):
    nz=np.where(np.abs(x)>thr)[0]
    a=max(0,nz[0]-int(keep*SR)); b=min(len(x),nz[-1]+int(keep*SR))
    return x[a:b]
def fadeends(x,ms=10):
    k=int(SR*ms/1000); x=x.copy(); r=np.linspace(0,1,k); x[:k]*=r; x[-k:]*=r[::-1]; return x
def period(x):
    e=np.abs(x); k=SR//200
    n=len(e)//k; e=e[:n*k].reshape(n,k).mean(1); e=e-e.mean()
    f=np.fft.rfft(e,2*len(e)); ac=np.fft.irfft(f*np.conj(f))[:len(e)]; ac/=ac[0]
    lo,hi=int(0.3*200),int(4*200)
    lag=lo+int(np.argmax(ac[lo:hi])); return lag/200, float(ac[lag])
info={}
names=sys.argv[1:] or STAT+SPARSE+RHYTHM+MUSIC
for n in names:
    st=load(n); m,ph=mono(st); note=''
    if n in STAT:
        a,b=steady(m); s=m[a:b]; cut=(a/SR,(len(m)-b)/SR)
        if len(s)>CAP_STAT*SR: s=s[:int(CAP_STAT*SR)]
        y=bake(s,int(2*SR)); kind='estacionário'
    elif n in SPARSE:
        s=trim_silence(m)
        if len(s)>CAP_SPARSE*SR:
            # corta na janela mais quieta (0,25 s) entre 25 s e o limite, para não picotar um uivo ou trovão
            w=SR//4; lo=int(25*SR)//w; hi=int(CAP_SPARSE*SR)//w
            e=[float(np.sqrt(np.mean(s[i*w:(i+1)*w]**2))) for i in range(lo,hi)]
            cutat=(lo+int(np.argmin(e)))*w+w//2; print('  corte em',cutat/SR,'s, nível',min(e))
            s=s[:cutat]
        y=fadeends(s); cut=(0,0); kind='esparso'
    elif n in RHYTHM:
        a,b=steady(m,0.5); s=m[a:b]; P,q=period(s); cnt=max(1,int(len(s)//(P*SR)))
        L=int(round(cnt*P*SR)); 
        # início num pico de energia dentro do primeiro período
        e=np.abs(s[:int(P*SR)]); st0=max(0,int(np.argmax(np.convolve(e,np.ones(480)/480,'same')))-int(0.05*SR))
        y=s[st0:st0+L]
        if len(y)<L: y=s[:L]
        cut=(a/SR,(len(m)-b)/SR); kind='rítmico'; note=f'P={P:.3f}s q={q:.2f} n={cnt}'
    else:
        s=trim_silence(m,0.002,0.0)
        if len(s)>CAP_MUSIC*SR: s=s[:int(CAP_MUSIC*SR)]
        y=bake(s,int(4*SR)); cut=(0,0); kind='música'
    pk=float(np.abs(y).max())
    if pk>0.9: y=y*(0.9/pk)
    y=y.astype(np.float32)
    y.tofile(OUT+n+'.f32')
    wav=OUT+n+'.wav'
    subprocess.run(['ffmpeg','-v','error','-y','-f','f32le','-ar',str(SR),'-ac','1','-i',OUT+n+'.f32',wav])
    info[n]=dict(kind=kind,dur=len(y)/SR,phase=ph,cut=cut,note=note)
    print(f"{n:22s} {kind:12s} {len(y)/SR:6.1f}s phase={ph:.2f} cut={cut[0]:.1f}/{cut[1]:.1f} {note}")
old=json.load(open(OUT+'info.json')) if os.path.exists(OUT+'info.json') else {}
old.update(info); json.dump(old,open(OUT+'info.json','w'))
