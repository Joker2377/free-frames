import sys,re,json,ast,subprocess,pathlib,statistics as st,time
S=pathlib.Path(__file__).resolve().parent; OUT=S.parents[1]/'.work/pacing/results'
SCENES=('terrain','pvp','fly')
def call(*a): return subprocess.run([sys.executable,'-X','utf8',*map(str,a)],capture_output=True,text=True,encoding='utf8',errors='replace').stdout
def java(case):
    x=call(S/'java_run.py',1,case); d={m[1]:json.loads(m[2]) for m in re.finditer(r'PROBE (terrain|pvp|fly) (\{.*)',x)}
    late={m[1]:int(m[2]) for m in re.finditer(r'PROBE (\w+)_over4\.17ms=\d+ over8\.33ms=(\d+)',x)}
    why=[] if set(d)==set(SCENES) and 'PROBE done' in x and ' rc=0 Vulkan ' in x else ['incomplete or not Vulkan']
    if any(int(n) for n in re.findall(r'unfocused=(\d+)',x)): why.append('lost focus')
    why+=[f'{s}: {late[s]} frames >8.33 ms' for s in d if late.get(s,0)>.005*d[s]['frames']]
    return {s:{'avg':v['avg'],'low1':v['low1'],'p99':v['p99'],'late':late.get(s,0)} for s,v in d.items()},why
def horizon(i):
    x=call(S/'horizon_run.py',f'rubric{i}','match'); d={m[1]:ast.literal_eval(m[2]) for m in re.finditer(r"(?m)^(terrain|pvp|fly) (\{[^}]*\})",x)}
    return {s:{'avg':v['avg_fps'],'low1':v['low_1pct_fps'],'p99':v['p99_ms'],'late':int(v['max_ms']>8.33)} for s,v in d.items()},[] if set(d)==set(SCENES) else ['incomplete']
def med(runs,s,k): return st.median(r[s][k] for r in runs)
def main():
    n=int(sys.argv[1]); jobs={'case':sys.argv[2],'base':sys.argv[3] if len(sys.argv)>3 else 'base=+user'}
    good={'base':[],'case':[],'horizon':[]}; bad=[]
    for i in range(n):
        for w in (('base','case','horizon'),('horizon','case','base'))[i%2]:
            r,why=horizon(i) if w=='horizon' else java(jobs[w])
            print(f'{w} {i}:','INVALID '+'; '.join(why) if why else {s:(round(v['avg']),round(v['low1'])) for s,v in r.items()},flush=True)
            (bad.append((w,i,why)) if why else good[w].append(r))
    OUT.mkdir(exist_ok=True); (OUT/f'{int(time.time())}.json').write_text(json.dumps({'jobs':jobs,'good':good,'bad':bad},indent=1))
    need=n//2+1
    if any(len(v)<need for v in good.values()): print('VERDICT: NO RESULT, too few valid runs'); return 2
    ok=True
    def gate(name,p,txt):
        nonlocal ok; ok&=p; print(('PASS ' if p else 'FAIL ')+name+': '+txt)
    print(f"{'scene':8}"+''.join(f'{w:>22}' for w in good)+'   (median avg / 1% low / p99 ms)')
    for s in SCENES: print(f'{s:8}'+''.join(f"{med(r,s,'avg'):>9.0f}/{med(r,s,'low1'):.0f}/{med(r,s,'p99'):.2f}".rjust(22) for r in good.values()))
    c,b,h=good['case'],good['base'],good['horizon']
    for s in SCENES:
        gate(f'smooth {s}',med(c,s,'low1')>=.95*med(h,s,'low1'),f"1% low {med(c,s,'low1'):.0f}, needs {.95*med(h,s,'low1'):.0f} (95% of Horizon)")
        gate(f'no loss {s}',med(c,s,'avg')>=.95*med(b,s,'avg') and med(c,s,'low1')>=.93*med(b,s,'low1'),f"avg {med(c,s,'avg')/med(b,s,'avg'):.0%}, 1% low {med(c,s,'low1')/med(b,s,'low1'):.0%} of base")
        gate(f'no late frame {s}',med(c,s,'late')==0,f"median {med(c,s,'late'):.0f} frames >8.33 ms")
    print('invalid runs:',bad or 'none'); print('VERDICT:','PASS' if ok else 'FAIL','(speed only; see docs/frame-pacing.md for the picture and compatibility gates)'); return 0 if ok else 1
if __name__=='__main__': sys.exit(main())
