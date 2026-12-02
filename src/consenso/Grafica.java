package consenso;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;

public class Grafica {

    public static class Serie {
        final String nombre;
        final double[] x, y;
        Color color;
        boolean punteada, marcadores;

        public Serie(String nombre, double[] x, double[] y) { this.nombre = nombre; this.x = x; this.y = y; }
        public Serie color(Color c) { this.color = c; return this; }
        public Serie punteada() { this.punteada = true; return this; }
        public Serie marcadores() { this.marcadores = true; return this; }
    }

    private static final Color[] PALETA = {
        new Color(31, 119, 180), new Color(255, 127, 14), new Color(44, 160, 44), new Color(214, 39, 40),
        new Color(148, 103, 189), new Color(140, 86, 75), new Color(227, 119, 194), new Color(127, 127, 127),
        new Color(188, 189, 34), new Color(23, 190, 207)
    };

    private final String titulo, ejeX, ejeY;
    private boolean logX, logY;
    private final List<Serie> series = new ArrayList<>();

    public Grafica(String titulo, String ejeX, String ejeY) { this.titulo = titulo; this.ejeX = ejeX; this.ejeY = ejeY; }
    public Grafica logX() { logX = true; return this; }
    public Grafica logY() { logY = true; return this; }
    public Grafica agregar(Serie s) { series.add(s); return this; }

    private static boolean ok(double v, boolean log) {
        return !Double.isNaN(v) && !Double.isInfinite(v) && (!log || v > 0);
    }

    private static double tf(double v, boolean log) { return log ? Math.log10(v) : v; }

    private static String fmt(double v) {
        if (v == 0) return "0";
        double a = Math.abs(v);
        if (a < 1e-3 || a >= 1e5) return String.format(java.util.Locale.US, "%.1e", v);
        return new DecimalFormat("0.####", java.text.DecimalFormatSymbols.getInstance(java.util.Locale.US)).format(v);
    }

    private static void ticks(double lo, double hi, boolean log, List<Double> pos, List<String> lab) {
        if (log) {
            for (int e = (int) Math.ceil(lo - 1e-9); e <= (int) Math.floor(hi + 1e-9); e++) {
                pos.add((double) e);
                lab.add("1e" + e);
            }
        } else {
            double raw = (hi - lo) / 6;
            double mag = Math.pow(10, Math.floor(Math.log10(raw)));
            double r = raw / mag;
            double step = (r < 1.5 ? 1 : r < 3 ? 2 : r < 7 ? 5 : 10) * mag;
            for (double v = Math.ceil(lo / step) * step; v <= hi + 1e-9 * step; v += step) {
                double vv = Math.abs(v) < 1e-12 * step ? 0 : v;
                pos.add(vv);
                lab.add(fmt(vv));
            }
        }
    }

    public void guardar(String ruta) throws IOException {
        final int W = 960, H = 600, ml = 90, mr = 30, mt = 55, mb = 65;
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, W, H);

        double xmin = Double.POSITIVE_INFINITY, xmax = Double.NEGATIVE_INFINITY;
        double ymin = Double.POSITIVE_INFINITY, ymax = Double.NEGATIVE_INFINITY;
        for (Serie s : series)
            for (int i = 0; i < s.x.length; i++) {
                if (!ok(s.x[i], logX) || !ok(s.y[i], logY)) continue;
                double a = tf(s.x[i], logX), b = tf(s.y[i], logY);
                xmin = Math.min(xmin, a); xmax = Math.max(xmax, a);
                ymin = Math.min(ymin, b); ymax = Math.max(ymax, b);
            }
        if (xmin > xmax) throw new IllegalStateException("Sin datos para graficar: " + titulo);
        if (logX) { xmin = Math.floor(xmin); xmax = Math.ceil(xmax); }
        if (logY) { ymin = Math.floor(ymin); ymax = Math.ceil(ymax); }
        if (xmax - xmin < 1e-12) { xmin -= 1; xmax += 1; }
        if (ymax - ymin < 1e-12) { ymin -= 1; ymax += 1; }
        if (!logY) { double p = (ymax - ymin) * 0.05; ymin -= p; ymax += p; }

        final double sx = (W - ml - mr) / (xmax - xmin), sy = (H - mt - mb) / (ymax - ymin);
        final double fxmin = xmin, fymin = ymin;

        // Rejilla y marcas
        List<Double> px = new ArrayList<>(), py = new ArrayList<>();
        List<String> lx = new ArrayList<>(), ly = new ArrayList<>();
        ticks(xmin, xmax, logX, px, lx);
        ticks(ymin, ymax, logY, py, ly);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        FontMetrics fm = g.getFontMetrics();
        for (int i = 0; i < px.size(); i++) {
            int X = (int) Math.round(ml + (px.get(i) - fxmin) * sx);
            g.setColor(new Color(225, 225, 225));
            g.drawLine(X, mt, X, H - mb);
            g.setColor(Color.DARK_GRAY);
            g.drawString(lx.get(i), X - fm.stringWidth(lx.get(i)) / 2, H - mb + 18);
        }
        for (int i = 0; i < py.size(); i++) {
            int Y = (int) Math.round(H - mb - (py.get(i) - fymin) * sy);
            g.setColor(new Color(225, 225, 225));
            g.drawLine(ml, Y, W - mr, Y);
            g.setColor(Color.DARK_GRAY);
            g.drawString(ly.get(i), ml - 8 - fm.stringWidth(ly.get(i)), Y + 4);
        }
        g.setColor(Color.BLACK);
        g.drawRect(ml, mt, W - ml - mr, H - mt - mb);

        // Series
        g.setClip(ml, mt, W - ml - mr, H - mt - mb);
        for (int si = 0; si < series.size(); si++) {
            Serie s = series.get(si);
            Color c = s.color != null ? s.color : PALETA[si % PALETA.length];
            g.setColor(c);
            g.setStroke(s.punteada
                ? new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f, new float[]{8, 6}, 0)
                : new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D.Double path = new Path2D.Double();
            boolean pen = false;
            for (int i = 0; i < s.x.length; i++) {
                if (!ok(s.x[i], logX) || !ok(s.y[i], logY)) { pen = false; continue; }
                double X = ml + (tf(s.x[i], logX) - fxmin) * sx;
                double Y = H - mb - (tf(s.y[i], logY) - fymin) * sy;
                if (!pen) { path.moveTo(X, Y); pen = true; } else path.lineTo(X, Y);
                if (s.marcadores) {
                    Shape old = g.getClip();
                    g.fillOval((int) X - 4, (int) Y - 4, 8, 8);
                    g.setClip(old);
                }
            }
            g.draw(path);
        }
        g.setClip(null);
        g.setStroke(new BasicStroke(1f));

        // Títulos
        g.setColor(Color.BLACK);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
        g.drawString(titulo, ml, 30);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        FontMetrics f2 = g.getFontMetrics();
        g.drawString(ejeX, ml + (W - ml - mr) / 2 - f2.stringWidth(ejeX) / 2, H - 15);
        AffineTransform at = g.getTransform();
        g.rotate(-Math.PI / 2, 25, mt + (H - mt - mb) / 2.0 + f2.stringWidth(ejeY) / 2.0);
        g.drawString(ejeY, 25, (float) (mt + (H - mt - mb) / 2.0 + f2.stringWidth(ejeY) / 2.0));
        g.setTransform(at);

        // Leyenda
        List<Integer> conNombre = new ArrayList<>();
        for (int i = 0; i < series.size(); i++) if (series.get(i).nombre != null) conNombre.add(i);
        if (!conNombre.isEmpty()) {
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
            FontMetrics f3 = g.getFontMetrics();
            int anchoMax = 0;
            for (int i : conNombre) anchoMax = Math.max(anchoMax, f3.stringWidth(series.get(i).nombre));
            int lw = anchoMax + 50, lh = conNombre.size() * 18 + 10;
            int lx0 = W - mr - lw - 10, ly0 = mt + 10;
            g.setColor(new Color(255, 255, 255, 225));
            g.fillRect(lx0, ly0, lw, lh);
            g.setColor(Color.GRAY);
            g.drawRect(lx0, ly0, lw, lh);
            int row = 0;
            for (int i : conNombre) {
                Serie s = series.get(i);
                Color c = s.color != null ? s.color : PALETA[i % PALETA.length];
                int yy = ly0 + 18 + row * 18;
                g.setColor(c);
                g.setStroke(s.punteada
                    ? new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f, new float[]{5, 3}, 0)
                    : new BasicStroke(2f));
                g.drawLine(lx0 + 8, yy - 4, lx0 + 32, yy - 4);
                g.setStroke(new BasicStroke(1f));
                g.setColor(Color.BLACK);
                g.drawString(s.nombre, lx0 + 38, yy);
                row++;
            }
        }
        g.dispose();
        File f = new File(ruta);
        if (f.getParentFile() != null) f.getParentFile().mkdirs();
        ImageIO.write(img, "png", f);
    }
}
