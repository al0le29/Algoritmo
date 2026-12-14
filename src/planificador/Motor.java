package planificador;
import java.util.*;
import java.util.concurrent.locks.*;
import java.util.function.Consumer;
import modelo.Proceso;
import seguridad.Seguridad;
public class Motor {
    public static final int ENOLISTO = -1;
    final ReentrantLock lock = new ReentrantLock();
    final Condition tick = lock.newCondition(), libre = lock.newCondition(), turno = lock.newCondition();
    final Proceso[] todos; final List<Proceso> listos = new ArrayList<>(); final List<Thread> hebras = new ArrayList<>();
    final int ms; final Consumer<String> evento; final Runnable cambio; final Seguridad seguridad;
    int reloj, cpuLibreDesde, terminados; Proceso enCpu, turnoDe; boolean cpuLibre = true, activo = true;
    public Motor(Proceso[] ps, int ms, Consumer<String> evento, Runnable cambio, Seguridad seguridad) {
        todos = new Proceso[ps.length]; for (int i = 0; i < ps.length; i++) { todos[i] = ps[i].copia(); todos[i].orden = i; }
        this.ms = ms; this.evento = evento; this.cambio = cambio; this.seguridad = seguridad;
    }
    public int sysPlanifica(int t) {
        evento.accept("t=" + t + " modo usuario -> modo kernel: sysPlanifica"); int r = ENOLISTO;
        while (!listos.isEmpty()) {
            Proceso e = Planificador.elegir(listos);
            if (!seguridad.permite(e.usuario, "EJECUTAR")) { listos.remove(e); denegar(e); evento.accept("   EPERM: " + e.nombre() + " sin derecho EJECUTAR, se descarta"); continue; }
            StringBuilder l = new StringBuilder(); for (Proceso x : listos) l.append(l.length() == 0 ? "" : ", ").append(Planificador.desc(x));
            evento.accept("t=" + t + " listos=[" + l + "] -> " + e.nombre()); Planificador.cobrar(listos, e, evento); listos.remove(e); r = e.orden; break;
        }
        evento.accept("   modo kernel -> modo usuario, codigo " + r); return r;
    }
    void denegar(Proceso p) { p.denegado = true; p.estado = Proceso.TERMINADO; p.enRiesgo = false; terminados++; evento.accept("t=" + cpuLibreDesde + " " + p.nombre() + ": -> DENEGADO"); turno.signalAll(); }
    public void iniciar() {
        for (Proceso p : todos) hebras.add(new Thread(() -> correr(p), "Proceso-" + p.nombre()));
        hebras.add(new Thread(this::planificar, "Planificador"));
        if (ms > 0) { hebras.add(new Thread(this::relojear, "Reloj")); hebras.add(new Thread(this::auditar, "Auditor")); }
        for (Thread h : hebras) h.start();
    }
    public void esperarFin() { for (Thread h : hebras) try { h.join(); } catch (InterruptedException e) { } }
    public void detener() { lock.lock(); try { activo = false; tick.signalAll(); libre.signalAll(); turno.signalAll(); } finally { lock.unlock(); } cambio.run(); }
    void correr(Proceso p) {
        lock.lock();
        try {
            while (activo && p.estado != Proceso.TERMINADO) {
                while (activo && turnoDe != p) turno.await();
                if (!activo) return;
                int t0 = p.inicioTramo, tramo = p.rafaga();
                for (int k = 1; k <= tramo; k++) { esperarReloj(t0 + k); if (!activo) return; p.restante--; cambio.run(); }
                finTramo(p, t0 + tramo);
            }
        } catch (InterruptedException e) { } finally { lock.unlock(); }
    }
    void finTramo(Proceso p, int fin) {
        p.tramos.add(new int[]{p.inicioTramo, fin}); p.volverAlColor();
        if (p.restante == 0) { p.estado = Proceso.TERMINADO; p.fin = fin; terminados++; evento.accept("t=" + fin + " " + p.nombre() + ": EJECUCION -> TERMINADO"); }
        else { p.estado = Proceso.BLOQUEADO; p.yaBloqueo = true; p.desbloqueo = fin + p.es; evento.accept("t=" + fin + " " + p.nombre() + ": EJECUCION -> BLOQUEADO"); }
        turnoDe = null; enCpu = null; cpuLibre = true; cpuLibreDesde = fin; libre.signalAll(); cambio.run();
    }
    void planificar() {
        lock.lock();
        try {
            while (activo && terminados < todos.length) {
                while (activo && !cpuLibre) libre.await();
                if (!activo) break;
                int t = cpuLibreDesde; admitir(t);
                if (listos.isEmpty()) {
                    int prox = Integer.MAX_VALUE;
                    for (Proceso p : todos) { if (p.estado == Proceso.NUEVO) prox = Math.min(prox, p.llegada); else if (p.estado == Proceso.BLOQUEADO) prox = Math.min(prox, p.desbloqueo); }
                    if (prox == Integer.MAX_VALUE) break;
                    esperarReloj(prox); cpuLibreDesde = prox; continue;
                }
                decidir(t);
            }
        } catch (InterruptedException e) { } finally { activo = false; tick.signalAll(); libre.signalAll(); turno.signalAll(); lock.unlock(); cambio.run(); }
    }
    void admitir(int t) {
        for (Proceso p : todos) {
            if (p.estado == Proceso.NUEVO && p.llegada <= t && !seguridad.permite(p.usuario, "ENCOLAR")) { evento.accept("t=" + p.llegada + " " + p.nombre() + ": ENCOLAR denegado"); denegar(p); }
            else if (p.estado == Proceso.NUEVO && p.llegada <= t) { p.estado = Proceso.LISTO; p.listoDesde = p.llegada; listos.add(p); evento.accept("t=" + p.llegada + " " + p.nombre() + ": NUEVO -> LISTO"); }
            else if (p.estado == Proceso.BLOQUEADO && p.desbloqueo <= t) { p.estado = Proceso.LISTO; p.listoDesde = p.desbloqueo; listos.add(p); evento.accept("t=" + p.desbloqueo + " " + p.nombre() + ": BLOQUEADO -> LISTO"); }
        }
    }
    void decidir(int t) {
        int i = sysPlanifica(t);
        if (i == ENOLISTO) { cpuLibreDesde = t; return; }
        Proceso e = todos[i]; e.espera += t - e.listoDesde; if (e.inicio < 0) e.inicio = t;
        e.inicioTramo = t; e.estado = Proceso.EJECUCION; e.enRiesgo = false; enCpu = e; turnoDe = e; cpuLibre = false; turno.signalAll(); cambio.run();
    }
    void relojear() { try { while (true) { Thread.sleep(ms); lock.lock(); try { if (!activo) return; reloj++; tick.signalAll(); } finally { lock.unlock(); } cambio.run(); } } catch (InterruptedException e) { } }
    void auditar() {
        try {
            while (true) {
                Thread.sleep(Planificador.entero("auditor.ms", 50)); lock.lock();
                try { if (!activo) return; for (Proceso p : listos) p.enRiesgo = p.nivel > 0 && p.deuda >= Planificador.UMBRAL[p.nivel] - 1; } finally { lock.unlock(); }
                cambio.run();
            }
        } catch (InterruptedException e) { }
    }
    void esperarReloj(int t) throws InterruptedException { if (ms == 0) return; while (activo && reloj < t) tick.await(); }
    int espera(Proceso p) { return p.espera + (p.estado == Proceso.LISTO ? Math.max(0, reloj - p.listoDesde) : 0); }
    public int reloj() { lock.lock(); try { return reloj; } finally { lock.unlock(); } }
    public String cpu() { lock.lock(); try { return enCpu == null ? "libre" : enCpu.nombre(); } finally { lock.unlock(); } }
    public boolean terminado() { lock.lock(); try { return terminados == todos.length; } finally { lock.unlock(); } }
    public Proceso[] procesos() { return todos; }
    public Object[][] filas() {
        lock.lock();
        try {
            Object[][] f = new Object[todos.length][];
            for (int i = 0; i < todos.length; i++) {
                Proceso p = todos[i]; boolean viva = p.estado == Proceso.LISTO || p.estado == Proceso.EJECUCION;
                f[i] = new Object[]{p.nombre(), p.llegada, p.duracion, p.es, p.colorActual(), p.usuario, p.denegado ? "Denegado" : Proceso.ESTADOS[p.estado] + (p.estado == Proceso.LISTO && p.enRiesgo ? "" : ""), p.deuda, viva ? Planificador.prioridad(p) : "", p.inicio < 0 ? "" : p.inicio, p.fin < 0 ? "" : p.fin, p.denegado ? "" : espera(p)};
            }
            return f;
        } finally { lock.unlock(); }
    }
    public Object[][] cola() {
        lock.lock();
        try {
            List<Proceso> o = new ArrayList<>(listos); o.sort(Planificador.MEJOR.reversed()); Object[][] f = new Object[o.size()][];
            for (int i = 0; i < f.length; i++) { Proceso p = o.get(i); f[i] = new Object[]{i + 1, p.nombre(), p.colorActual(), p.deuda, Planificador.prioridad(p), Proceso.ESTADOS[p.estado] + (p.enRiesgo ? "" : "")}; }
            return f;
        } finally { lock.unlock(); }
    }
    public List<int[]> segmentos() {
        lock.lock();
        try {
            List<int[]> s = new ArrayList<>();
            for (Proceso p : todos) for (int[] t : p.tramos) s.add(new int[]{p.orden, t[0], t[1]});
            if (enCpu != null && ms > 0 && reloj > enCpu.inicioTramo) s.add(new int[]{enCpu.orden, enCpu.inicioTramo, reloj});
            return s;
        } finally { lock.unlock(); }
    }
}