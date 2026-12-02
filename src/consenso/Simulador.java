package consenso;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
java -cp out consenso.Simulador
 */
public class Simulador extends JPanel {
    static final String[] TIPOS = {"Camino", "Anillo", "Estrella", "Completo", "Cuadrícula", "Aleatorio"};
    static final double LIMITE_DIVERGENCIA = 1e6;

    private Grafo g;
    private double[][] pos;          // posiciones normalizadas [0,1]^2
    private int filasGrid, colsGrid;
    private double[][] L;
    private double[] x, xInicial;
    private double t, t0, acc;
    private double h = 0.1, hmax = Double.POSITIVE_INFINITY;
    private boolean divergio, enMarcha = true;
    private SolucionLaplace sol;
    private final List<double[]> hist = new ArrayList<>();   // cada fila: {t, x_0 ... x_{n-1}}
    private final Random rnd = new Random();
    private int nodoSel = -1;

    private final JComboBox<String> cbTipo = new JComboBox<>(TIPOS);
    private final JComboBox<String> cbModo = new JComboBox<>(new String[]{"Laplace (exacta)", "Euler (distribuido)"});
    private final JSlider slN = new JSlider(4, 40, 12);
    private final JSlider slH = new JSlider(5, 150, 50);
    private final JSlider slVel = new JSlider(1, 100, 25);
    private final JSlider slValor = new JSlider(0, 100, 100);
    private final JCheckBox chkValores = new JCheckBox("Mostrar valores en los nodos", true);
    private final JButton btnPlay = new JButton("Pausa");
    private final JLabel lblN = new JLabel(), lblH = new JLabel(), lblVel = new JLabel(), lblValor = new JLabel();
    private final JLabel[] info = new JLabel[8];

    private final PanelGrafo panelGrafo = new PanelGrafo();
    private final PanelSerie panelSerie = new PanelSerie();
    private final PanelPolos panelPolos = new PanelPolos();
    private final javax.swing.Timer timer;

    public Simulador() {
        setLayout(new BorderLayout());
        JScrollPane sp = new JScrollPane(crearControles(),
            ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.setPreferredSize(new Dimension(320, 100));
        sp.getVerticalScrollBar().setUnitIncrement(16);
        add(sp, BorderLayout.WEST);

        JPanel der = new JPanel(new GridLayout(2, 1, 0, 6));
        der.add(panelSerie);
        der.add(panelPolos);
        JPanel centro = new JPanel(new GridLayout(1, 2, 6, 0));
        centro.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        centro.add(panelGrafo);
        centro.add(der);
        add(centro, BorderLayout.CENTER);

        generarValores(12);
        construirGrafo();
        timer = new javax.swing.Timer(30, e -> tick());
        timer.start();
    }

    private JPanel crearControles() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        p.add(titulo("Red"));
        cbTipo.addActionListener(e -> construirGrafo());
        p.add(fila(new JLabel("Topología"), cbTipo));
        lblN.setText("Nodos: " + slN.getValue());
        slN.addChangeListener(e -> {
            lblN.setText("Nodos: " + slN.getValue());
            if (!slN.getValueIsAdjusting()) { generarValoresSiCambia(); construirGrafo(); }
        });
        p.add(lblN);
        p.add(slN);

        p.add(Box.createVerticalStrut(10));
        p.add(titulo("Método"));
        cbModo.addActionListener(e -> { recalcular(); });
        cbModo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        p.add(cbModo);
        slH.addChangeListener(e -> actualizarH());
        p.add(lblH);
        p.add(slH);

        p.add(Box.createVerticalStrut(10));
        p.add(titulo("Simulación"));
        slVel.addChangeListener(e -> lblVel.setText("Velocidad: " + slVel.getValue()));
        lblVel.setText("Velocidad: " + slVel.getValue());
        p.add(lblVel);
        p.add(slVel);
        slValor.addChangeListener(e -> lblValor.setText("Valor al hacer clic en nodo: " + slValor.getValue()));
        lblValor.setText("Valor al hacer clic en nodo: " + slValor.getValue());
        p.add(lblValor);
        p.add(slValor);
        chkValores.addActionListener(e -> panelGrafo.repaint());
        p.add(chkValores);

        JButton btnReiniciar = new JButton("Reiniciar");
        JButton btnNuevos = new JButton("Nuevos valores");
        btnPlay.addActionListener(e -> alternarMarcha());
        btnReiniciar.addActionListener(e -> reiniciar());
        btnNuevos.addActionListener(e -> { generarValores(g.n()); reiniciar(); });
        JPanel botones = new JPanel(new GridLayout(1, 2, 6, 0));
        botones.add(btnPlay); botones.add(btnReiniciar);
        botones.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        p.add(Box.createVerticalStrut(6));
        p.add(botones);
        p.add(Box.createVerticalStrut(4));
        btnNuevos.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        p.add(btnNuevos);

        p.add(Box.createVerticalStrut(10));
        p.add(titulo("Estado"));
        for (int i = 0; i < info.length; i++) {
            info[i] = new JLabel(" ");
            info[i].setAlignmentX(Component.LEFT_ALIGNMENT);
            p.add(info[i]);
        }

        p.add(Box.createVerticalStrut(10));
        JLabel ayuda = new JLabel("<html><div style='width:230px;color:#444'>"
            + "<b>Cómo usarlo</b><br>"
            + "• <b>Arrastra</b> un nodo para moverlo.<br>"
            + "• <b>Clic</b> en un nodo: le fija el valor del control y la red reacciona.<br>"
            + "• <b>Clic derecho</b> en dos nodos: agrega o quita la arista entre ellos.<br>"
            + "• En Euler, sube el paso por encima de 100% para ver la divergencia."
            + "</div></html>");
        ayuda.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(ayuda);
        p.add(Box.createVerticalGlue());

        for (Component c : p.getComponents())
            if (c instanceof JComponent) ((JComponent) c).setAlignmentX(Component.LEFT_ALIGNMENT);
        return p;
    }

    private static JLabel titulo(String s) {
        JLabel l = new JLabel(s);
        l.setFont(l.getFont().deriveFont(Font.BOLD, 14f));
        l.setBorder(BorderFactory.createEmptyBorder(0, 0, 4, 0));
        return l;
    }

    private static JPanel fila(Component a, Component b) {
        JPanel f = new JPanel(new BorderLayout(8, 0));
        f.add(a, BorderLayout.WEST);
        f.add(b, BorderLayout.CENTER);
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        return f;
    }

    private void generarValores(int n) {
        x = Experimentos.valoresIniciales(n, rnd.nextLong());
        xInicial = x.clone();
    }

    private void generarValoresSiCambia() {

        generarValores(slN.getValue());
    }

    private void construirGrafo() {
        String tipo = (String) cbTipo.getSelectedItem();
        int n = slN.getValue();
        switch (tipo) {
            case "Camino": g = Grafo.camino(n); break;
            case "Anillo": g = Grafo.anillo(n); break;
            case "Estrella": g = Grafo.estrella(n); break;
            case "Completo": g = Grafo.completo(n); break;
            case "Cuadrícula":
                filasGrid = Math.max(2, (int) Math.round(Math.sqrt(n)));
                colsGrid = (int) Math.ceil(n / (double) filasGrid);
                g = Grafo.cuadricula(filasGrid, colsGrid);
                break;
            default: g = Grafo.aleatorio(n, rnd.nextLong());
        }
        if (xInicial == null || xInicial.length != g.n()) generarValores(g.n());
        calcularLayout(tipo);
        nodoSel = -1;
        reiniciar();
    }

    private void calcularLayout(String tipo) {
        int n = g.n();
        pos = new double[n][2];
        for (int i = 0; i < n; i++) {
            double ang = 2 * Math.PI * i / n - Math.PI / 2;
            switch (tipo) {
                case "Camino":
                    pos[i][0] = i / (double) (n - 1);
                    pos[i][1] = 0.5 + 0.18 * Math.sin(i * 0.8);
                    break;
                case "Estrella":
                    if (i == 0) { pos[i][0] = 0.5; pos[i][1] = 0.5; }
                    else {
                        double a = 2 * Math.PI * (i - 1) / (n - 1) - Math.PI / 2;
                        pos[i][0] = 0.5 + 0.46 * Math.cos(a);
                        pos[i][1] = 0.5 + 0.46 * Math.sin(a);
                    }
                    break;
                case "Cuadrícula":
                    pos[i][0] = colsGrid == 1 ? 0.5 : (i % colsGrid) / (double) (colsGrid - 1);
                    pos[i][1] = filasGrid == 1 ? 0.5 : (i / colsGrid) / (double) (filasGrid - 1);
                    break;
                default:
                    pos[i][0] = 0.5 + 0.46 * Math.cos(ang);
                    pos[i][1] = 0.5 + 0.46 * Math.sin(ang);
            }
        }
    }

    /** Vuelve a los valores iniciales y al tiempo 0. */
    private void reiniciar() {
        x = xInicial.clone();
        t = 0; t0 = 0; acc = 0;
        divergio = false;
        hist.clear();
        recalcular();
        anotar();
        enMarcha = true;
        btnPlay.setText("Pausa");
        if (timer != null) timer.start();
        refrescar();
    }

    private void recalcular() {
        L = g.laplaciano();
        sol = new SolucionLaplace(g, x.clone());
        t0 = t;
        acc = 0;
        actualizarH();
        refrescar();
    }

    private void actualizarH() {
        if (sol == null) return;
        double lmax = sol.lambdaMax();
        hmax = lmax > 1e-9 ? 2.0 / lmax : Double.POSITIVE_INFINITY;
        double f = slH.getValue() / 100.0;
        h = Double.isInfinite(hmax) ? 0.1 : f * hmax;
        lblH.setText(String.format(Locale.US, "Paso h = %.4f  (%d%% del límite)", h, slH.getValue()));
        refrescar();
    }

    private boolean esEuler() { return cbModo.getSelectedIndex() == 1; }

    private void alternarMarcha() {
        if (divergio) { reiniciar(); return; }
        enMarcha = !enMarcha;
        btnPlay.setText(enMarcha ? "Pausa" : "Continuar");
        if (enMarcha) timer.start(); else timer.stop();
    }

    private void anotar() {
        double[] e = new double[x.length + 1];
        e[0] = t;
        System.arraycopy(x, 0, e, 1, x.length);
        hist.add(e);
        if (hist.size() > 20000) {
            List<double[]> nueva = new ArrayList<>();
            for (int i = 0; i < hist.size(); i += 2) nueva.add(hist.get(i));
            hist.clear();
            hist.addAll(nueva);
        }
    }

    /** Un cuadro de animación. */
    void tick() {
        if (!enMarcha || divergio) return;
        double dt = slVel.getValue() * 0.01;
        boolean avanzo = false;
        if (!esEuler()) {
            t += dt;
            x = sol.x(t - t0);
            avanzo = true;
        } else {
            acc += dt;
            int pasos = 0;
            while (acc >= h && pasos < 500) {
                x = Euler.paso(L, x, h);
                t += h;
                acc -= h;
                pasos++;
                if (hayDivergencia()) break;
            }
            if (acc > 50 * h) acc = 0;
            avanzo = pasos > 0;
        }
        if (hayDivergencia()) {
            divergio = true;
            enMarcha = false;
            btnPlay.setText("Reiniciar");
            timer.stop();
        } else if (avanzo) {
            anotar();
        }
        refrescar();
    }

    private boolean hayDivergencia() {
        for (double v : x) if (Double.isNaN(v) || Math.abs(v) > LIMITE_DIVERGENCIA) return true;
        return false;
    }

    private void fijarValor(int i, double v) {
        if (divergio) return;
        x[i] = v;
        recalcular();
        anotar();
    }

    private void alternarArista(int i, int j) {
        g.alternarArista(i, j);
        recalcular();
    }

    private void refrescar() {
        if (sol == null || info[0] == null) return;
        int n = g.n();
        double l2 = sol.lambda2(), lmax = sol.lambdaMax();
        int comp = sol.numComponentes();
        double dis = divergio ? Double.NaN : Lineal.distancia(x, sol.xInfinito());

        info[0].setText(String.format(Locale.US, "Nodos: %d  Aristas: %d  Comp.: %d", n, g.numAristas(), comp));
        info[1].setText(Double.isNaN(l2) ? "\u03BB\u2082 = 0 (sin aristas)" :
            String.format(Locale.US, "\u03BB\u2082 (Fiedler) = %.4f", l2));
        info[2].setText(String.format(Locale.US, "\u03BBmax = %.3f   h_max = %s", lmax,
            Double.isInfinite(hmax) ? "\u221E" : String.format(Locale.US, "%.4f", hmax)));
        info[3].setText(String.format(Locale.US, "Tiempo t = %.2f", t));
        info[4].setText(divergio ? "Promedio = \u2014" : String.format(Locale.US, "Promedio de los valores = %.4f", Lineal.media(x)));
        info[5].setText(divergio ? "Desacuerdo = \u2014" : String.format(Locale.US, "Desacuerdo \u2016x \u2212 x\u221E\u2016 = %.4g", dis));
        if (esEuler() && !divergio) {
            info[6].setText(String.format(Locale.US, "Error Euler vs Laplace = %.4g", Lineal.maxAbsDif(x, sol.x(t - t0))));
        } else {
            info[6].setText(" ");
        }
        if (divergio) {
            info[7].setText("\u00A1DIVERGI\u00D3! (h > 2/\u03BBmax)");
            info[7].setForeground(new Color(190, 20, 20));
        } else if (esEuler()) {
            boolean ok = h < hmax;
            info[7].setText(ok ? "ESTABLE: h < 2/\u03BBmax" : "INESTABLE: h \u2265 2/\u03BBmax");
            info[7].setForeground(ok ? new Color(20, 130, 40) : new Color(190, 20, 20));
        } else {
            info[7].setText("Solución exacta (siempre estable)");
            info[7].setForeground(new Color(20, 130, 40));
        }
        panelGrafo.repaint();
        panelSerie.repaint();
        panelPolos.repaint();
    }

    // =====================================================================
    //  Utilidades de dibujo
    // =====================================================================
    static Color colorValor(double v) {
        if (Double.isNaN(v)) return Color.GRAY;
        double u = Math.max(0, Math.min(1, v / 100.0));
        return Color.getHSBColor((float) ((1 - u) * 0.66), 0.75f, 0.95f);
    }

    static Color colorNodo(int i, int n) {
        return Color.getHSBColor((float) i / Math.max(1, n), 0.85f, 0.75f);
    }

    private static String etq(double v) {
        if (v == Math.rint(v) && Math.abs(v) < 1e6) return String.valueOf((long) v);
        if (Math.abs(v) >= 1e4 || Math.abs(v) < 1e-2) return String.format(Locale.US, "%.1e", v);
        return String.format(Locale.US, "%.2f", v);
    }

    private static double[] ticks(double lo, double hi) {
        double raw = (hi - lo) / 5;
        if (raw <= 0) return new double[]{lo};
        double mag = Math.pow(10, Math.floor(Math.log10(raw)));
        double r = raw / mag;
        double step = (r < 1.5 ? 1 : r < 3 ? 2 : r < 7 ? 5 : 10) * mag;
        List<Double> l = new ArrayList<>();
        for (double v = Math.ceil(lo / step) * step; v <= hi + 1e-9 * step; v += step) l.add(Math.abs(v) < 1e-12 * step ? 0 : v);
        double[] a = new double[l.size()];
        for (int i = 0; i < a.length; i++) a[i] = l.get(i);
        return a;
    }

    private static Graphics2D preparar(Graphics g0) {
        Graphics2D g = (Graphics2D) g0;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g;
    }

    // =====================================================================
    //  Panel del grafo (interactivo)
    // =====================================================================
    private class PanelGrafo extends JPanel {
        private int arrastrando = -1;
        private Point inicio;
        private boolean movio;

        PanelGrafo() {
            setBackground(new Color(250, 250, 253));
            setBorder(BorderFactory.createLineBorder(new Color(190, 190, 200)));
            MouseAdapter ma = new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) {
                    int i = nodoEn(e.getPoint());
                    if (SwingUtilities.isRightMouseButton(e)) {
                        if (i < 0) nodoSel = -1;
                        else if (nodoSel < 0) nodoSel = i;
                        else if (nodoSel == i) nodoSel = -1;
                        else { alternarArista(nodoSel, i); nodoSel = -1; }
                        repaint();
                    } else {
                        arrastrando = i;
                        inicio = e.getPoint();
                        movio = false;
                    }
                }
                @Override public void mouseDragged(MouseEvent e) {
                    if (arrastrando < 0) return;
                    if (inicio.distance(e.getPoint()) > 4) movio = true;
                    if (movio) {
                        int m = margen();
                        pos[arrastrando][0] = Math.max(0, Math.min(1, (e.getX() - m) / (double) (getWidth() - 2 * m)));
                        pos[arrastrando][1] = Math.max(0, Math.min(1, (e.getY() - m) / (double) (getHeight() - 2 * m)));
                        repaint();
                    }
                }
                @Override public void mouseReleased(MouseEvent e) {
                    if (arrastrando >= 0 && !movio && !SwingUtilities.isRightMouseButton(e))
                        fijarValor(arrastrando, slValor.getValue());
                    arrastrando = -1;
                }
            };
            addMouseListener(ma);
            addMouseMotionListener(ma);
        }

        private int margen() { return 45; }

        private int radio() {
            int n = g.n();
            return n <= 15 ? 20 : n <= 28 ? 15 : 11;
        }

        private Point2D.Double px(int i) {
            int m = margen();
            return new Point2D.Double(m + pos[i][0] * (getWidth() - 2 * m), m + pos[i][1] * (getHeight() - 2 * m));
        }

        private int nodoEn(Point p) {
            int r = radio();
            for (int i = g.n() - 1; i >= 0; i--) if (px(i).distance(p) <= r + 3) return i;
            return -1;
        }

        @Override protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            if (g == null || x == null || pos == null || pos.length != g.n()) return;
            Graphics2D g2 = preparar(g0);
            int n = g.n(), r = radio();
            double[][] A = g.adyacencia();

            g2.setColor(new Color(150, 150, 160));
            g2.setStroke(new BasicStroke(1.6f));
            for (int i = 0; i < n; i++)
                for (int j = i + 1; j < n; j++)
                    if (A[i][j] != 0) {
                        Point2D.Double a = px(i), b = px(j);
                        g2.drawLine((int) a.x, (int) a.y, (int) b.x, (int) b.y);
                    }

            g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, r >= 15 ? 12 : 10));
            FontMetrics fm = g2.getFontMetrics();
            for (int i = 0; i < n; i++) {
                Point2D.Double c = px(i);
                int cx = (int) c.x, cy = (int) c.y;
                g2.setColor(colorValor(x[i]));
                g2.fillOval(cx - r, cy - r, 2 * r, 2 * r);
                g2.setStroke(new BasicStroke(3f));
                g2.setColor(colorNodo(i, n));
                g2.drawOval(cx - r, cy - r, 2 * r, 2 * r);
                if (i == nodoSel) {
                    g2.setColor(Color.BLACK);
                    g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f, new float[]{4, 3}, 0));
                    g2.drawOval(cx - r - 5, cy - r - 5, 2 * r + 10, 2 * r + 10);
                }
                if (chkValores.isSelected() && r >= 11) {
                    String s = Double.isNaN(x[i]) ? "?" : String.valueOf(Math.round(x[i]));
                    g2.setColor(Color.BLACK);
                    g2.drawString(s, cx - fm.stringWidth(s) / 2, cy + fm.getAscent() / 2 - 1);
                }
            }

            g2.setStroke(new BasicStroke(1f));
            g2.setColor(Color.DARK_GRAY);
            g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
            g2.drawString("Red: " + g.nombre() + " (n = " + n + ")", 12, 20);

            // barra de color 0 - 100
            int bx = 12, by = getHeight() - 26, bw = 160;
            for (int k = 0; k < bw; k++) {
                g2.setColor(colorValor(100.0 * k / (bw - 1)));
                g2.fillRect(bx + k, by, 1, 10);
            }
            g2.setColor(Color.DARK_GRAY);
            g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
            g2.drawString("0", bx, by + 24);
            g2.drawString("valor", bx + bw / 2 - 10, by + 24);
            g2.drawString("100", bx + bw - 20, by + 24);
        }
    }

    // =====================================================================
    //  Gráfica x_i(t) en vivo
    // =====================================================================
    private class PanelSerie extends JPanel {
        PanelSerie() {
            setBackground(Color.WHITE);
            setBorder(BorderFactory.createLineBorder(new Color(190, 190, 200)));
        }

        @Override protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g2 = preparar(g0);
            int W = getWidth(), H = getHeight(), ml = 52, mr = 14, mt = 30, mb = 32;
            g2.setColor(Color.DARK_GRAY);
            g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
            g2.drawString("Evolución de cada nodo  x\u1D62(t)   (línea punteada = promedio)", 10, 20);
            if (hist.size() < 1 || x == null) return;

            int stride = Math.max(1, hist.size() / 800);
            double tmin = hist.get(0)[0], tmax = hist.get(hist.size() - 1)[0];
            if (tmax - tmin < 1e-9) tmax = tmin + 1;
            double ymin = 0, ymax = 100;
            for (int k = 0; k < hist.size(); k += stride) {
                double[] e = hist.get(k);
                for (int i = 1; i < e.length; i++) {
                    if (Double.isNaN(e[i]) || Double.isInfinite(e[i])) continue;
                    ymin = Math.min(ymin, e[i]);
                    ymax = Math.max(ymax, e[i]);
                }
            }
            double padY = (ymax - ymin) * 0.05;
            ymin -= padY; ymax += padY;
            double sx = (W - ml - mr) / (tmax - tmin), sy = (H - mt - mb) / (ymax - ymin);

            g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
            FontMetrics fm = g2.getFontMetrics();
            for (double v : ticks(ymin, ymax)) {
                int Y = (int) (H - mb - (v - ymin) * sy);
                g2.setColor(new Color(228, 228, 228));
                g2.drawLine(ml, Y, W - mr, Y);
                g2.setColor(Color.DARK_GRAY);
                String s = etq(v);
                g2.drawString(s, ml - 6 - fm.stringWidth(s), Y + 4);
            }
            for (double v : ticks(tmin, tmax)) {
                int X = (int) (ml + (v - tmin) * sx);
                g2.setColor(new Color(228, 228, 228));
                g2.drawLine(X, mt, X, H - mb);
                g2.setColor(Color.DARK_GRAY);
                String s = etq(v);
                g2.drawString(s, X - fm.stringWidth(s) / 2, H - mb + 15);
            }
            g2.setColor(Color.DARK_GRAY);
            g2.drawString("tiempo t", ml + (W - ml - mr) / 2 - 20, H - 6);
            g2.drawRect(ml, mt, W - ml - mr, H - mt - mb);

            Shape clip = g2.getClip();
            g2.setClip(ml, mt, W - ml - mr, H - mt - mb);
            int n = x.length;
            g2.setStroke(new BasicStroke(1.8f));
            for (int i = 0; i < n; i++) {
                Path2D.Double path = new Path2D.Double();
                boolean pen = false;
                for (int k = 0; k <= hist.size() - 1; k += stride) {
                    double[] e = hist.get(k);
                    if (e.length <= i + 1) break;
                    double X = ml + (e[0] - tmin) * sx, Y = H - mb - (e[i + 1] - ymin) * sy;
                    if (!pen) { path.moveTo(X, Y); pen = true; } else path.lineTo(X, Y);
                }
                if (pen) { g2.setColor(colorNodo(i, n)); g2.draw(path); }
            }
            g2.setColor(Color.BLACK);
            g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f, new float[]{6, 5}, 0));
            Path2D.Double pm = new Path2D.Double();
            boolean pen = false;
            for (int k = 0; k < hist.size(); k += stride) {
                double[] e = hist.get(k);
                double s = 0;
                for (int i = 1; i < e.length; i++) s += e[i];
                s /= (e.length - 1);
                double X = ml + (e[0] - tmin) * sx, Y = H - mb - (s - ymin) * sy;
                if (!pen) { pm.moveTo(X, Y); pen = true; } else pm.lineTo(X, Y);
            }
            g2.draw(pm);
            g2.setClip(clip);
        }
    }

    private class PanelPolos extends JPanel {
        PanelPolos() {
            setBackground(Color.WHITE);
            setBorder(BorderFactory.createLineBorder(new Color(190, 190, 200)));
        }

        @Override protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            if (sol == null) return;
            Graphics2D g2 = preparar(g0);
            int W = getWidth(), H = getHeight(), ml = 34, mr = 34;
            g2.setColor(Color.DARK_GRAY);
            g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
            g2.drawString("Plano s: polos de X(s) = (sI + L)\u207B\u00B9 x\u2080   en  s = \u2212\u03BB\u2096", 10, 20);

            double[] pol = sol.polos();
            double lmax = sol.lambdaMax();
            double span = lmax > 1e-9 ? lmax : 1;
            double smin = -span * 1.1, smax = span * 0.12;
            double sx = (W - ml - mr) / (smax - smin);
            int yAxis = (int) (H * 0.50);

            g2.setStroke(new BasicStroke(1.5f));
            g2.setColor(Color.GRAY);
            g2.drawLine(ml, yAxis, W - mr, yAxis);
            int x0 = (int) (ml + (0 - smin) * sx);
            g2.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f, new float[]{4, 4}, 0));
            g2.drawLine(x0, 34, x0, H - 62);
            g2.setStroke(new BasicStroke(1f));
            g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
            g2.drawString("Im", x0 + 4, 46);
            g2.drawString("Re(s)", W - mr - 10, yAxis + 16);
            FontMetrics fm = g2.getFontMetrics();
            for (double v : ticks(smin, 0)) {
                int X = (int) (ml + (v - smin) * sx);
                g2.drawLine(X, yAxis - 3, X, yAxis + 3);
                String s = etq(v);
                g2.drawString(s, X - fm.stringWidth(s) / 2, yAxis + 16);
            }

            double l2 = sol.lambda2();
            boolean[] usado = new boolean[pol.length];
            for (int k = 0; k < pol.length; k++) {
                if (usado[k]) continue;
                int mult = 1;
                for (int j = k + 1; j < pol.length; j++)
                    if (Math.abs(pol[j] - pol[k]) < 1e-6) { usado[j] = true; mult++; }
                double s = pol[k];
                int X = (int) (ml + (s - smin) * sx);
                boolean cero = Math.abs(s) < SolucionLaplace.TOL_CERO;
                boolean dom = !Double.isNaN(l2) && Math.abs(-s - l2) < 1e-6;
                Color c = cero ? new Color(210, 30, 30) : dom ? new Color(20, 150, 50) : new Color(40, 90, 200);
                g2.setColor(c);
                g2.setStroke(new BasicStroke(2.6f));
                int a = 7;
                g2.drawLine(X - a, yAxis - a, X + a, yAxis + a);
                g2.drawLine(X - a, yAxis + a, X + a, yAxis - a);
                g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
                String lab = cero ? "s = 0 (consenso)" : dom ? "\u2212\u03BB\u2082" : "";
                if (mult > 1) lab += (lab.isEmpty() ? "" : " ") + "(\u00D7" + mult + ")";
                if (!lab.isEmpty()) {
                    FontMetrics f2 = g2.getFontMetrics();
                    int tx = X - f2.stringWidth(lab) / 2;
                    tx = Math.max(4, Math.min(W - 4 - f2.stringWidth(lab), tx));
                    g2.drawString(lab, tx, dom ? yAxis + 34 : yAxis - 14);
                }
            }

            g2.setStroke(new BasicStroke(1f));
            g2.setColor(new Color(40, 40, 40));
            g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
            int ty = H - 44;
            if (!Double.isNaN(l2)) {
                g2.drawString(String.format(Locale.US, "Polo dominante: s = \u2212\u03BB\u2082 = %.4f  \u2192  decae como e^(\u2212\u03BB\u2082 t)", -l2), 12, ty);
                g2.drawString(String.format(Locale.US, "Tiempo característico 1/\u03BB\u2082 = %.2f   |   tiempo para 0.1%%: \u2248 %.2f",
                    1 / l2, sol.tiempoConvergencia(1e-3)), 12, ty + 16);
            } else {
                g2.drawString("Sin aristas: todos los polos están en s = 0 (nada se propaga).", 12, ty);
            }
            if (esEuler() && !Double.isInfinite(hmax))
                g2.drawString(String.format(Locale.US, "Euler: |1 \u2212 h\u03BB| < 1 para todo \u03BB  \u21D4  h < 2/\u03BBmax = %.4f", hmax), 12, ty + 32);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignorada) { }
            JFrame f = new JFrame("Consenso en redes con la transformada de Laplace");
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            f.setContentPane(new Simulador());
            f.setSize(1340, 800);
            f.setMinimumSize(new Dimension(1000, 640));
            f.setLocationRelativeTo(null);
            f.setVisible(true);
        });
    }
}
