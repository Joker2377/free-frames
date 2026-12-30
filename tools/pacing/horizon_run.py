import subprocess,sys,json,time,pathlib,shutil,os,re
from scene import BASE,PVP
S=pathlib.Path(__file__).resolve().parent; T=S.parents[1]/'.work/pacing'; B=T/'bin/horizon-windows-x64'; U=pathlib.Path(os.environ['APPDATA'])/'horizon'
def run(tag,shots=False,extra={}):
    H=T/'runs'/f'{tag}-{int(time.time())}'; (H/'saves').mkdir(parents=True); shutil.copytree(T/'world2',H/'saves/fps')
    o=(U/'options.txt').read_text(encoding='utf8')
    for k,v in {'fullscreen':'false','pauseOnLostFocus':'false','inactivityFpsLimit':'"minimized"','simulationDistance':'12','guiScale':'2',**extra}.items():
        o,n=re.subn(rf'(?m)^{k}:.*$',f'{k}:{v}',o); o+='' if n else f'\n{k}:{v}'
    (H/'options.txt').write_text(o,encoding='utf8'); shutil.copyfile(U/'horizon-graphics.txt',H/'horizon-graphics.txt')
    sock=str(H/'ctl.json'); env={**os.environ,'HORIZON_HOME':str(H),'HORIZON_NO_AUDIO':'1'}; log=open(H/'game.log','wb')
    p=subprocess.Popen([str(B/'horizon-client.exe'),'--resources',str(B/'.local/horizon-client/26.3'),'--control-socket',sock,'--world','fps','--creative','--width','1920','--height','1080','--render-distance','8','--name','VkTest'],cwd=H,env=env,stdout=log,stderr=log,stdin=subprocess.DEVNULL)
    def ctl(*a,t=60,ok=True):
        r=subprocess.run([str(B/'horizon-ctl.exe'),'--socket',sock,'--timeout',str(t),*map(str,a)],capture_output=True,text=True,encoding='utf8',env=env)
        if ok and (r.returncode or '"error"' in r.stdout[:200]): print('CTL',a,r.stdout[:300],r.stderr[:300])
        return r.stdout
    try:
        for _ in range(60):
            time.sleep(.5)
            if p.poll() is not None: print('DIED',p.returncode,(H/'game.log').read_text('utf8','replace')[-1500:]); return
            if '"error"' not in (x:=ctl('status',t=3,ok=False)) and x: break
        ctl('wait-ready',90)
        for c in BASE: ctl('command',c)
        time.sleep(8); out={}
        for s,pitch in (('terrain',25),('pvp',12)):
            if s=='pvp':
                for c in PVP: ctl('command',c)
                time.sleep(8)
            ctl('look',0,pitch)
            t=subprocess.Popen([str(B/'horizon-ctl.exe'),'--socket',sock,'--timeout','30','turn','450','0','--over','10'],stdout=subprocess.PIPE,stderr=subprocess.STDOUT,env=env)
            r=ctl('bench',10,'raw'); print('turn',t.communicate()[0][:150])
            (H/f'{s}.json').write_text(r); d=json.loads(r); print(s,{k:v for k,v in d.items() if not isinstance(v,(list,dict))},[k for k in d if isinstance(d[k],(list,dict))])
            print({k:json.loads(ctl('status')).get(k) for k in('particles','mobs')}); 
            if shots: ctl('look',0,pitch); ctl('screenshot',H/f'{s}.png')
        for c in open(S/'fly.txt').read().split('\n'): ctl('command',c)
        time.sleep(6); F=('fly',0.5,110,0.5,0.5,110,240.5,12,25)
        ctl(*F); time.sleep(.5); ctl('tp',0.5,110,0.5); time.sleep(6)
        d=json.loads(ctl(*F)); print('fly',{k:v for k,v in d.items() if not isinstance(v,(list,dict))})
        (H/'status.json').write_text(ctl('status'))
    finally:
        ctl('quit',ok=False)
        try: p.wait(15)
        except subprocess.TimeoutExpired: p.kill()
    print(tag,H)
MATCH={'textureFiltering':'1','mipmapLevels':'4','cutoutLeaves':'true','biomeBlendRadius':'2','maxAnisotropyBit':'1'}
if __name__=='__main__': run(sys.argv[1],extra=MATCH if 'match' in sys.argv[2:] else {})
