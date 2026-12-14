package modelo;
import java.util.*;
public class Proceso {
    public static final String[] COLORES = {"Rojo", "Amarillo", "Verde"}, ESTADOS = {"Nuevo", "Listo", "Ejecucion", "Bloqueado", "Terminado"};
    public static final int NUEVO = 0, LISTO = 1, EJECUCION = 2, BLOQUEADO = 3, TERMINADO = 4;
    private final String nombre;
    public final int llegada, duracion, prioridad, es;
    public final String color, usuario;
    public int orden, nivel, deuda, restante, estado, inicio = -1, fin = -1, espera, listoDesde, desbloqueo, inicioTramo;
    public boolean yaBloqueo, enRiesgo, denegado;
    public final List<int[]> tramos = new ArrayList<>();
    public Proceso(String nombre, int llegada, int duracion, int prioridad, String color) { this(nombre, llegada, duracion, prioridad, color, 0, "usuario"); }
    public Proceso(String nombre, int llegada, int duracion, int prioridad, String color, int es, String usuario) {
        this.nombre = nombre; this.llegada = llegada; this.duracion = duracion; this.prioridad = prioridad; this.color = color; this.es = es; this.usuario = usuario; restante = duracion; volverAlColor();
    }
    public void volverAlColor() { int i = Arrays.asList(COLORES).indexOf(color); nivel = i < 0 ? 2 : i; deuda = 0; enRiesgo = false; }
    public Proceso copia(int llegada) { Proceso c = new Proceso(nombre, llegada, duracion, prioridad, color, es, usuario); c.orden = orden; return c; }
    public Proceso copia() { return copia(llegada); }
    public String nombre() { return nombre; }
    public String colorActual() { return COLORES[nivel]; }
    public int rafaga() { return es > 0 && !yaBloqueo ? Math.min(restante, (duracion + 1) / 2) : restante; }
    public int respuesta() { return inicio < 0 ? 0 : inicio - llegada; }
    public String toString() { return nombre; }
}