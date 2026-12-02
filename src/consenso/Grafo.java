package consenso;

import java.util.ArrayDeque;
import java.util.Random;

public class Grafo {
    private final String nombre;
    private final int n;
    private final double[][] A;

    public Grafo(String nombre, int n) {
        this.nombre = nombre;
        this.n = n;
        this.A = new double[n][n];
    }

    public void agregarArista(int i, int j) {
        if (i == j) return;
        A[i][j] = 1;
        A[j][i] = 1;
    }

    public void alternarArista(int i, int j) {
        if (i == j) return;
        double v = A[i][j] == 0 ? 1 : 0;
        A[i][j] = v;
        A[j][i] = v;
    }

    public String nombre() { return nombre; }
    public int n() { return n; }
    public double[][] adyacencia() { return A; }

    public double[] grados() {
        double[] d = new double[n];
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++) d[i] += A[i][j];
        return d;
    }

    public double gradoMaximo() {
        double m = 0;
        for (double d : grados()) m = Math.max(m, d);
        return m;
    }

    public int numAristas() {
        int s = 0;
        for (int i = 0; i < n; i++)
            for (int j = i + 1; j < n; j++) if (A[i][j] != 0) s++;
        return s;
    }

    public double[][] laplaciano() {
        double[] d = grados();
        double[][] L = new double[n][n];
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++) L[i][j] = (i == j ? d[i] : 0) - A[i][j];
        return L;
    }

    public boolean esConexo() {
        boolean[] vis = new boolean[n];
        ArrayDeque<Integer> q = new ArrayDeque<>();
        q.add(0);
        vis[0] = true;
        int cont = 1;
        while (!q.isEmpty()) {
            int u = q.poll();
            for (int v = 0; v < n; v++)
                if (A[u][v] != 0 && !vis[v]) { vis[v] = true; cont++; q.add(v); }
        }
        return cont == n;
    }


    public static Grafo camino(int n) {
        Grafo g = new Grafo("Camino", n);
        for (int i = 0; i < n - 1; i++) g.agregarArista(i, i + 1);
        return g;
    }

    public static Grafo anillo(int n) {
        Grafo g = new Grafo("Anillo", n);
        for (int i = 0; i < n; i++) g.agregarArista(i, (i + 1) % n);
        return g;
    }

    public static Grafo estrella(int n) {
        Grafo g = new Grafo("Estrella", n);
        for (int i = 1; i < n; i++) g.agregarArista(0, i);
        return g;
    }

    public static Grafo completo(int n) {
        Grafo g = new Grafo("Completo", n);
        for (int i = 0; i < n; i++)
            for (int j = i + 1; j < n; j++) g.agregarArista(i, j);
        return g;
    }

    public static Grafo cuadricula(int filas, int cols) {
        Grafo g = new Grafo("Cuadrícula " + filas + "x" + cols, filas * cols);
        for (int i = 0; i < filas; i++)
            for (int j = 0; j < cols; j++) {
                int u = i * cols + j;
                if (j + 1 < cols) g.agregarArista(u, u + 1);
                if (i + 1 < filas) g.agregarArista(u, u + cols);
            }
        return g;
    }

    public static Grafo aleatorio(int n, long semilla) {
        Random r = new Random(semilla);
        double p = Math.min(1.0, 3 * Math.log(n) / n);
        while (true) {
            Grafo g = new Grafo("Aleatorio", n);
            for (int i = 0; i < n; i++)
                for (int j = i + 1; j < n; j++) if (r.nextDouble() < p) g.agregarArista(i, j);
            if (g.esConexo()) return g;
        }
    }
}
