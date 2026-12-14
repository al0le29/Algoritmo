package planificador;
import static org.junit.jupiter.api.Assertions.*;
import java.lang.reflect.*;
import java.util.*;
import metricas.Metricas;
import modelo.Proceso;
import org.junit.jupiter.api.*;
import seguridad.Seguridad;
class PruebasTest {
    @BeforeEach void valoresPorDefecto() { Planificador.defecto(); }
    static Proceso p(String n, int ll, int d, String c) { return new Proceso(n, ll, d, 0, c); }
    static Proceso[] ej1() { return new Proceso[]{p("P1", 0, 3, "Rojo"), p("P2", 0, 2, "Verde"), p("P3", 1, 2, "Amarillo"), p("P4", 2, 2, "Rojo"), p("P5", 4, 2, "Rojo"), p("P6", 6, 2, "Amarillo")}; }
    static String orden(List<int[]> segs, Proceso[] ps) { List<int[]> s = new ArrayList<>(segs); s.sort(Comparator.comparingInt(x -> x[1])); StringBuilder b = new StringBuilder(); for (int[] x : s) b.append(ps[x[0]].nombre()).append("(").append(x[1]).append("-").append(x[2]).append(") "); return b.toString(); }
    static String orden(Proceso[] r) { List<int[]> s = new ArrayList<>(); for (Proceso x : r) for (int[] t : x.tramos) s.add(new int[]{x.orden, t[0], t[1]}); return orden(s, r); }
    static int[] esperas(Proceso[] r) { int[] e = new int[r.length]; for (int i = 0; i < e.length; i++) e[i] = r[i].espera; return e; }
    static Motor motor(Proceso[] ps, List<String> ev) { return new Motor(ps, 0, ev::add, () -> { }, new Seguridad()); }
    static void correr(Motor m) { m.iniciar(); m.esperarFin(); }
    @Test void ejemplo1OrdenYEsperas() { Proceso[] r = Planificador.ejecutar(0, ej1(), 3, true, false); assertEquals("P1(0-3) P4(3-5) P5(5-7) P3(7-9) P2(9-11) P6(11-13) ", orden(r)); assertArrayEquals(new int[]{0, 9, 6, 1, 1, 5}, esperas(r)); }
    @Test void ejemplo2DosPromocionesYEmpates() {
        Proceso[] ps = {p("P1", 0, 2, "Amarillo"), p("P2", 0, 4, "Amarillo"), p("P3", 0, 4, "Amarillo"), p("P4", 5, 2, "Rojo"), p("P5", 5, 1, "Rojo"), p("P6", 6, 1, "Verde")};
        assertArrayEquals(new int[]{0, 2, 9, 1, 3, 7}, esperas(Planificador.ejecutar(0, ps, 3, true, false)));
    }
    @Test void prioridadEsDosPesosMasDeuda() { Proceso a = p("A", 0, 1, "Amarillo"); assertEquals(6, Planificador.prioridad(a)); a.deuda = 3; assertEquals(9, Planificador.prioridad(a)); }
    @Test void desempatePorMenorNumeroDeProceso() { Proceso a = p("A", 0, 5, "Verde"), b = p("B", 0, 1, "Verde"); a.orden = 1; b.orden = 0; assertEquals("B", Planificador.elegir(new ArrayList<>(List.of(a, b))).nombre()); }
    @Test void adelantoInjustoSoloSiPasaIgualOMenosUrgenteQueLlegoDespues() {
        Proceso viejo = p("V", 0, 1, "Verde"), nuevoV = p("N", 3, 1, "Verde"), nuevoR = p("R", 3, 1, "Rojo");
        assertTrue(Planificador.injusto(nuevoV, viejo)); assertFalse(Planificador.injusto(nuevoR, viejo)); assertFalse(Planificador.injusto(viejo, nuevoV));
    }
    @Test void promocionSubeDeColorYReiniciaLaDeuda() {
        Proceso e = p("E", 0, 1, "Rojo"), v = p("V", 0, 1, "Verde"); List<Proceso> l = new ArrayList<>(List.of(e, v));
        Planificador.cobrar(l, e, m -> { }); Planificador.cobrar(l, e, m -> { }); assertEquals("Verde", v.colorActual()); Planificador.cobrar(l, e, m -> { }); assertEquals("Amarillo", v.colorActual()); assertEquals(0, v.deuda);
    }
    @Test void antiStarvationNadieQuedaSinAtender() {
        Proceso[] ps = new Proceso[12]; ps[0] = p("V", 0, 1, "Verde"); for (int i = 1; i < 12; i++) ps[i] = p("R" + i, 0, 1, "Rojo");
        Proceso[] r = Planificador.ejecutar(0, ps, 3, true, false); for (Proceso x : r) assertTrue(x.fin > 0); assertEquals(12, r.length);
    }
    @Test void antiStarvationCasoDelDocumentoVerdeFrenteARojosQueLlegan() {
        Proceso[] ps = new Proceso[13]; ps[0] = p("V", 0, 1, "Verde"); for (int i = 1; i <= 12; i++) ps[i] = p("R" + i, i - 1, 1, "Rojo");
        Proceso[] r = Planificador.ejecutar(0, ps, 3, true, false); assertEquals(7, r[0].inicio); assertEquals(7, r[0].espera); for (Proceso x : r) assertTrue(x.fin > 0);
    }
    @Test void todosLosAlgoritmosAtiendenATodosSinTraslapes() {
        Proceso[] ps = {p("A", 2, 3, "Amarillo"), p("B", 4, 1, "Rojo"), p("C", 0, 3, "Verde"), p("D", 1, 4, "Verde"), p("E", 3, 2, "Amarillo")};
        for (int i = 0; i < Planificador.NOMBRES.length; i++) {
            Proceso[] r = Planificador.ejecutar(i, ps, 2, true, false); boolean[] ocupado = new boolean[40];
            for (Proceso x : r) {
                int suma = 0;
                for (int[] t : x.tramos) { assertTrue(t[0] >= x.llegada, Planificador.NOMBRES[i]); for (int u = t[0]; u < t[1]; u++) { assertFalse(ocupado[u], Planificador.NOMBRES[i] + " traslape t=" + u); ocupado[u] = true; } suma += t[1] - t[0]; }
                assertEquals(x.duracion, suma, Planificador.NOMBRES[i]);
            }
        }
    }
    @Test void hebrasDanElMismoOrdenQueLaSimulacion() { Motor m = motor(ej1(), new ArrayList<>()); correr(m); assertEquals(orden(Planificador.ejecutar(0, ej1(), 3, true, false)), orden(m.segmentos(), m.procesos())); }
    @Test void entradaSalidaPasaPorBloqueadoYVuelveAListo() {
        Proceso[] ps = {new Proceso("P1", 0, 4, 0, "Verde", 2, "usuario"), p("P2", 1, 3, "Amarillo")}; List<String> ev = Collections.synchronizedList(new ArrayList<>()); Motor m = motor(ps, ev); correr(m);
        assertTrue(ev.stream().anyMatch(s -> s.contains("P1: EJECUCION -> BLOQUEADO"))); assertTrue(ev.stream().anyMatch(s -> s.contains("P1: BLOQUEADO -> LISTO"))); assertTrue(m.terminado());
    }
    @Test void usuarioSinDerechoNoEjecutaYNoCuentaEnLasMetricas() {
        Proceso[] ps = {p("A", 0, 3, "Rojo"), new Proceso("B", 0, 2, 0, "Rojo", 0, "externo")}; Motor m = motor(ps, new ArrayList<>()); correr(m);
        assertTrue(m.procesos()[1].denegado); assertEquals(1, new Metricas(m.procesos()).n);
    }
    @Test void sysPlanificaDevuelveENOLISTOSinProcesos() { assertEquals(Motor.ENOLISTO, motor(new Proceso[0], new ArrayList<>()).sysPlanifica(0)); }
    @Test void matrizDeAcceso() { Seguridad a = new Seguridad(); assertTrue(a.permite("invitado", "ENCOLAR")); assertFalse(a.permite("invitado", "EJECUTAR")); a.conceder("invitado", "EJECUTAR"); assertTrue(a.permite("invitado", "EJECUTAR")); }
    @Test void metricasDeFifo() {
        Metricas m = new Metricas(Planificador.ejecutar(1, new Proceso[]{p("A", 0, 4, "Rojo"), p("B", 1, 2, "Rojo"), p("C", 10, 2, "Rojo")}, 3, true, false));
        assertEquals(3, m.n); assertEquals(0.25, m.throughput, 1e-9); assertEquals(1.0, m.esperaProm, 1e-9); assertEquals(11.0 / 3, m.turnaroundProm, 1e-9); assertEquals(100.0 / 3, m.ociosa, 1e-9);
    }
    @Test void bitacoraCifradaOcultaElTextoYRechazaClaveIncorrecta() {
        Seguridad b = new Seguridad(); b.agregar("linea uno"); b.cifrar("abc".toCharArray()); b.agregar("linea dos");
        assertTrue(b.cifrada()); assertFalse(b.texto().contains("linea")); assertFalse(b.descifrar("mala".toCharArray())); assertTrue(b.descifrar("abc".toCharArray())); assertEquals("linea uno\nlinea dos", b.texto());
    }
    @Test void parametrosCambianLaPrioridad() { Planificador.poner("peso.verde", "2"); assertEquals(4, Planificador.prioridad(p("V", 0, 1, "Verde"))); Planificador.defecto(); assertEquals(2, Planificador.prioridad(p("V", 0, 1, "Verde"))); }
    public static void main(String[] args) throws Exception {
        int ok = 0, mal = 0;
        for (Method m : PruebasTest.class.getDeclaredMethods()) {
            if (!m.isAnnotationPresent(Test.class)) continue;
            Constructor<PruebasTest> k = PruebasTest.class.getDeclaredConstructor(); k.setAccessible(true); PruebasTest o = k.newInstance(); o.valoresPorDefecto();
            try { m.setAccessible(true); m.invoke(o); ok++; System.out.println("OK     " + m.getName()); } catch (InvocationTargetException e) { mal++; System.out.println("FALLA  " + m.getName() + ": " + e.getCause()); }
        }
        System.out.println("\n" + ok + " pruebas correctas, " + mal + " con falla");
    }
}