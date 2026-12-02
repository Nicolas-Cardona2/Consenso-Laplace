package consenso;

import java.util.Arrays;

public final class Autovalores {
    public final double[] valores;
    public final double[][] vectores;

    private Autovalores(double[] valores, double[][] vectores) {
        this.valores = valores;
        this.vectores = vectores;
    }

    public static Autovalores jacobi(double[][] M) {
        int n = M.length;
        double[][] a = new double[n][];
        for (int i = 0; i < n; i++) a[i] = M[i].clone();
        double[][] v = new double[n][n];
        for (int i = 0; i < n; i++) v[i][i] = 1;

        for (int barrido = 0; barrido < 100; barrido++) {
            double off = 0;
            for (int p = 0; p < n; p++)
                for (int q = p + 1; q < n; q++) off += a[p][q] * a[p][q];
            if (off < 1e-24) break;

            for (int p = 0; p < n - 1; p++) {
                for (int q = p + 1; q < n; q++) {
                    if (Math.abs(a[p][q]) < 1e-300) continue;
                    double theta = (a[q][q] - a[p][p]) / (2 * a[p][q]);
                    double t = (theta >= 0 ? 1 : -1) / (Math.abs(theta) + Math.sqrt(theta * theta + 1));
                    double c = 1 / Math.sqrt(t * t + 1);
                    double s = t * c;
                    for (int k = 0; k < n; k++) {
                        double akp = a[k][p], akq = a[k][q];
                        a[k][p] = c * akp - s * akq;
                        a[k][q] = s * akp + c * akq;
                    }
                    for (int k = 0; k < n; k++) {
                        double apk = a[p][k], aqk = a[q][k];
                        a[p][k] = c * apk - s * aqk;
                        a[q][k] = s * apk + c * aqk;
                    }
                    for (int k = 0; k < n; k++) {
                        double vkp = v[k][p], vkq = v[k][q];
                        v[k][p] = c * vkp - s * vkq;
                        v[k][q] = s * vkp + c * vkq;
                    }
                }
            }
        }

        Integer[] idx = new Integer[n];
        for (int i = 0; i < n; i++) idx[i] = i;
        final double[][] af = a;
        Arrays.sort(idx, (x, y) -> Double.compare(af[x][x], af[y][y]));

        double[] vals = new double[n];
        double[][] vecs = new double[n][n];
        for (int k = 0; k < n; k++) {
            vals[k] = a[idx[k]][idx[k]];
            for (int i = 0; i < n; i++) vecs[k][i] = v[i][idx[k]];
        }
        return new Autovalores(vals, vecs);
    }
}
