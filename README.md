# Consenso en redes con la transformada de Laplace (Java)

Proyecto de Ecuaciones Diferenciales. Resuelve el sistema lineal de EDOs de consenso

    x'(t) = -L x(t),   x(0) = x0        (L = D - A, laplaciano del grafo)

con la **transformada de Laplace**, lo compara con el método de Euler (protocolo distribuido tipo gossip)
y estudia cómo la topología de la red determina la velocidad de convergencia.

No usa librerías externas: solo Java 11+ (probado con Java 21).

## Simulador gráfico (interactivo)

    javac -encoding UTF-8 -d out src/consenso/*.java
    java -cp out consenso.Simulador

En Windows basta con hacer doble clic en `simulador.bat` (en Linux/Mac: `./simulador.sh`).

Qué se ve en la ventana:
- **Grafo animado**: cada nodo se colorea según su valor (azul = 0, rojo = 100) y se ve cómo la red llega al consenso.
- **Curvas x_i(t)** en vivo, con el promedio en línea punteada.
- **Plano s**: los polos de X(s) en s = -lambda_k; el polo en 0 es el consenso y -lambda_2 es el dominante.
- **Método**: solución exacta por Laplace, o Euler (protocolo distribuido) con paso h ajustable.
  Pasando del 100% de 2/lambda_max, Euler diverge y el simulador lo avisa.
- **Interacción**: arrastra nodos, clic en un nodo para fijarle un valor, clic derecho en dos nodos para
  agregar o quitar una arista (si la red se desconecta, cada componente converge a su propio promedio).
  También se puede cambiar la topología, el número de nodos y la velocidad.

## Experimentos por consola (tablas, CSV y PNG)

    javac -encoding UTF-8 -d out src/consenso/*.java
    java -cp out consenso.Main salida

Genera en `salida/`: `resultados.txt`, 4 archivos CSV y 6 gráficas PNG.

## Estructura

| Archivo | Qué hace |
|---|---|
| `Grafo.java` | Matriz de adyacencia, grados, laplaciano. Generadores: camino, anillo, estrella, completo, cuadrícula, aleatorio |
| `Autovalores.java` | Autovalores/autovectores de una matriz simétrica (método de Jacobi) |
| `Lineal.java` | Gauss con pivoteo, producto punto, normas |
| `SolucionLaplace.java` | X(s) = (sI+L)^-1 x0, polos, teorema del valor final, x(t) por fracciones parciales, tiempo de convergencia |
| `Euler.java` | x(k+1) = (I-hL)x(k), cota de estabilidad, conteo de rondas |
| `Grafica.java` | Graficador propio (escalas lineal/log) que exporta PNG |
| `Experimentos.java` | Los 6 experimentos |
| `Simulador.java` | Interfaz gráfica interactiva (Swing) |
| `Main.java` | Ejecuta todo y guarda la salida |

## Experimentos

1. **Validación**: X(s) espectral vs resolver (sI+L)X = x0; valor final = promedio; grafo no conexo.
2. **Topologías (n = 20)**: lambda2, tiempo de convergencia, rondas de Euler y mensajes.
3. **Escalado de lambda2 con n**: verifica lambda2 ~ 1/n^2 en camino y anillo.
4. **Euler vs Laplace**: el error es O(h).
5. **Estabilidad**: Euler diverge si h > 2/lambdaMax.
6. **Trayectorias** x_i(t).

Cambiar el tamaño o la precisión: `Main.java` (`e.topologias(20)`) y `Experimentos.EPS`.
