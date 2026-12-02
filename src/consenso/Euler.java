package consenso;

public final class Euler {
    private Euler() {}

    public static double[] paso(double[][] L, double[] x, double h) {
        int n = x.length;
        double[] nx = new double[n];
        for (int i = 0; i < n; i++) {
            double s = 0;
            for (int j = 0; j < n; j++) s += L[i][j] * x[j];
            nx[i] = x[i] - h * s;
        }
        return nx;
    }

    public static double[][] trayectoria(double[][] L, double[] x0, double h, int pasos) {
        double[][] tr = new double[pasos + 1][];
        tr[0] = x0.clone();
        for (int k = 1; k <= pasos; k++) tr[k] = paso(L, tr[k - 1], h);
        return tr;
    }

    public static double hMax(double lambdaMax) { return 2.0 / lambdaMax; }

    public static int rondas(double[][] L, double[] x0, double h, double[] xInf, double eps, int maxRondas) {
        double d0 = Lineal.distancia(x0, xInf);
        if (d0 == 0) return 0;
        double[] x = x0.clone();
        for (int k = 1; k <= maxRondas; k++) {
            x = paso(L, x, h);
            if (Lineal.distancia(x, xInf) <= eps * d0) return k;
        }
        return -1;
    }
}
