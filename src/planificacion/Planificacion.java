package planificacion;
import java.awt.*;
import java.net.URL;
import java.text.ParseException;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.*;
import metricas.Metricas;
import modelo.Proceso;
import planificador.Planificador;
import seguridad.Seguridad;
public class Planificacion extends JFrame {
    static final Color[] PALETA = {new Color(200, 245, 140), new Color(250, 165, 240), new Color(250, 165, 165), new Color(160, 245, 230), new Color(165, 185, 250), new Color(250, 225, 150), new Color(190, 220, 160), new Color(220, 190, 250), new Color(250, 200, 160), new Color(170, 215, 245)};
    static final int U = 40, X = 20, Y = 15, H = 50;
    static final TableCellRenderer RENDER_COLOR = (t, v, sel, foco, f, c) -> {
        JLabel l = new JLabel(" " + v); l.setOpaque(true); String s = String.valueOf(v);
        l.setBackground(sel ? t.getSelectionBackground() : s.equals("Rojo") ? new Color(250, 165, 165) : s.equals("Amarillo") ? new Color(250, 236, 150) : s.equals("Verde") ? new Color(175, 230, 175) : t.getBackground());
        return l;
    };
    final DefaultTableModel modelo = new DefaultTableModel(new String[]{"Proceso", "Llegada", "Rafaga", "Prioridad", "Color", "E/S", "Usuario"}, 0);
    final JTable tabla = new JTable(modelo);
    final JSpinner spQuantum = new JSpinner(new SpinnerNumberModel(Math.max(1, Planificador.entero("rr.quantum", 3)), 1, 1000, 1));
    final JCheckBox chkMenorMayor = new JCheckBox("Menor numero = mayor prioridad", true), chkLifoClase = new JCheckBox("LIFO estilo clase", false);
    final JTabbedPane tabs = new JTabbedPane(JTabbedPane.TOP, JTabbedPane.SCROLL_TAB_LAYOUT);
    final Monitor monitor = new Monitor(this::leer);
    public Planificacion() {
        setTitle("Planificacion de procesos - Triaje con deuda ponderada"); setSize(1400, 760); setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE); setLocationRelativeTo(null);
        Object[][] ejemplo = {{"A", 2, 3, 2, "Amarillo", 0, "usuario"}, {"B", 4, 1, 1, "Rojo", 0, "usuario"}, {"C", 0, 3, 0, "Verde", 0, "usuario"}, {"D", 1, 4, 3, "Verde", 0, "usuario"}, {"E", 3, 2, 4, "Amarillo", 0, "usuario"}};
        for (Object[] fila : ejemplo) modelo.addRow(fila);
        tabla.setRowHeight(24); tabla.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        tabla.getColumnModel().getColumn(4).setCellEditor(new DefaultCellEditor(new JComboBox<>(Proceso.COLORES))); tabla.getColumnModel().getColumn(4).setCellRenderer(RENDER_COLOR);
        tabla.getColumnModel().getColumn(6).setCellEditor(new DefaultCellEditor(new JComboBox<>(Seguridad.USUARIOS)));
        int[] anchos = {60, 55, 55, 65, 75, 40, 70}; for (int i = 0; i < anchos.length; i++) tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        JScrollPane scroll = new JScrollPane(tabla); scroll.setBorder(BorderFactory.createTitledBorder("Datos de los procesos"));
        JButton btnAgregar = new JButton("Agregar"), btnEliminar = new JButton("Eliminar"), btnResolver = new JButton("Resolver todos y elegir el mejor");
        btnAgregar.addActionListener(e -> agregarFila()); btnEliminar.addActionListener(e -> eliminarFilas()); btnResolver.addActionListener(e -> resolver(true));
        JPanel botones = new JPanel(new GridLayout(1, 2, 8, 0)); botones.add(btnAgregar); botones.add(btnEliminar);
        JPanel filaQuantum = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0)); filaQuantum.add(new JLabel("Quantum:  ")); filaQuantum.add(spQuantum);
        JPanel sur = new JPanel(new GridLayout(5, 1, 0, 6)); sur.setBorder(BorderFactory.createEmptyBorder(6, 8, 8, 8)); sur.add(botones); sur.add(filaQuantum); sur.add(chkMenorMayor); sur.add(chkLifoClase); sur.add(btnResolver);
        JPanel izquierda = new JPanel(new BorderLayout()); izquierda.setPreferredSize(new Dimension(440, 600)); izquierda.add(scroll, BorderLayout.CENTER); izquierda.add(sur, BorderLayout.SOUTH);
        JButton btnSalir = new JButton("Salir"); btnSalir.addActionListener(e -> { JOptionPane.showMessageDialog(this, "Fin del programa"); System.exit(0); });
        JLabel nombres = new JLabel("  Alejandro Lorenzo Eusebio  |  Diego Alberto Moreno Hernandez"); nombres.setFont(new Font("SansSerif", Font.BOLD, 11));
        JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2)); JLabel logo = logo(70); if (logo != null) derecha.add(logo); derecha.add(btnSalir);
        JPanel inferior = new JPanel(new BorderLayout()); inferior.add(nombres, BorderLayout.WEST); inferior.add(derecha, BorderLayout.EAST);
        add(izquierda, BorderLayout.WEST); add(tabs, BorderLayout.CENTER); add(inferior, BorderLayout.SOUTH);
        resolver(false);
    }
    JLabel logo(int ancho) {
        URL url = getClass().getResource("/planificacion/TEScolor.png"); if (url == null) return null;
        ImageIcon icono = new ImageIcon(url); if (icono.getIconWidth() <= 0) return null;
        return new JLabel(new ImageIcon(icono.getImage().getScaledInstance(ancho, icono.getIconHeight() * ancho / icono.getIconWidth(), Image.SCALE_SMOOTH)));
    }
    Proceso[] leer() {
        if (tabla.isEditing()) tabla.getCellEditor().stopCellEditing();
        int n = modelo.getRowCount();
        if (n == 0) { JOptionPane.showMessageDialog(this, "Agrega al menos un proceso"); return null; }
        Proceso[] ps = new Proceso[n];
        for (int r = 0; r < n; r++) {
            String nombre = String.valueOf(modelo.getValueAt(r, 0)).trim(), color = String.valueOf(modelo.getValueAt(r, 4)).trim(), usuario = String.valueOf(modelo.getValueAt(r, 6)).trim(); int llegada, rafaga, prioridad, es;
            try { llegada = entero(r, 1); rafaga = entero(r, 2); prioridad = entero(r, 3); es = entero(r, 5); } catch (NumberFormatException ex) { error(r, "Llegada, Rafaga, Prioridad y E/S deben ser numeros enteros"); return null; }
            if (nombre.isEmpty()) { error(r, "El nombre del proceso no puede estar vacio"); return null; }
            if (llegada < 0) { error(r, "La llegada no puede ser negativa"); return null; }
            if (rafaga <= 0) { error(r, "La rafaga debe ser mayor que 0"); return null; }
            if (es < 0) { error(r, "La E/S no puede ser negativa"); return null; }
            if (!Arrays.asList(Proceso.COLORES).contains(color)) { error(r, "El color debe ser Rojo, Amarillo o Verde"); return null; }
            if (!Arrays.asList(Seguridad.USUARIOS).contains(usuario)) { error(r, "El usuario debe ser admin, usuario, invitado o externo"); return null; }
            ps[r] = new Proceso(nombre, llegada, rafaga, prioridad, color, es, usuario); ps[r].orden = r;
        }
        return ps;
    }
    void resolver(boolean avisar) {
        Proceso[] ps = leer(); if (ps == null) return;
        try { spQuantum.commitEdit(); } catch (ParseException ex) { JOptionPane.showMessageDialog(this, "El quantum debe ser un numero entero mayor que 0"); return; }
        int q = (Integer) spQuantum.getValue(); boolean menor = chkMenorMayor.isSelected(), lifo = chkLifoClase.isSelected();
        JTextArea area = new JTextArea(Metricas.comparar(ps, q, menor, lifo)); area.setEditable(false); area.setFont(new Font("Monospaced", Font.PLAIN, 13)); area.setMargin(new Insets(10, 10, 10, 10));
        tabs.removeAll(); tabs.addTab("Comparacion", new JScrollPane(area)); tabs.addTab("Monitor en vivo", monitor);
        for (int i = 0; i < Planificador.NOMBRES.length; i++) tabs.addTab(Planificador.NOMBRES[i], pestana(Planificador.ejecutar(i, ps, q, menor, lifo), i == 0));
        if (avisar) tabs.setSelectedIndex(0);
    }
    static List<int[]> segmentos(Proceso[] r) { List<int[]> s = new ArrayList<>(); for (Proceso p : r) for (int[] t : p.tramos) s.add(new int[]{p.orden, t[0], t[1]}); return s; }
    static String[] nombres(Proceso[] r) { String[] n = new String[r.length]; for (int i = 0; i < n.length; i++) n[i] = r[i].nombre(); return n; }
    static JPanel gantt(List<int[]> segs, String[] nombres) {
        JPanel pa = new JPanel(null); pa.setBackground(Color.WHITE); int fin = 0;
        for (int[] s : segs) {
            JLabel b = new JLabel(nombres[s[0]], SwingConstants.CENTER); b.setOpaque(true); b.setBackground(PALETA[s[0] % PALETA.length]); b.setBorder(BorderFactory.createLineBorder(Color.BLACK)); b.setBounds(X + s[1] * U, Y, (s[2] - s[1]) * U, H); pa.add(b);
            for (int t : new int[]{s[1], s[2]}) { JLabel m = new JLabel("" + t, SwingConstants.CENTER); m.setBounds(X + t * U - 15, Y + H + 3, 30, 16); pa.add(m); }
            fin = Math.max(fin, s[2]);
        }
        pa.setPreferredSize(new Dimension(2 * X + fin * U + 10, Y + H + 30)); return pa;
    }
    static JPanel pestanaTriaje(Proceso[] r) {
        JPanel pa = new JPanel(new BorderLayout(0, 6)); pa.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        JScrollPane g = new JScrollPane(gantt(segmentos(r), nombres(r)), ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED); g.setBorder(BorderFactory.createTitledBorder("Diagrama de Gantt")); g.setPreferredSize(new Dimension(300, 120));
        DefaultTableModel mo = new DefaultTableModel(new String[]{"Proceso", "Llegada", "Duracion", "E/S", "Color", "Usuario", "Estado", "Deuda", "Prioridad", "Inicio", "Fin", "Espera"}, 0); Metricas m = new Metricas(r);
        for (Proceso p : r) mo.addRow(new Object[]{p.nombre(), p.llegada, p.duracion, p.es, p.color, p.usuario, p.denegado ? "Denegado" : Proceso.ESTADOS[p.estado], 0, "", p.inicio < 0 ? "" : p.inicio, p.fin < 0 ? "" : p.fin, p.denegado ? "" : p.espera});
        JTable t = new JTable(mo); t.setRowHeight(20); t.setDefaultEditor(Object.class, null); t.getColumnModel().getColumn(4).setCellRenderer(RENDER_COLOR);
        JScrollPane sp = new JScrollPane(t); sp.setBorder(BorderFactory.createTitledBorder("Estado de los procesos"));
        JLabel prom = new JLabel(String.format("  Throughput = %.3f proc/u    Espera prom. = %.2f    Turnaround prom. = %.2f    Espera max. = %.0f    CPU ociosa = %.1f%%", m.throughput, m.esperaProm, m.turnaroundProm, m.esperaMax, m.ociosa));
        pa.add(g, BorderLayout.NORTH); pa.add(sp, BorderLayout.CENTER); pa.add(prom, BorderLayout.SOUTH); return pa;
    }
    static JPanel pestana(Proceso[] r, boolean triaje) {
        if (triaje) return pestanaTriaje(r);
        JPanel pa = new JPanel(new BorderLayout(0, 8)); pa.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        JScrollPane g = new JScrollPane(gantt(segmentos(r), nombres(r)), ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED); g.setBorder(BorderFactory.createTitledBorder("Diagrama de Gantt")); g.setPreferredSize(new Dimension(300, 125));
        DefaultTableModel mo = new DefaultTableModel(new String[]{"Proceso", "Llegada", "Rafaga", "Primer inicio", "Fin", "Espera", "Retorno", "Respuesta"}, 0); Metricas m = new Metricas(r);
        for (Proceso p : r) mo.addRow(new Object[]{p.nombre(), p.llegada, p.duracion, p.inicio, p.fin, p.espera, p.fin, p.respuesta()});
        mo.addRow(new Object[]{"Promedio", "", "", "", "", String.format("%.2f", m.esperaProm), String.format("%.2f", m.retornoProm), String.format("%.2f", m.respuestaProm)});
        JTable t = new JTable(mo); t.setRowHeight(24); t.setDefaultEditor(Object.class, null);
        JLabel prom = new JLabel(String.format("  TPE = %.2f    TPR = %.2f    Respuesta = %.2f    Turnaround = %.2f    Throughput = %.3f    CPU ociosa = %.1f%%", m.esperaProm, m.retornoProm, m.respuestaProm, m.turnaroundProm, m.throughput, m.ociosa));
        pa.add(g, BorderLayout.NORTH); pa.add(new JScrollPane(t), BorderLayout.CENTER); pa.add(prom, BorderLayout.SOUTH); return pa;
    }
    String siguienteNombre() {
        int k = 0;
        while (true) {
            String c = k < 26 ? String.valueOf((char) ('A' + k)) : "P" + (k + 1); boolean usado = false;
            for (int r = 0; r < modelo.getRowCount(); r++) if (c.equals(String.valueOf(modelo.getValueAt(r, 0)).trim())) { usado = true; break; }
            if (!usado) return c; k++;
        }
    }
    void agregarFila() { if (tabla.isEditing()) tabla.getCellEditor().stopCellEditing(); modelo.addRow(new Object[]{siguienteNombre(), 0, 1, 1, "Verde", 0, "usuario"}); int u = modelo.getRowCount() - 1; tabla.setRowSelectionInterval(u, u); tabla.scrollRectToVisible(tabla.getCellRect(u, 0, true)); }
    void eliminarFilas() {
        if (tabla.isEditing()) tabla.getCellEditor().stopCellEditing(); int[] filas = tabla.getSelectedRows();
        if (filas.length == 0) { JOptionPane.showMessageDialog(this, "Selecciona la fila que quieres eliminar"); return; }
        for (int i = filas.length - 1; i >= 0; i--) modelo.removeRow(filas[i]);
    }
    int entero(int fila, int columna) { return Integer.parseInt(String.valueOf(modelo.getValueAt(fila, columna)).trim()); }
    void error(int fila, String mensaje) { tabla.setRowSelectionInterval(fila, fila); JOptionPane.showMessageDialog(this, "Fila " + (fila + 1) + ": " + mensaje, "Dato invalido", JOptionPane.WARNING_MESSAGE); }
    public static void main(String[] args) {
        Planificador.cargar(args.length > 0 ? args[0] : "triaje.properties");
        SwingUtilities.invokeLater(() -> new Planificacion().setVisible(true));
    }
}