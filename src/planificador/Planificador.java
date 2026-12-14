package planificador;
import java.io.*;
import java.util.*;
import java.util.function.*;
import modelo.Proceso;
public class Planificador {
    public static final String[] NOMBRES = {"Algoritmo propuesto", "FIFO", "LIFO", "SJF", "Prioridad", "Round Robin", "SRTF", "RR con prioridad", "SJF con prioridad", "FIFO con prioridad"};
    static final Properties p = new Properties();
    static final int[] PESO = new int[3], UMBRAL = new int[3];
    static final String[] C = {"rojo", "amarillo", "verde"};
    static { defecto(); }
    public static void defecto() {
        p.clear(); int[] w = {5, 3, 1}, u = {0, 4, 3};
        for (int i = 0; i < 3; i++) { p.setProperty("peso." + C[i], "" + w[i]); p.setProperty("umbral." + C[i], "" + u[i]); }
        p.setProperty("auditor.ms", "50"); p.setProperty("ms.por.unidad", "500"); p.setProperty("rr.quantum", "3");
        p.setProperty("acceso.admin", "ENCOLAR,EJECUTAR"); p.setProperty("acceso.usuario", "ENCOLAR,EJECUTAR"); p.setProperty("acceso.invitado", "ENCOLAR"); p.setProperty("acceso.externo", "");
        calcular();
    }
    public static void cargar(String ruta) {
        File f = new File(ruta); if (!f.exists()) return;
        try (Reader in = new InputStreamReader(new FileInputStream(f), "UTF-8")) { Properties n = new Properties(); n.load(in); defecto(); p.putAll(n); calcular(); } catch (IOException e) { defecto(); }
    }
    static void calcular() { for (int i = 0; i < 3; i++) { PESO[i] = Math.max(1, entero("peso." + C[i], 1)); UMBRAL[i] = i == 0 ? 0 : Math.max(1, entero("umbral." + C[i], 3)); } }
    public static int entero(String clave, int defecto) { try { return Integer.parseInt(p.getProperty(clave, "" + defecto).trim()); } catch (NumberFormatException e) { return defecto; } }
    public static String texto(String clave, String defecto) { return p.getProperty(clave, defecto); }
    public static void poner(String clave, String valor) { p.setProperty(clave, valor); calcular(); }
    public static int prioridad(Proceso x) { return 2 * PESO[x.nivel] + x.deuda; }
    static final Comparator<Proceso> MEJOR = Comparator.comparingInt(Planificador::prioridad).thenComparingInt((Proceso x) -> x.deuda).thenComparingInt((Proceso x) -> -x.llegada).thenComparingInt((Proceso x) -> -x.orden);
    static boolean injusto(Proceso paso, Proceso espera) { return PESO[paso.nivel] <= PESO[espera.nivel] && paso.llegada > espera.llegada; }
    static Proceso elegir(List<Proceso> l) { return Collections.max(l, MEJOR); }
    static void cobrar(List<Proceso> listos, Proceso e, Consumer<String> log) {
        for (Proceso x : listos) if (x != e) x.deuda += injusto(e, x) ? 2 : 1;
        for (Proceso x : listos) if (x != e && x.nivel > 0 && x.deuda >= UMBRAL[x.nivel]) { log.accept("   sube " + x.nombre() + ": " + x.colorActual() + " -> " + Proceso.COLORES[x.nivel - 1]); x.nivel--; x.deuda = 0; x.enRiesgo = false; }
    }
    static String desc(Proceso x) { return x.nombre() + " (" + x.colorActual().charAt(0) + ", " + x.deuda + " -> " + prioridad(x) + ")"; }
    static Proceso[] copias(Proceso[] ps) { Proceso[] c = new Proceso[ps.length]; for (int i = 0; i < c.length; i++) { c[i] = ps[i].copia(); c[i].orden = i; } return c; }
    static void tramo(Proceso x, int ini, int fin) {
        if (x.inicio < 0) x.inicio = ini;
        if (!x.tramos.isEmpty() && x.tramos.get(x.tramos.size() - 1)[1] == ini) x.tramos.get(x.tramos.size() - 1)[1] = fin; else x.tramos.add(new int[]{ini, fin});
        x.fin = fin;
    }
    static Proceso[] cerrar(Proceso[] c) { for (Proceso x : c) { x.espera = x.fin - x.llegada - x.duracion; x.estado = Proceso.TERMINADO; } return c; }
    public static Proceso[] ejecutar(int alg, Proceso[] ps, int q, boolean menor, boolean lifoClase) {
        switch (alg) {
            case 0: return triaje(ps);
            case 1: return sinExpulsion(ps, (a, b) -> a.llegada < b.llegada);
            case 2: return sinExpulsion(lifoClase ? sinLlegadas(ps) : ps, (a, b) -> a.llegada >= b.llegada);
            case 3: return sinExpulsion(ps, (a, b) -> a.duracion < b.duracion);
            case 4: return sinExpulsion(ps, (a, b) -> mejorPrio(a, b, menor));
            case 5: return rr(ps, q);
            case 6: return srtf(ps);
            case 7: return rrPrioridad(ps, q, menor);
            case 8: return sinExpulsion(ps, (a, b) -> mejorPrio(a, b, menor) || (a.prioridad == b.prioridad && a.duracion < b.duracion));
            default: return sinExpulsion(ps, (a, b) -> mejorPrio(a, b, menor) || (a.prioridad == b.prioridad && a.llegada < b.llegada));
        }
    }
    static boolean mejorPrio(Proceso a, Proceso b, boolean menor) { return menor ? a.prioridad < b.prioridad : a.prioridad > b.prioridad; }
    static Proceso[] sinLlegadas(Proceso[] ps) { Proceso[] c = new Proceso[ps.length]; for (int i = 0; i < c.length; i++) c[i] = ps[i].copia(0); return c; }
    static Proceso[] triaje(Proceso[] ps) {
        Proceso[] c = copias(ps); int t = 0, hechos = 0;
        while (hechos < c.length) {
            List<Proceso> listos = new ArrayList<>(); for (Proceso x : c) if (x.estado != Proceso.TERMINADO && x.llegada <= t) listos.add(x);
            if (listos.isEmpty()) { t++; continue; }
            Proceso e = elegir(listos); cobrar(listos, e, m -> { }); tramo(e, t, t + e.duracion); t += e.duracion; e.estado = Proceso.TERMINADO; hechos++;
        }
        return cerrar(c);
    }
    static Proceso[] sinExpulsion(Proceso[] ps, BiPredicate<Proceso, Proceso> mejor) {
        Proceso[] c = copias(ps); List<Proceso> pend = new ArrayList<>(Arrays.asList(c)); int t = 0;
        while (!pend.isEmpty()) {
            Proceso e = null; for (Proceso x : pend) if (x.llegada <= t && (e == null || mejor.test(x, e))) e = x;
            if (e == null) { t++; continue; }
            pend.remove(e); tramo(e, t, t + e.duracion); t += e.duracion;
        }
        return cerrar(c);
    }
    static Proceso[] srtf(Proceso[] ps) {
        Proceso[] c = copias(ps); int t = 0, hechos = 0;
        while (hechos < c.length) {
            Proceso e = null; for (Proceso x : c) if (x.restante > 0 && x.llegada <= t && (e == null || x.restante < e.restante)) e = x;
            if (e == null) { t++; continue; }
            tramo(e, t, t + 1); e.restante--; t++; if (e.restante == 0) hechos++;
        }
        return cerrar(c);
    }
    static void llegan(Proceso[] c, int t, boolean[] en, Deque<Proceso> cola) { for (int i = 0; i < c.length; i++) if (c[i].llegada <= t && !en[i]) { cola.add(c[i]); en[i] = true; } }
    static Proceso[] rr(Proceso[] ps, int q) {
        Proceso[] c = copias(ps); int t = 0, hechos = 0; boolean[] en = new boolean[c.length]; Deque<Proceso> cola = new ArrayDeque<>(); llegan(c, t, en, cola);
        while (hechos < c.length) {
            if (cola.isEmpty()) { t++; llegan(c, t, en, cola); continue; }
            Proceso e = cola.poll(); int usa = Math.min(q, e.restante); tramo(e, t, t + usa); t += usa; e.restante -= usa; llegan(c, t, en, cola);
            if (e.restante > 0) cola.add(e); else hechos++;
        }
        return cerrar(c);
    }
    static Proceso[] rrPrioridad(Proceso[] ps, int q, boolean menor) {
        Proceso[] c = copias(ps); int n = c.length, t = 0, hechos = 0; int[] ultimo = new int[n]; for (int i = 0; i < n; i++) ultimo[i] = c[i].llegada;
        while (hechos < n) {
            int e = -1;
            for (int i = 0; i < n; i++) {
                if (c[i].restante <= 0 || c[i].llegada > t) continue;
                if (e == -1) { e = i; continue; }
                boolean mejor = c[i].prioridad != c[e].prioridad ? mejorPrio(c[i], c[e], menor) : ultimo[i] != ultimo[e] ? ultimo[i] < ultimo[e] : c[i].inicio < 0 && c[e].inicio >= 0;
                if (mejor) e = i;
            }
            if (e == -1) { t++; continue; }
            int usa = Math.min(q, c[e].restante); tramo(c[e], t, t + usa); t += usa; c[e].restante -= usa; ultimo[e] = t; if (c[e].restante == 0) hechos++;
        }
        return cerrar(c);
    }
}