package consenso;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;

/**
java -cp out consenso.Main [carpeta_salida]
 */
public class Main {
    public static void main(String[] args) throws IOException {
        String salida = args.length > 0 ? args[0] : "salida";
        new java.io.File(salida).mkdirs();

        final PrintStream consola = System.out;
        final FileOutputStream archivo = new FileOutputStream(salida + "/resultados.txt");
        System.setOut(new PrintStream(new OutputStream() {
            @Override public void write(int b) throws IOException { consola.write(b); archivo.write(b); }
            @Override public void write(byte[] b, int o, int l) throws IOException { consola.write(b, o, l); archivo.write(b, o, l); }
            @Override public void flush() throws IOException { consola.flush(); archivo.flush(); }
        }, true, "UTF-8"));

        Experimentos e = new Experimentos(salida);
        e.validarTeoria();
        e.topologias(20);
        e.escalado();
        e.eulerVsLaplace();
        e.estabilidad();
        e.trayectorias();

        System.out.printf("%nListo. Resultados, CSV y gráficas en la carpeta '%s/'.%n", salida);
        System.out.flush();
        archivo.close();
    }
}
