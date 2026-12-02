package consenso;

public class SolucionLaplace {

    public static final double TOL_CERO = 1e-8;

    private final Grafo grafo;
    private final double[] x0;
    private final Autovalores eig;
    private final double[] coef; // c_k = v_k^T x0

    public SolucionLaplace(Grafo grafo, double[] x0) {
        this.grafo = grafo;
        this.x0 = x0.clone();
        this.eig = Autovalores.jacobi(grafo.laplaciano());
        int n = grafo.n();
        this.coef = new double[n];
        for (int k = 0; k < n; k++) coef[k] = Lineal.dot(eig.vectores[k], x0);
    }

    public Grafo grafo() { return grafo; }
    public double[] autovalores() { return eig.valores.clone(); }

    public double[] polos() {
        double[] p = new double[eig.valores.length];
        for (int k = 0; k < p.length; k++) p[k] = -eig.valores[k];
        return p;
    }

    public double lambdaMax() { return eig.valores[eig.valores.length - 1]; }

    public int numComponentes() {
        int c = 0;
        for (double l : eig.valores) if (Math.abs(l) < TOL_CERO) c++;
        return c;
    }

    public double lambda2() {
        for (double l : eig.valores) if (l > TOL_CERO) return l;
        return Double.NaN;
    }

    public double[] x(double t) {
        int n = grafo.n();
        double[] r = new double[n];
        for (int k = 0; k < n; k++) {
            double w = Math.exp(-eig.valores[k] * t) * coef[k];
            for (int i = 0; i < n; i++) r[i] += w * eig.vectores[k][i];
        }
        return r;
    }

    public double[] Xs(double s) {
        int n = grafo.n();
        double[] r = new double[n];
        for (int k = 0; k < n; k++) {
            double w = coef[k] / (s + eig.valores[k]);
            for (int i = 0; i < n; i++) r[i] += w * eig.vectores[k][i];
        }
        return r;
    }

    public double[] valorFinalPorTeorema(double s) {
        double[] r = Xs(s);
        for (int i = 0; i < r.length; i++) r[i] *= s;
        return r;
    }

    public double[] xInfinito() {
        int n = grafo.n();
        double[] r = new double[n];
        for (int k = 0; k < n; k++) {
            if (Math.abs(eig.valores[k]) >= TOL_CERO) continue;
            for (int i = 0; i < n; i++) r[i] += coef[k] * eig.vectores[k][i];
        }
        return r;
    }

    public double desacuerdo(double t) {
        double s = 0;
        for (int k = 0; k < coef.length; k++) {
            if (Math.abs(eig.valores[k]) < TOL_CERO) continue;
            double e = Math.exp(-eig.valores[k] * t) * coef[k];
            s += e * e;
        }
        return Math.sqrt(s);
    }

    public double tiempoConvergencia(double eps) {
        double d0 = desacuerdo(0);
        if (d0 == 0) return 0;
        double objetivo = eps * d0;
        double hi = 1;
        while (desacuerdo(hi) > objetivo) hi *= 2;
        double lo = 0;
        for (int it = 0; it < 100; it++) {
            double mid = 0.5 * (lo + hi);
            if (desacuerdo(mid) > objetivo) lo = mid; else hi = mid;
        }
        return hi;
    }
}
