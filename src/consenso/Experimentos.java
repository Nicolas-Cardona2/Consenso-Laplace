package consenso;

import java.awt.Color;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class Experimentos {
    public static final double EPS = 1e-3;

    private final String salida;

    public Experimentos(String salida) {
        this.salida = salida;
        new File(salida).mkdirs();
    }

    static void p(String fmt, Object... args) { System.out.printf(Locale.US, fmt, args); }

    static void titulo(String t) {
        p("%n==================================================================%n");
        p("%s%n", t);
        p("==================================================================%n");
    }

    public static double[] valoresIniciales(int n, long semilla) {
        Random r = new Random(semilla);
        double[] x = new double[n];
        for (int i = 0; i < n; i++) x[i] = Math.round(r.nextDouble() * 1000) / 10.0;
        return x;
    }

    static Grafo crear(String tipo, int n) {
        switch (tipo) {
            case "Camino": return Grafo.camino(n);
            case "Anillo": return Grafo.anillo(n);
            case "Estrella": return Grafo.estrella(n);
            case "Completo": return Grafo.completo(n);
            default: return Grafo.aleatorio(n, 7);
        }
    }

    static double lambda2Teorico(String tipo, int n) {
        switch (tipo) {
            case "Camino": return 2 - 2 * Math.cos(Math.PI / n);
            case "Anillo": return 2 - 2 * Math.cos(2 * Math.PI / n);
            case "Estrella": return 1;
            case "Completo": return n;
            default: return Double.NaN;
        }
    }

    public void validarTeoria() {
        titulo("1. VALIDACIÓN DE LA TEORÍA (Camino, n = 8)");
        Grafo g = Grafo.camino(8);
        double[] x0 = valoresIniciales(8, 42);
        SolucionLaplace s = new SolucionLaplace(g, x0);

        p("x(0)               = %s%n", java.util.Arrays.toString(x0));
        p("Promedio inicial   = %.6f%n", Lineal.media(x0));
        p("Polos de X(s)      = ");
        for (double po : s.polos()) p("%.4f ", po);
        p("%n");

        double sv = 1.5;
        double[] Xesp = s.Xs(sv);
        double[][] M = g.laplaciano();
        for (int i = 0; i < M.length; i++) M[i][i] += sv;
        double[] Xdir = Lineal.resolver(M, x0);
        p("(a) X(s) en s=1.5: |espectral - (sI+L)^-1 x0|_max = %.3e%n", Lineal.maxAbsDif(Xesp, Xdir));

        double[] vf = s.valorFinalPorTeorema(1e-10);
        double[] prom = new double[8];
        java.util.Arrays.fill(prom, Lineal.media(x0));
        p("(b) Valor final lim s X(s) = %.6f (todos los nodos); error vs promedio = %.3e%n", vf[0], Lineal.maxAbsDif(vf, prom));
        p("(c) |x(0) - x0|_max = %.3e ; suma x(5) = %.6f ; suma x(0) = %.6f%n",
            Lineal.maxAbsDif(s.x(0), x0), Lineal.suma(s.x(5)), Lineal.suma(x0));

        Grafo d = new Grafo("Dos componentes", 6);
        d.agregarArista(0, 1); d.agregarArista(1, 2);
        d.agregarArista(3, 4); d.agregarArista(4, 5);
        double[] y0 = {10, 20, 60, 0, 30, 90};
        SolucionLaplace sd = new SolucionLaplace(d, y0);
        p("(d) Grafo no conexo: componentes = %d (polo s=0 con multiplicidad %d)%n", sd.numComponentes(), sd.numComponentes());
        p("    x(inf) = %s  (promedios esperados: 30 y 40)%n", java.util.Arrays.toString(round(sd.xInfinito())));
    }

    private static double[] round(double[] a) {
        double[] r = new double[a.length];
        for (int i = 0; i < a.length; i++) r[i] = Math.round(a[i] * 1e6) / 1e6;
        return r;
    }

    public void topologias(int n) throws IOException {
        titulo("2. TOPOLOGÍAS (n = " + n + ", eps = " + EPS + ")");
        List<Grafo> gs = new ArrayList<>();
        gs.add(Grafo.camino(n));
        gs.add(Grafo.anillo(n));
        gs.add(Grafo.estrella(n));
        gs.add(Grafo.completo(n));
        gs.add(Grafo.aleatorio(n, 7));
        gs.add(Grafo.cuadricula(4, n / 4));

        double[] x0 = valoresIniciales(n, 42);
        p("%-16s %6s %9s %9s %10s %12s %9s %10s%n", "Topología", "Aristas", "lambda2", "lambdaMax",
            "t_conv(L)", "ln(1/e)/l2", "Rondas", "Mensajes");

        try (PrintWriter pw = new PrintWriter(salida + "/topologias.csv")) {
            pw.println("topologia,n,aristas,lambda2,lambda_max,t_conv_laplace,t_predicho,h,rondas_euler,mensajes_totales");
            Grafica gr = new Grafica("Desacuerdo normalizado ||x(t)-x_inf|| / ||x(0)-x_inf||  (n = " + n + ")",
                "tiempo t (escala log)", "desacuerdo (escala log)").logX().logY();
            double[] ts = new double[200];
            for (int i = 0; i < ts.length; i++) ts[i] = 0.01 * Math.pow(1e5, i / 199.0);

            for (Grafo g : gs) {
                SolucionLaplace s = new SolucionLaplace(g, x0);
                double l2 = s.lambda2(), lmax = s.lambdaMax();
                double tconv = s.tiempoConvergencia(EPS);
                double pred = Math.log(1 / EPS) / l2;
                double h = 1.0 / lmax;
                int rondas = Euler.rondas(g.laplaciano(), x0, h, s.xInfinito(), EPS, 5_000_000);
                long msgs = (long) rondas * 2L * g.numAristas();
                p("%-16s %6d %9.4f %9.4f %10.2f %12.2f %9d %10d%n", g.nombre(), g.numAristas(), l2, lmax, tconv, pred, rondas, msgs);
                pw.printf(Locale.US, "%s,%d,%d,%.6f,%.6f,%.4f,%.4f,%.6f,%d,%d%n", g.nombre(), n, g.numAristas(), l2, lmax, tconv, pred, h, rondas, msgs);

                double d0 = s.desacuerdo(0);
                double[] ys = new double[ts.length];
                for (int i = 0; i < ts.length; i++) {
                    double v = s.desacuerdo(ts[i]) / d0;
                    ys[i] = v < 1e-10 ? Double.NaN : v;
                }
                gr.agregar(new Grafica.Serie(g.nombre(), ts, ys));
            }
            gr.guardar(salida + "/convergencia_topologias.png");
        }
        p("Euler con h = 1/lambdaMax. Mensajes = rondas * 2 * aristas.%n");
    }

    public void escalado() throws IOException {
        titulo("3. ESCALADO DE lambda_2 CON n (¿se cumple la tabla de la imagen 3?)");
        String[] tipos = {"Camino", "Anillo", "Estrella", "Completo", "Aleatorio"};
        int[] ns = {8, 16, 32, 64};
        p("%-10s %4s %12s %12s %14s%n", "Topología", "n", "lambda2", "teórico", "lambda2 * n^2");
        Grafica gr = new Grafica("Conectividad algebraica lambda_2 vs n (log-log)", "número de nodos n", "lambda_2").logX().logY();
        try (PrintWriter pw = new PrintWriter(salida + "/escalado_lambda2.csv")) {
            pw.println("topologia,n,lambda2,lambda2_teorico,lambda2_por_n2");
            for (String tipo : tipos) {
                double[] xs = new double[ns.length], ys = new double[ns.length];
                for (int i = 0; i < ns.length; i++) {
                    int n = ns[i];
                    Grafo g = crear(tipo, n);
                    SolucionLaplace s = new SolucionLaplace(g, valoresIniciales(n, 1));
                    double l2 = s.lambda2(), teo = lambda2Teorico(tipo, n);
                    p("%-10s %4d %12.6f %12s %14.4f%n", tipo, n, l2, Double.isNaN(teo) ? "-" : String.format(Locale.US, "%.6f", teo), l2 * n * n);
                    pw.printf(Locale.US, "%s,%d,%.8f,%s,%.6f%n", tipo, n, l2, Double.isNaN(teo) ? "" : String.format(Locale.US, "%.8f", teo), l2 * n * n);
                    xs[i] = n; ys[i] = l2;
                }
                gr.agregar(new Grafica.Serie(tipo, xs, ys).marcadores());
            }
        }
        gr.guardar(salida + "/lambda2_vs_n.png");
        p("Camino y anillo: lambda2*n^2 tiende a una constante (pi^2 y 4*pi^2), es decir lambda2 ~ 1/n^2.%n");
    }

    public void eulerVsLaplace() throws IOException {
        titulo("4. EULER vs LAPLACE (Camino, n = 10, T = 2)");
        int n = 10;
        Grafo g = Grafo.camino(n);
        double[] x0 = valoresIniciales(n, 42);
        SolucionLaplace s = new SolucionLaplace(g, x0);
        double[][] L = g.laplaciano();
        double T = 2.0;
        double[] hs = {0.4, 0.2, 0.1, 0.05, 0.025, 0.0125};
        double[] errs = new double[hs.length];

        p("%8s %8s %14s %10s%n", "h", "pasos", "error máximo", "razón");
        try (PrintWriter pw = new PrintWriter(salida + "/euler_vs_laplace.csv")) {
            pw.println("h,pasos,error_max");
            for (int a = 0; a < hs.length; a++) {
                double h = hs[a];
                int pasos = (int) Math.round(T / h);
                double[][] tr = Euler.trayectoria(L, x0, h, pasos);
                double err = 0;
                for (int k = 0; k <= pasos; k++) err = Math.max(err, Lineal.maxAbsDif(tr[k], s.x(k * h)));
                errs[a] = err;
                p("%8.4f %8d %14.6e %10s%n", h, pasos, err, a == 0 ? "-" : String.format(Locale.US, "%.2f", errs[a - 1] / err));
                pw.printf(Locale.US, "%.6f,%d,%.8e%n", h, pasos, err);
            }
        }
        p("Razón ~ 2 al reducir h a la mitad: Euler es de orden 1, O(h).%n");

        double[] ref = new double[hs.length];
        for (int i = 0; i < hs.length; i++) ref[i] = errs[0] * hs[i] / hs[0];
        new Grafica("Error máximo de Euler vs Laplace (log-log)", "paso h", "error máximo")
            .logX().logY()
            .agregar(new Grafica.Serie("Error de Euler", hs, errs).marcadores())
            .agregar(new Grafica.Serie("Referencia O(h)", hs, ref).punteada().color(Color.GRAY))
            .guardar(salida + "/error_euler_vs_h.png");
    }

    public void estabilidad() throws IOException {
        titulo("5. ESTABILIDAD DE EULER (Camino, n = 10): h < 2/lambdaMax");
        int n = 10;
        Grafo g = Grafo.camino(n);
        double[] x0 = valoresIniciales(n, 42);
        SolucionLaplace s = new SolucionLaplace(g, x0);
        double[][] L = g.laplaciano();
        double hmax = Euler.hMax(s.lambdaMax());
        double[] xinf = s.xInfinito();
        double d0 = Lineal.distancia(x0, xinf);
        p("lambdaMax = %.4f  =>  h_max = 2/lambdaMax = %.4f%n", s.lambdaMax(), hmax);
        p("%10s %10s %24s %14s%n", "factor", "h", "desacuerdo tras 300 pasos", "veredicto");

        double[] factores = {0.5, 0.9, 0.99, 1.01, 1.05, 1.2};
        double[] graf = {0.5, 0.9, 1.05, 1.2};
        Grafica gr = new Grafica("Estabilidad de Euler: desacuerdo normalizado vs paso k", "paso k", "desacuerdo (escala log)").logY();
        for (double f : factores) {
            double h = f * hmax;
            double[][] tr = Euler.trayectoria(L, x0, h, 300);
            double fin = Lineal.distancia(tr[300], xinf) / d0;
            p("%10.2f %10.4f %24.3e %14s%n", f, h, fin, f < 1 ? "converge" : "DIVERGE");
        }
        for (double f : graf) {
            double[][] tr = Euler.trayectoria(L, x0, f * hmax, 120);
            double[] ks = new double[121], ys = new double[121];
            for (int k = 0; k <= 120; k++) {
                ks[k] = k;
                double v = Lineal.distancia(tr[k], xinf) / d0;
                ys[k] = v < 1e-12 ? Double.NaN : v;
            }
            gr.agregar(new Grafica.Serie(String.format(Locale.US, "h = %.2f * (2/lambdaMax)", f), ks, ys));
        }
        gr.guardar(salida + "/estabilidad_euler.png");
    }

    public void trayectorias() throws IOException {
        titulo("6. TRAYECTORIAS x_i(t) (Camino, n = 10)");
        int n = 10;
        Grafo g = Grafo.camino(n);
        double[] x0 = valoresIniciales(n, 42);
        SolucionLaplace s = new SolucionLaplace(g, x0);
        double T = 60;
        int m = 300;
        double[] ts = new double[m + 1];
        double[][] ys = new double[n][m + 1];
        for (int k = 0; k <= m; k++) {
            ts[k] = T * k / m;
            double[] x = s.x(ts[k]);
            for (int i = 0; i < n; i++) ys[i][k] = x[i];
        }
        Grafica gr = new Grafica("Consenso por Laplace: x_i(t) en un camino de 10 nodos", "tiempo t", "valor x_i(t)");
        for (int i = 0; i < n; i++) gr.agregar(new Grafica.Serie("nodo " + i, ts, ys[i]));
        double[] prom = new double[m + 1];
        java.util.Arrays.fill(prom, Lineal.media(x0));
        gr.agregar(new Grafica.Serie("promedio", ts, prom).punteada().color(Color.BLACK));
        gr.guardar(salida + "/trayectorias_laplace.png");

        double[][] L = g.laplaciano();
        Grafica g2 = new Grafica("Nodo 0: solución exacta (Laplace) vs Euler", "tiempo t", "x_0(t)");
        g2.agregar(new Grafica.Serie("Laplace (exacta)", ts, ys[0]).color(Color.BLACK));
        double[] hs = {0.4, 0.1};
        Color[] cols = {new Color(214, 39, 40), new Color(31, 119, 180)};
        for (int a = 0; a < hs.length; a++) {
            int pasos = (int) Math.round(T / hs[a]);
            double[][] tr = Euler.trayectoria(L, x0, hs[a], pasos);
            double[] tt = new double[pasos + 1], yy = new double[pasos + 1];
            for (int k = 0; k <= pasos; k++) { tt[k] = k * hs[a]; yy[k] = tr[k][0]; }
            g2.agregar(new Grafica.Serie(String.format(Locale.US, "Euler h = %.1f", hs[a]), tt, yy).punteada().color(cols[a]));
        }
        g2.guardar(salida + "/euler_vs_laplace_nodo0.png");
        p("Generadas: trayectorias_laplace.png y euler_vs_laplace_nodo0.png%n");
    }
}
