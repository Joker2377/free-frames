import ctypes,ctypes.wintypes as w,sys,time
u=ctypes.windll.user32; k=ctypes.windll.kernel32; H=ctypes.c_void_p
class MI(ctypes.Structure): _fields_=[('dx',w.LONG),('dy',w.LONG),('data',w.DWORD),('flags',w.DWORD),('time',w.DWORD),('extra',ctypes.c_size_t)]
class IN(ctypes.Structure): _fields_=[('type',w.DWORD),('mi',MI)]
CB=ctypes.WINFUNCTYPE(w.BOOL,H,w.LPARAM)
k.OpenProcess.restype=H; u.GetForegroundWindow.restype=H; u.GetWindowThreadProcessId.argtypes=[H,H]; u.IsWindowVisible.argtypes=[H]; u.ShowWindow.argtypes=[H,ctypes.c_int]; u.EnumWindows.argtypes=[CB,w.LPARAM]
def ours(h):
    p=w.DWORD(); u.GetWindowThreadProcessId(h,ctypes.byref(p)); o=k.OpenProcess(0x1000,False,p.value)
    if not o: return False
    b=ctypes.create_unicode_buffer(600); n=w.DWORD(600); k.QueryFullProcessImageNameW(H(o),0,b,ctypes.byref(n)); k.CloseHandle(H(o))
    return b.value.lower().endswith('\\java.exe') and '.gradle\\jdks' in b.value.lower()
def windows():
    found=[]
    @CB
    def each(h,_):
        r=w.RECT(); u.GetWindowRect(H(h),ctypes.byref(r))
        if u.IsWindowVisible(h) and r.right-r.left>600 and ours(h): found.append(h)
        return True
    u.EnumWindows(each,0); return found
begin=time.time(); end=begin+float(sys.argv[1]); step=1; ok=False; check=0; sent=front=refused=raised=0; nxt=time.perf_counter(); seen=None
while time.time()<end:
    now=time.perf_counter()
    if now>=check:
        ok=ours(u.GetForegroundWindow()); check=now+.05
        if not ok and raised<3:
            for h in windows():
                if seen is None: seen=now
                if now-seen>3+4*raised: u.ShowWindow(h,6); time.sleep(.3); u.ShowWindow(h,9); raised+=1
    if not ok: time.sleep(.05); nxt=time.perf_counter(); continue
    while time.perf_counter()<nxt: pass
    nxt+=.001; i=IN(0,MI(step,0,0,1,0,0)); n=u.SendInput(1,ctypes.byref(i),ctypes.sizeof(IN)); front+=1; sent+=n; refused+=1-n; step=-step
print('MOUSE sent',sent,'refused',refused,'raised',raised)
