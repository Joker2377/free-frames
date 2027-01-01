package fpsprobe;
import java.nio.file.*; import java.util.*;
import net.minecraft.client.Minecraft;
public final class Probe {
    static int phase=-1; static boolean switching; static long t0,last,ts,tickNs; static boolean ticked; static final int M=400000; static long[] d=new long[M],k=new long[M]; static int n; static boolean shot;
    public static void tick(boolean s){ if(s) ts=System.nanoTime(); else { tickNs+=System.nanoTime()-ts; ticked=true; if(Crowd.ACTIVE) Crowd.tick(); if(AMBIENT) try{ Ambient.tick(Minecraft.getInstance()); }catch(Exception e){ throw new RuntimeException(e); } } }
    static final boolean AMBIENT=Boolean.getBoolean("probe.ambient");
    static final int SECONDS=Integer.getInteger("probe.seconds",10); static final boolean FIGHT=Boolean.getBoolean("probe.fight"); static final String SCENE=System.getProperty("probe.scene","pvp")+".txt"; static final int PLAYERS=Integer.getInteger("probe.players",60);
    static void file(Minecraft mc,String f) throws Exception { var s=mc.getSingleplayerServer(); var l=Files.readAllLines(Path.of(System.getProperty("probe.dir"),f)); s.execute(()->{ int people=0; for(var c:l) if(!c.startsWith("summon mannequin")||people++<PLAYERS) s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),c); }); }
    static volatile long fs; public static volatile boolean rec; static Thread rt; static final Map<String,double[]> H=new HashMap<>();
    static void sampler(){ rt=Thread.currentThread(); var t=new Thread(()->{ long seen=0; String key=null; long at=0; while(true){ java.util.concurrent.locks.LockSupport.parkNanos(100000); long f=fs;
            if(f!=seen){ if(key!=null){ var h=H.computeIfAbsent(key,q->new double[3]); double ms=(f-seen)/1e6; h[0]++; h[1]+=ms; h[2]=Math.max(h[2],ms); } key=null; seen=f; }
            if(rec&&key==null&&System.nanoTime()-f>1_200_000L){ var b=new StringBuilder(); int c=0; for(var e:rt.getStackTrace()){ String n=e.getClassName(); if(n.startsWith("java.")||n.startsWith("jdk.")) continue; b.append(n.substring(n.lastIndexOf('.')+1)).append('.').append(e.getMethodName()).append(':').append(e.getLineNumber()).append(" < "); if(++c==7) break; } if(fs==f) key=b.toString(); } } },"probe-sampler"); t.setDaemon(true); t.setPriority(10); t.start(); }
    static void dump(String s){ synchronized(H){ H.entrySet().stream().sorted((a,b)->Double.compare(b.getValue()[1],a.getValue()[1])).limit(7).forEach(e->System.out.printf("PROBE stall %s n=%.0f total=%.0fms max=%.1f  %s%n",s,e.getValue()[0],e.getValue()[1],e.getValue()[2],e.getKey())); H.clear(); } }
    public static void frame(Minecraft mc) throws Exception {
        long now=System.nanoTime(); if(rt==null) sampler(); fs=now; rec=phase==1||phase==3||phase==7; boolean tk=ticked; long tn=tickNs; Sections.INSTANCE.finish(tk); ticked=false; tickNs=0;
        if(phase==9) return; if(Picture.active){ Picture.frame(mc); return; } if(switching){ Switch.frame(mc); return; }
        if(mc.player==null||mc.level==null||mc.getSingleplayerServer()==null||mc.gui.overlay()!=null) return;
        if (phase < 0 && (!mc.player.connection.hasClientLoaded() || mc.gui.screen() != null)) return;
        if(phase<0){ phase=0; t0=now; file(mc,"base.txt"); System.out.println("PROBE start"); }
        if(mc.gui.screen()!=null) mc.gui.setScreen(null);
        double el=(now-t0)/1e9, x=Math.min(1,el/10); boolean run=phase==1||phase==3; if(mc.isWindowActive()) foc++; else unf++; if(phase==9) return; if(phase>=4){ fly(mc,now,el,tk,tn); return; }
        mc.player.setYRot(run?(float)(450*x*x*(3-2*x)):0); mc.player.setXRot(phase>=2?12:25);
        if((phase==1||phase==3)&&last!=0&&n<M){ d[n]=now-last; k[n++]=tk?tn:-1; }
        last=now;
        if(phase==0&&el>12){ if(Boolean.getBoolean("probe.switch")) switching=true; else if(FIGHT){ go(2,now); file(mc,SCENE); } else go(1,now); }
        else if(phase==1&&el>10){ report("terrain"); if(Boolean.getBoolean("probe.quick")){ System.out.println("PROBE done"); phase=9; mc.stop(); return; } go(2,now); file(mc,SCENE); }
        else if(phase==2&&el>8){ if(Crowd.ACTIVE&&!gathered){ gathered=true; Crowd.gather(mc); t0=now-4_000_000_000L; return; } if(Boolean.getBoolean("probe.picture")){ Picture.active=true; return; } particles(mc); System.out.println("PROBE entities="+mc.level.getEntityCount()+" particles="+mc.particleEngine.countParticles());
            if(Boolean.getBoolean("probe.shot")&&!shot){ shot=true; net.minecraft.client.Screenshot.grab(mc.gameDirectory,"pvp.png",mc.gameRenderer.mainRenderTarget(),1,c->{}); t0=now-7_000_000_000L; return; } go(3,now); }
        else if(phase==3&&el>SECONDS){ report("pvp"); if(FIGHT){ System.out.println("PROBE done"); phase=9; mc.stop(); return; } go(4,now); file(mc,"fly.txt"); }
    }
    static void fly(Minecraft mc,long now,double el,boolean tk,long tn){
        boolean mv=phase==5||phase==7; double z=mv?Math.min(1,el/12)*240:0; var p=mc.player; p.getAbilities().flying=true; p.setYRot(0); p.setXRot(25);
        if(mv||phase==6&&el<.05||phase==6){ p.setPos(.5,110,.5+z); p.setOldPosAndRot(); p.setDeltaMovement(0,0,0); }
        if(phase==7&&last!=0&&n<M){ d[n]=now-last; k[n++]=tk?tn:-1; } last=now;
        if(phase==4&&el>6||phase==6&&el>6) go(phase+1,now); else if(phase==5&&el>12) go(6,now);
        else if(phase==7&&el>12){ report("fly"); phase=8; System.out.println("PROBE done"); mc.stop(); }
    }
    static void go(int p,long now){ System.out.println("PROBE phase "+p+" "+System.currentTimeMillis()); phase=p; t0=now; n=0; last=0; Sections.INSTANCE.clear(); }
    static double low(long[] a,double f){ int c=Math.max(1,(int)Math.ceil(n*f)); long w=0; for(int i=n-c;i<n;i++) w+=a[i]; return c*1e9/w; }
    static int groups; public static void items(List<net.minecraft.client.renderer.feature.ItemFeatureRenderer.Submit> l){
        if(phase!=2||groups>=6||System.nanoTime()-t0<6e9) return; groups++; var kinds=new TreeMap<String,Integer>();
        for(var s:l) for(var q:s.quads()){ var m=q.materialInfo(); kinds.merge(m.itemRenderType().pipeline().getLocation().getPath()+" "+m.sprite().contents().name()+" tint="+m.tintIndex()+" light="+m.lightEmission()+" animated="+m.sprite().contents().isAnimated(),1,Integer::sum); }
        System.out.println("PROBE items submits="+l.size()+" quads="+kinds); }
    static void particles(Minecraft mc) throws Exception { var all=net.minecraft.client.particle.ParticleEngine.class.getDeclaredField("particles"); all.setAccessible(true); var stats=new TreeMap<String,double[]>();
        var get=new java.lang.reflect.Field[5]; int i=0; for(var n:List.of("age","lifetime","x","y","z")){ get[i]=net.minecraft.client.particle.Particle.class.getDeclaredField(n); get[i++].setAccessible(true); }
        for(var group:((Map<?,?>)all.get(mc.particleEngine)).values()){ var f=net.minecraft.client.particle.ParticleGroup.class.getDeclaredField("particles"); f.setAccessible(true); for(var q:(Collection<?>)f.get(group)){ var v=stats.computeIfAbsent(q.getClass().getSimpleName(),k->new double[4]); v[0]++; v[1]+=get[0].getInt(q); v[2]+=get[1].getInt(q); v[3]+=Math.sqrt(mc.player.distanceToSqr(get[2].getDouble(q),get[3].getDouble(q),get[4].getDouble(q))); } }
        stats.forEach((k,v)->System.out.printf(Locale.ROOT,"PROBE particles %s n=%.0f age=%.1f lifetime=%.1f distance=%.1f%n",k,v[0],v[1]/v[0],v[2]/v[0],v[3]/v[0])); }
    static boolean gathered; static int foc,unf; static void report(String s){ rec=false; System.out.println("PROBE end "+s+" "+System.currentTimeMillis()); dump(s); Gpu.report(s); Sections.INSTANCE.report(); var b=new StringBuilder("PROBE raw "+s+" focused="+foc+" unfocused="+unf+" "); foc=unf=0; for(int i=n/2;i<Math.min(n,n/2+70);i++) b.append(k[i]>=0?"T":"").append(d[i]/10000).append(" "); System.out.println(b); long[] a=Arrays.copyOf(d,n); Arrays.sort(a); long sum=0; for(long x:a) sum+=x; long cut=a[n-Math.max(1,n/100)];
        int t=0,slowTick=0,slow=0; double tf=0,nf=0,tt=0; for(int i=0;i<n;i++){ if(d[i]>=cut){slow++; if(k[i]>=0) slowTick++;} if(k[i]>=0){t++;tf+=d[i];tt+=k[i];} else nf+=d[i]; }
        int o4=0,o8=0; for(long x:a){ if(x>4166667) o4++; if(x>8333333) o8++; } System.out.println("PROBE "+s+"_over4.17ms="+o4+" over8.33ms="+o8);
        System.out.printf(Locale.ROOT,"PROBE %s {\"avg\":%.1f,\"low1\":%.1f,\"low01\":%.1f,\"p50\":%.3f,\"p95\":%.3f,\"p99\":%.3f,\"max\":%.2f,\"frames\":%d,\"ticks\":%d,\"slow_are_tick\":%.3f,\"tick_frame_ms\":%.3f,\"other_frame_ms\":%.3f,\"tick_ms\":%.3f}%n",s,n*1e9/sum,low(a,.01),low(a,.001),a[n/2]/1e6,a[(int)(n*.95)]/1e6,a[(int)(n*.99)]/1e6,a[n-1]/1e6,n,t,(double)slowTick/slow,tf/t/1e6,nf/(n-t)/1e6,tt/t/1e6); }
}
