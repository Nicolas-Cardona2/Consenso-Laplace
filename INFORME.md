# Informe: consenso en redes y transformada de Laplace

## 1. Planteamiento
Una red de n nodos (grafo no dirigido) donde el nodo i tiene un valor x_i(t) y solo conoce a sus vecinos:

    dx_i/dt = sum_{j en N(i)} (x_j - x_i)     <=>     x' = -L x,   L = D - A

L es simétrica y semidefinida positiva, con autovalores 0 = l1 <= l2 <= ... <= ln y autovectores ortonormales v_k.

## 2. Solución con la transformada de Laplace
Aplicando L{.} a x' = -Lx:

    s X(s) - x(0) = -L X(s)   =>   X(s) = (sI + L)^-1 x(0)

Con la descomposición espectral, (sI+L)^-1 = sum_k v_k v_k^T / (s + l_k), así que

    X(s) = sum_k (v_k^T x0) v_k / (s + l_k)

- Los **polos** están en s = -l_k (reales y no positivos: no hay oscilaciones).
- La transformada inversa (fracciones parciales, L^-1{1/(s+a)} = e^(-at)) da

      x(t) = sum_k e^(-l_k t) (v_k^T x0) v_k

- **Polo en s = 0** (l1 = 0, v1 = 1/sqrt(n)): único modo que no decae. Es el consenso.
- **Teorema del valor final**: lim_{t->inf} x(t) = lim_{s->0} s X(s) = (1^T x0 / n) 1, es decir el **promedio**.
  También se ve porque 1^T L = 0 implica que la suma de x_i se conserva.
- **Velocidad**: el polo no nulo más cercano al origen, s = -l2 (conectividad algebraica), domina:
  ||x(t) - promedio|| <= e^(-l2 t) ||x(0) - promedio||, y el tiempo de convergencia es del orden de ln(1/eps)/l2.
- **Grafo no conexo**: el polo s = 0 tiene multiplicidad igual al número de componentes; cada una converge a su propio promedio.

## 3. Algoritmo distribuido (Euler)
x(k+1) = (I - hL) x(k): cada nodo reemplaza su valor por un promedio ponderado del suyo y el de sus vecinos.
- Correctitud: converge al promedio (misma teoría espectral).
- Estabilidad: los autovalores de I - hL son 1 - h l_k; hace falta |1 - h l_k| < 1, o sea **h < 2/lambda_max**.
- Complejidad: rondas ~ ln(1/eps)/(h l2). Euler tiene error global O(h) respecto de la solución exacta.

## 4. Resultados del programa (n = 20, eps = 1e-3, Euler con h = 1/lambda_max)

| Topología | Aristas | l2 | t_conv (Laplace) | ln(1/eps)/l2 | Rondas Euler | Mensajes |
|---|---|---|---|---|---|---|
| Camino | 19 | 0.0246 | 206.2 | 280.5 | 818 | 31084 |
| Anillo | 20 | 0.0979 | 52.4 | 70.6 | 208 | 8320 |
| Estrella | 19 | 1.0000 | 6.89 | 6.91 | 135 | 5130 |
| Completo | 190 | 20.0000 | 0.35 | 0.35 | 1 | 380 |
| Aleatorio | 85 | 2.6487 | 2.04 | 2.61 | 26 | 4420 |
| Cuadrícula 4x5 | 31 | 0.3820 | 15.16 | 18.08 | 104 | 6448 |

(Mensajes = rondas x 2 x aristas.)

**Escalado de l2** (valores calculados = fórmulas teóricas):
camino l2 = 2 - 2cos(pi/n), por lo que l2 n^2 -> pi^2 ~ 9.87 (programa: 9.74, 9.84, 9.86, 9.87 para n = 8, 16, 32, 64);
anillo l2 = 2 - 2cos(2pi/n), por lo que l2 n^2 -> 4pi^2 ~ 39.5 (programa: 37.5, 39.0, 39.4, 39.4);
estrella l2 = 1; completo l2 = n; aleatorio: l2 se mantiene acotado inferiormente (3.7 a 4.9).

**Euler vs Laplace** (camino, n = 10, T = 2): al dividir h entre 2 el error se divide entre ~2 (razones 2.24, 2.10, 2.05, 2.02), por lo que el método es de orden 1.

**Estabilidad** (camino, n = 10, h_max = 0.5125): con h = 0.99 h_max converge; con 1.01 h_max el desacuerdo crece a ~58 tras 300 pasos; con 1.2 h_max llega a ~1e43.

## 5. Conclusiones
1. La transformada de Laplace convierte el sistema de EDOs en un problema algebraico; los polos son los autovalores de -L.
2. El valor final es el promedio (polo en el origen) y la velocidad depende de l2 (polo dominante).
3. La estructura de la red determina la eficiencia: camino y anillo son lentos (l2 ~ 1/n^2); el grafo completo es el más rápido pero cuesta más mensajes por ronda; los grafos aleatorios/expansores logran un buen equilibrio (rápido y con pocas conexiones).
4. Euler es un algoritmo distribuido simple, de orden 1 y condicionalmente estable (h < 2/lambda_max).

## 6. Figuras (carpeta salida/)
- `trayectorias_laplace.png`: x_i(t) de los 10 nodos convergiendo al promedio.
- `euler_vs_laplace_nodo0.png`: solución exacta vs Euler (h = 0.4 y 0.1).
- `convergencia_topologias.png`: desacuerdo vs tiempo para cada topología.
- `lambda2_vs_n.png`: l2 contra n en escala log-log.
- `error_euler_vs_h.png`: error de Euler contra h (pendiente 1).
- `estabilidad_euler.png`: convergencia y divergencia según h.
