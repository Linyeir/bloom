# Prototype of the gong in ToneSynth.kt. Writes gong_old.wav and gong_new.wav to the current folder,
# so a new sound can be judged by ear before building the app. Needs numpy (uv run --with numpy tools/gong.py).
import numpy as np, wave, random
SR=44100
def save(name, x):
    x = np.clip(x, -32767, 32767).astype('<i2')
    with wave.open(name,'wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes(x.tobytes())

def old():
    partials=[(196.0,1.0),(394.2,.45),(588.1,.22),(991.0,.10),(1402.0,.05)]
    n=int(SR*4.5); t=np.arange(n)/SR
    v=sum(a*np.exp(-t*(0.9+k*0.6))*np.sin(2*np.pi*f*t) for k,(f,a) in enumerate(partials))
    att=np.minimum(1,t/0.008)
    return v*att*0.32*32767

# Mirrors ToneSynth.gongSamples() exactly (same constants, same loop order, same LCG noise)
MODES=[ # ratio, amp, decay/s, beat Hz, bloom s
 (1.000,1.00,0.95,0.70,0.00),
 (1.502,0.30,1.20,1.10,0.00),
 (2.720,0.62,1.25,1.60,0.06),
 (3.980,0.30,1.60,2.20,0.15),
 (5.150,0.32,1.80,2.70,0.20),
 (8.230,0.16,2.40,3.30,0.30),
 (11.85,0.07,3.20,4.00,0.40),
]
def new():
    f0=174.6; seconds=4.5; n=int(SR*seconds)
    out=np.zeros(n)
    seed=0x2545F491
    lp=0.0
    peak=0.0
    for i in range(n):
        t=i/SR
        # soft mallet, 18 ms raised-cosine attack
        a = 0.5-0.5*np.cos(np.pi*min(1.0,t/0.018))
        v=0.0
        for (r,amp,dec,beat,bloom) in MODES:
            f=f0*r
            env=amp*np.exp(-dec*t)
            if bloom>0: env*= 0.35+0.65*(1-np.exp(-t/bloom))
            v+=env*(0.68*np.sin(2*np.pi*(f-beat/2)*t)+0.32*np.sin(2*np.pi*(f+beat/2)*t+1.3))
        # mallet thump: low-passed noise, fades in 25 ms
        seed=(seed*1103515245+12345)&0x7fffffff
        noise=seed/0x3fffffff-1.0
        lp+=0.08*(noise-lp)
        v=v*a+lp*1.6*np.exp(-t/0.025)
        tail=min(1.0,(seconds-t)/0.5)
        out[i]=v*tail
    peak=np.abs(out).max()
    return out/peak*0.55*32767

o=old(); save('gong_old.wav',o)
nw=new(); save('gong_new.wav',nw)
for name,x in [('old',o),('new',nw)]:
    rms=lambda s:np.sqrt(np.mean(s**2))
    print(name,'peak',int(np.abs(x).max()),'rms 0-1s',int(rms(x[:SR])),'rms 2-3s',int(rms(x[2*SR:3*SR])),'rms 4-4.5s',int(rms(x[4*SR:int(4.5*SR)])))
