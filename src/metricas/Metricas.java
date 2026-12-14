package metricas;
import modelo.Proceso;
import planificador.Planificador;
public class Metricas {
    public int n;
    public double throughput, esperaProm, turnaroundProm, retornoProm, respuestaProm, esperaMax, ociosa;
    public Metricas(Proceso[] ps) {
        int ini = Integer.MAX_VALUE, fin = 0, ocupada = 0, esp = 0, ret = 0, res = 0, tur = 0;
        for (Proceso x : ps) {
            if (x.denegado || x.fin < 0) continue;
            n++; ini = Math.min(ini, x.llegada); fin = Math.max(fin, x.fin); ocupada += x.duracion; esp += x.espera; ret += x.fin; res += x.respuesta(); tur += x.fin - x.llegada; esperaMax = Math.max(esperaMax, x.espera);
        }
        if (n == 0) return;
        double span = fin - ini; throughput = n / span; esperaProm = (double) esp / n; retornoProm = (double) ret / n; respuestaProm = (double) res / n; turnaroundProm = (double) tur / n; ociosa = 100.0 * (span - ocupada) / span;
    }
    public static String comparar(Proceso[] ps, int q, boolean menor, boolean lifo) {
        int k = Planificador.NOMBRES.length; double[][] v = new double[5][k];
        String t = "Comparacion de algoritmos\n\n" + String.format("%-24s %10s %10s %10s %10s %10s\n", "Algoritmo", "Throughput", "Espera", "Turnaround", "Respuesta", "CPU ociosa");
        for (int i = 0; i < k; i++) {
            Metricas m = new Metricas(Planificador.ejecutar(i, ps, q, menor, lifo)); v[0][i] = m.throughput; v[1][i] = m.esperaProm; v[2][i] = m.turnaroundProm; v[3][i] = m.respuestaProm; v[4][i] = m.ociosa;
            t += String.format("%-24s %10.3f %10.2f %10.2f %10.2f %9.1f%%\n", Planificador.NOMBRES[i], v[0][i], v[1][i], v[2][i], v[3][i], v[4][i]);
        }
        return t + "\nMayor throughput: " + mejor(v[0], true) + "\nMenor espera:     " + mejor(v[1], false) + "\nMenor turnaround: " + mejor(v[2], false) + "\nMenor respuesta:  " + mejor(v[3], false) + "\nMenor CPU ociosa: " + mejor(v[4], false);
    }
    static String mejor(double[] v, boolean mayor) {
        double b = v[0]; for (double x : v) b = mayor ? Math.max(b, x) : Math.min(b, x);
        String s = ""; for (int i = 0; i < v.length; i++) if (Math.abs(v[i] - b) < 1e-9) s += (s.isEmpty() ? "" : ", ") + Planificador.NOMBRES[i];
        return s;
    }
}