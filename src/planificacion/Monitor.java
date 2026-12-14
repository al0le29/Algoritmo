package planificacion;
import java.awt.*;
import java.util.Arrays;
import java.util.function.Supplier;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import metricas.Metricas;
import modelo.Proceso;
import planificador.Motor;
import planificador.Planificador;
import seguridad.Seguridad;
public class Monitor extends JPanel {
    final Supplier<Proceso[]> fuente; final Seguridad seguridad = new Seguridad(); final AtomicBoolean pendiente = new AtomicBoolean(false);
    final DefaultTableModel cola = new DefaultTableModel(new String[]{"Orden", "Proceso", "Color", "Deuda", "Prioridad", "Estado"}, 0);
    final DefaultTableModel estados = new DefaultTableModel(new String[]{"Proceso", "Llegada", "Duracion", "E/S", "Color", "Usuario", "Estado", "Deuda", "Prioridad", "Inicio", "Fin", "Espera"}, 0);
    final JTable tablaCola = new JTable(cola), tablaEstados = new JTable(estados);
    final JScrollPane spGantt = new JScrollPane(null, ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
    final JTextArea log = new JTextArea(); final JLabel estado = new JLabel(" "), enEjecucion = new JLabel("En ejecucion: -");
    final JSpinner velocidad = new JSpinner(new SpinnerNumberModel(Math.max(50, Math.min(5000, Planificador.entero("ms.por.unidad", 500))), 50, 5000, 50));
    final JButton vivo = new JButton("Simular en vivo"), matriz = new JButton("Matriz de acceso"), cifrar = new JButton("Cifrar bitacora");
    Motor motor;
    public Monitor(Supplier<Proceso[]> fuente) {
        super(new BorderLayout(0, 6)); this.fuente = fuente; setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        tablaCola.setRowHeight(20); tablaEstados.setRowHeight(20); tablaCola.setDefaultEditor(Object.class, null); tablaEstados.setDefaultEditor(Object.class, null);
        tablaCola.getColumnModel().getColumn(2).setCellRenderer(Planificacion.RENDER_COLOR); tablaEstados.getColumnModel().getColumn(4).setCellRenderer(Planificacion.RENDER_COLOR);
        vivo.addActionListener(e -> vivo()); matriz.addActionListener(e -> matriz()); cifrar.addActionListener(e -> cifrar());
        JPanel controles = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2)); controles.add(new JLabel("Velocidad:")); controles.add(velocidad); controles.add(vivo); controles.add(matriz); controles.add(cifrar);
        spGantt.setBorder(BorderFactory.createTitledBorder("Diagrama de Gantt en vivo")); spGantt.setPreferredSize(new Dimension(300, 120));
        JScrollPane spCola = new JScrollPane(tablaCola); spCola.setBorder(BorderFactory.createTitledBorder("Cola de listos"));
        JPanel arriba = new JPanel(new BorderLayout()); arriba.add(spGantt, BorderLayout.NORTH); arriba.add(spCola, BorderLayout.CENTER); arriba.add(enEjecucion, BorderLayout.SOUTH);
        JScrollPane spEstados = new JScrollPane(tablaEstados); spEstados.setBorder(BorderFactory.createTitledBorder("Estado de los procesos"));
        JPanel centro = new JPanel(new GridLayout(2, 1, 0, 6)); centro.add(arriba); centro.add(spEstados);
        log.setEditable(false); log.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JScrollPane spLog = new JScrollPane(log); spLog.setBorder(BorderFactory.createTitledBorder("Transiciones de estado y decisiones del planificador")); spLog.setPreferredSize(new Dimension(300, 150));
        JPanel abajo = new JPanel(new BorderLayout()); abajo.add(spLog, BorderLayout.CENTER); abajo.add(estado, BorderLayout.SOUTH);
        add(controles, BorderLayout.NORTH); add(centro, BorderLayout.CENTER); add(abajo, BorderLayout.SOUTH);
    }
    void vivo() {
        if (motor != null) { motor.detener(); return; }
        Proceso[] ps = fuente.get(); if (ps == null) return;
        seguridad.limpiar(); log.setText(""); cola.setRowCount(0); estados.setRowCount(0);
        Motor m = new Motor(ps, (Integer) velocidad.getValue(), s -> SwingUtilities.invokeLater(() -> { log.append(seguridad.agregar(s) + "\n"); log.setCaretPosition(log.getDocument().getLength()); }),
            () -> { if (pendiente.compareAndSet(false, true)) SwingUtilities.invokeLater(() -> { pendiente.set(false); if (motor != null) mostrar(motor); }); }, seguridad);
        motor = m; botones(true); m.iniciar();
        new Thread(() -> { m.esperarFin(); SwingUtilities.invokeLater(() -> { motor = null; botones(false); mostrar(m); }); }, "Espera-fin").start();
    }
    void botones(boolean vivo) { this.vivo.setText(vivo ? "Detener" : "Simular en vivo"); velocidad.setEnabled(!vivo); matriz.setEnabled(!vivo); }
    void mostrar(Motor m) {
        cola.setRowCount(0); estados.setRowCount(0);
        for (Object[] f : m.cola()) cola.addRow(f);
        for (Object[] f : m.filas()) estados.addRow(f);
        spGantt.setViewportView(Planificacion.gantt(m.segmentos(), Planificacion.nombres(m.procesos())));
        JScrollBar b = spGantt.getHorizontalScrollBar(); SwingUtilities.invokeLater(() -> b.setValue(b.getMaximum()));
        enEjecucion.setText("  En ejecucion: " + m.cpu() + "    Reloj: t=" + m.reloj());
        if (m.terminado() && motor == null) { Metricas x = new Metricas(m.procesos()); estado.setText(String.format("  Throughput = %.3f proc/u    Espera prom. = %.2f    Turnaround prom. = %.2f    Espera max. = %.0f    CPU ociosa = %.1f%%", x.throughput, x.esperaProm, x.turnaroundProm, x.esperaMax, x.ociosa)); }
        else estado.setText("  Simulando con hebras: Planificador, Reloj, Auditor y una hebra por proceso");
    }
    void matriz() {
        JPanel g = new JPanel(new GridLayout(Seguridad.USUARIOS.length + 1, 3, 12, 4)); JCheckBox[][] cb = new JCheckBox[Seguridad.USUARIOS.length][2];
        g.add(new JLabel("Usuario")); g.add(new JLabel(Seguridad.DERECHOS[0])); g.add(new JLabel(Seguridad.DERECHOS[1]));
        for (int i = 0; i < Seguridad.USUARIOS.length; i++) { g.add(new JLabel(Seguridad.USUARIOS[i])); for (int j = 0; j < 2; j++) { cb[i][j] = new JCheckBox("", seguridad.permite(Seguridad.USUARIOS[i], Seguridad.DERECHOS[j])); g.add(cb[i][j]); } }
        if (JOptionPane.showConfirmDialog(this, g, "Matriz de acceso", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        for (int i = 0; i < Seguridad.USUARIOS.length; i++) for (int j = 0; j < 2; j++) { if (cb[i][j].isSelected()) seguridad.conceder(Seguridad.USUARIOS[i], Seguridad.DERECHOS[j]); else seguridad.revocar(Seguridad.USUARIOS[i], Seguridad.DERECHOS[j]); }
    }
    static final String CLAVE = "293725";
    void cifrar() {
        JPasswordField pw = new JPasswordField(16); String accion = seguridad.cifrada() ? "Descifrar" : "Cifrar";
        if (JOptionPane.showConfirmDialog(this, pw, accion + " bitacora: contrasena", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        char[] c = pw.getPassword();
        if (!new String(c).equals(CLAVE)) { JOptionPane.showMessageDialog(this, "Contrasena incorrecta", accion, JOptionPane.ERROR_MESSAGE); return; }
        if (c.length == 0) { JOptionPane.showMessageDialog(this, "La contrasena no puede estar vacia", accion, JOptionPane.ERROR_MESSAGE); return; }
        if (seguridad.cifrada()) { if (!seguridad.descifrar(c)) { JOptionPane.showMessageDialog(this, "Contrasena incorrecta", "Descifrar", JOptionPane.ERROR_MESSAGE); return; } } else seguridad.cifrar(c);
        Arrays.fill(c, ' '); log.setText(seguridad.texto() + "\n"); log.setCaretPosition(0); cifrar.setText(seguridad.cifrada() ? "Descifrar bitacora" : "Cifrar bitacora");
    }
}