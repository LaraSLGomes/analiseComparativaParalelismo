package com.paralelismo;

import com.paralelismo.algoritmos.AnalisadorPalavras;
import com.paralelismo.algoritmos.ParallelGPU;
import com.paralelismo.benchmark.FrameworkBenchmark;
import com.paralelismo.benchmark.FrameworkBenchmark.RelatorioBenchmark;
import com.paralelismo.graficos.GeradorGraficos;
import com.paralelismo.graficos.JanelaVisualizacao;
import com.paralelismo.model.ResultadoContagem;

import java.awt.GraphicsEnvironment;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Ponto de entrada da aplicação de Análise Comparativa de Paralelismo em Java.
 *
 * Modos de execução:
 *  1) Padrão (sem argumentos): executa o benchmark completo, gera os CSVs em resultados/,
 *     exporta os gráficos PNG em graficos/ e abre a janela Swing (se houver ambiente gráfico).
 *  2) --headless : executa o benchmark completo, gera CSVs e PNGs sem abrir janela gráfica.
 *  3) --gui      : abre diretamente a interface interativa Java Swing.
 *  4) --buscar <arquivo.txt> <palavra> [numThreads] : executa SerialCPU, ParallelCPU e ParallelGPU
 *     sobre um arquivo específico e exibe as ocorrências e tempos no formato do enunciado.
 */
public class Main {

    public static void main(String[] args) {
        Locale.setDefault(Locale.US);

        try {
            if (args.length > 0 && "--buscar".equalsIgnoreCase(args[0])) {
                executarBuscaIndividual(args);
                return;
            }

            if (args.length > 0 && "--gui".equalsIgnoreCase(args[0])) {
                if (GraphicsEnvironment.isHeadless()) {
                    System.err.println("Ambiente headless detectado; não é possível abrir a interface Swing.");
                    return;
                }
                JanelaVisualizacao.exibir(null);
                return;
            }

            boolean headlessFlag = (args.length > 0 && "--headless".equalsIgnoreCase(args[0]));

            Path pastaAmostras = Path.of("Amostras");
            Path pastaResultados = Path.of("resultados");
            Path pastaGraficos = Path.of("graficos");

            FrameworkBenchmark benchmark = new FrameworkBenchmark();
            RelatorioBenchmark relatorio = benchmark.executarBateriaCompleta(pastaAmostras, pastaResultados);

            // Gera os gráficos PNG diretamente via componentes Swing/Graphics2D
            GeradorGraficos.exportarTodosPNG(relatorio, pastaGraficos);

            if (!headlessFlag && !GraphicsEnvironment.isHeadless()) {
                System.out.println("\n[SWING] Abrindo janela interativa de visualização de gráficos...");
                JanelaVisualizacao.exibir(relatorio);
            } else {
                ParallelGPU.finalizarOpenCL();
                System.out.println("\nExecução concluída com sucesso.");
            }
        } catch (Exception e) {
            System.err.println("Erro durante a execução: " + e.getMessage());
            e.printStackTrace();
            ParallelGPU.finalizarOpenCL();
            System.exit(1);
        }
    }

    private static void executarBuscaIndividual(String[] args) throws Exception {
        if (args.length < 3) {
            System.out.println("Uso: java -cp bin:jocl-2.0.4.jar com.paralelismo.Main --buscar <arquivo.txt> <palavra> [numThreads]");
            return;
        }
        Path arquivo = Path.of(args[1]);
        String palavra = args[2];
        int numThreads = (args.length >= 4)
                ? Integer.parseInt(args[3])
                : Math.max(2, Runtime.getRuntime().availableProcessors());

        AnalisadorPalavras analisador = new AnalisadorPalavras();

        System.out.printf("Arquivo: %s | Palavra: \"%s\" | Threads ParallelCPU: %d%n",
                arquivo, palavra, numThreads);
        System.out.println("-----------------------------------------------------------------");

        ResultadoContagem rSerial = analisador.SerialCPU(arquivo, palavra);
        ResultadoContagem rParCpu = analisador.ParallelCPU(arquivo, palavra, numThreads);
        ResultadoContagem rParGpu = analisador.ParallelGPU(arquivo, palavra);

        System.out.printf("SerialCPU: %d ocorrências em %.2f ms%n",
                rSerial.getOcorrencias(), rSerial.getTempoTotalMs());
        System.out.printf("ParallelCPU: %d ocorrências em %.2f ms%n",
                rParCpu.getOcorrencias(), rParCpu.getTempoTotalMs());
        System.out.printf("ParallelGPU: %d ocorrências em %.2f ms%n",
                rParGpu.getOcorrencias(), rParGpu.getTempoTotalMs());

        ParallelGPU.finalizarOpenCL();
    }
}
