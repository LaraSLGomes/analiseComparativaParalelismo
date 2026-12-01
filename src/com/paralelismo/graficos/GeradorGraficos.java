package com.paralelismo.graficos;

import com.paralelismo.benchmark.FrameworkBenchmark.RelatorioBenchmark;
import com.paralelismo.model.EstatisticaResumo;

import javax.imageio.ImageIO;
import javax.swing.JPanel;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Constrói os painéis Swing dos gráficos analíticos a partir dos resultados do benchmark
 * e exporta cada gráfico como imagem PNG de alta resolução.
 */
public class GeradorGraficos {

    // Paleta harmoniosa de alto contraste
    public static final Color COR_SERIAL = new Color(59, 130, 246);      // Azul
    public static final Color COR_PARALLEL_CPU = new Color(16, 185, 129); // Verde esmeralda
    public static final Color COR_PARALLEL_GPU = new Color(245, 158, 11); // Âmbar/Laranja
    public static final Color COR_ROXO = new Color(139, 92, 246);        // Roxo
    public static final Color COR_VERMELHO = new Color(239, 68, 68);     // Vermelho coral
    public static final Color COR_CINZA = new Color(100, 116, 139);      // Cinza referência

    public static Map<String, JPanel> construirPaineis(RelatorioBenchmark relatorio) {
        Map<String, JPanel> paineis = new LinkedHashMap<>();

        // 1. Comparativo de Tempo Total nas 3 Amostras Originais
        paineis.put("grafico_comparativo_amostras_originais.png", criarGraficoAmostrasOriginais(relatorio));

        // 2. Comparativo de Tempo de Processamento Puro (sem I/O) em Todos os Datasets
        paineis.put("grafico_comparativo_processamento.png", criarGraficoProcessamentoPuro(relatorio));

        // 3. Impacto do Tamanho do Texto (Escala de Volume: 0.85 MB até ~21 MB)
        paineis.put("grafico_impacto_tamanho_texto.png", criarGraficoImpactoTamanho(relatorio));

        // 4. Escalabilidade por Número de Threads (1, 2, 4, 8, 16)
        paineis.put("grafico_escalabilidade_nucleos.png", criarGraficoEscalabilidadeThreads(relatorio));

        // 5. Speedup por Número de Threads
        paineis.put("grafico_speedup_nucleos.png", criarGraficoSpeedup(relatorio));

        return paineis;
    }

    public static void exportarTodosPNG(RelatorioBenchmark relatorio, Path pastaGraficos) throws IOException {
        Files.createDirectories(pastaGraficos);
        Map<String, JPanel> paineis = construirPaineis(relatorio);

        for (Map.Entry<String, JPanel> entry : paineis.entrySet()) {
            Path destino = pastaGraficos.resolve(entry.getKey());
            JPanel painel = entry.getValue();
            BufferedImage img;
            if (painel instanceof PainelGraficoBarras) {
                img = ((PainelGraficoBarras) painel).exportarImagem(1200, 660);
            } else if (painel instanceof PainelGraficoLinhas) {
                img = ((PainelGraficoLinhas) painel).exportarImagem(1200, 660);
            } else {
                continue;
            }
            ImageIO.write(img, "png", destino.toFile());
        }
        System.out.println("[GRÁFICOS] " + paineis.size() + " gráficos PNG gerados via Java Swing/Graphics2D em: "
                + pastaGraficos.toAbsolutePath());
    }

    private static PainelGraficoBarras criarGraficoAmostrasOriginais(RelatorioBenchmark relatorio) {
        List<String> datasetsOriginais = List.of(
                "Dracula-165307.txt",
                "MobyDick-217452.txt",
                "DonQuixote-388208.txt"
        );
        String[] categorias = new String[datasetsOriginais.size()];
        double[] serialVals = new double[datasetsOriginais.size()];
        double[] serialErrs = new double[datasetsOriginais.size()];
        double[] cpuVals = new double[datasetsOriginais.size()];
        double[] cpuErrs = new double[datasetsOriginais.size()];
        double[] gpuVals = new double[datasetsOriginais.size()];
        double[] gpuErrs = new double[datasetsOriginais.size()];

        int threadsCpu = Math.max(2, relatorio.nucleosDisponiveis);

        for (int i = 0; i < datasetsOriginais.size(); i++) {
            String ds = datasetsOriginais.get(i);
            EstatisticaResumo s = buscar(relatorio.comparativoPrincipal, ds, "SerialCPU");
            EstatisticaResumo c = buscar(relatorio.comparativoPrincipal, ds, "ParallelCPU");
            EstatisticaResumo g = buscar(relatorio.comparativoPrincipal, ds, "ParallelGPU");

            String nomeCurto = ds.replace(".txt", "");
            double mb = (s != null) ? s.getTamanhoBytes() / (1024.0 * 1024.0) : 0.0;
            String palavra = (s != null) ? s.getPalavraBuscada() : "";
            long oc = (s != null) ? s.getOcorrencias() : 0;
            categorias[i] = String.format(Locale.US, "%s\n(%.2f MB | \"%s\": %d)", nomeCurto, mb, palavra, oc);

            if (s != null) { serialVals[i] = s.getMediaTotalMs(); serialErrs[i] = s.getDesvioPadraoTotalMs(); }
            if (c != null) { cpuVals[i] = c.getMediaTotalMs(); cpuErrs[i] = c.getDesvioPadraoTotalMs(); }
            if (g != null) { gpuVals[i] = g.getMediaTotalMs(); gpuErrs[i] = g.getDesvioPadraoTotalMs(); }
        }

        List<PainelGraficoBarras.SerieBarras> series = List.of(
                new PainelGraficoBarras.SerieBarras("SerialCPU (1 thread)", COR_SERIAL, serialVals, serialErrs),
                new PainelGraficoBarras.SerieBarras("ParallelCPU (" + threadsCpu + " threads)", COR_PARALLEL_CPU, cpuVals, cpuErrs),
                new PainelGraficoBarras.SerieBarras("ParallelGPU (OpenCL)", COR_PARALLEL_GPU, gpuVals, gpuErrs)
        );

        return new PainelGraficoBarras(
                "Comparativo de Tempo Total — Amostras Originais",
                "Média de 5 execuções (com barras de erro ± desvio padrão) | Inclui leitura de arquivo e contagem",
                "Conjunto de Dados (Amostras)",
                "Tempo Médio Total (ms)",
                categorias,
                series,
                " ms"
        );
    }

    private static PainelGraficoBarras criarGraficoProcessamentoPuro(RelatorioBenchmark relatorio) {
        List<String> datasets = extrairDatasets(relatorio.comparativoPrincipal);
        String[] categorias = new String[datasets.size()];
        double[] serialVals = new double[datasets.size()];
        double[] serialErrs = new double[datasets.size()];
        double[] cpuVals = new double[datasets.size()];
        double[] cpuErrs = new double[datasets.size()];
        double[] gpuVals = new double[datasets.size()];
        double[] gpuErrs = new double[datasets.size()];

        int threadsCpu = Math.max(2, relatorio.nucleosDisponiveis);

        for (int i = 0; i < datasets.size(); i++) {
            String ds = datasets.get(i);
            EstatisticaResumo s = buscar(relatorio.comparativoPrincipal, ds, "SerialCPU");
            EstatisticaResumo c = buscar(relatorio.comparativoPrincipal, ds, "ParallelCPU");
            EstatisticaResumo g = buscar(relatorio.comparativoPrincipal, ds, "ParallelGPU");

            String nomeCurto = ds.replace(".txt", "").replace("CorpusCombinado-5x", "Corpus 5x");
            double mb = (s != null) ? s.getTamanhoBytes() / (1024.0 * 1024.0) : 0.0;
            categorias[i] = String.format(Locale.US, "%s\n(%.2f MB)", nomeCurto, mb);

            if (s != null) { serialVals[i] = s.getMediaProcMs(); serialErrs[i] = s.getDesvioPadraoProcMs(); }
            if (c != null) { cpuVals[i] = c.getMediaProcMs(); cpuErrs[i] = c.getDesvioPadraoProcMs(); }
            if (g != null) { gpuVals[i] = g.getMediaProcMs(); gpuErrs[i] = g.getDesvioPadraoProcMs(); }
        }

        List<PainelGraficoBarras.SerieBarras> series = List.of(
                new PainelGraficoBarras.SerieBarras("SerialCPU (1 thread)", COR_SERIAL, serialVals, serialErrs),
                new PainelGraficoBarras.SerieBarras("ParallelCPU (" + threadsCpu + " threads)", COR_PARALLEL_CPU, cpuVals, cpuErrs),
                new PainelGraficoBarras.SerieBarras("ParallelGPU (Kernel + Memória OpenCL)", COR_PARALLEL_GPU, gpuVals, gpuErrs)
        );

        return new PainelGraficoBarras(
                "Tempo de Processamento Puro (Excluindo Leitura em Disco)",
                "Isola o custo computacional da contagem em memória e da transferência/kernel OpenCL",
                "Conjunto de Dados (Ordem Crescente de Volume)",
                "Tempo de Processamento (ms)",
                categorias,
                series,
                " ms"
        );
    }

    private static PainelGraficoLinhas criarGraficoImpactoTamanho(RelatorioBenchmark relatorio) {
        List<String> datasets = extrairDatasets(relatorio.comparativoPrincipal);
        String[] rotulosX = new String[datasets.size()];
        double[] serialY = new double[datasets.size()];
        double[] cpuY = new double[datasets.size()];
        double[] gpuY = new double[datasets.size()];

        int threadsCpu = Math.max(2, relatorio.nucleosDisponiveis);

        for (int i = 0; i < datasets.size(); i++) {
            String ds = datasets.get(i);
            EstatisticaResumo s = buscar(relatorio.comparativoPrincipal, ds, "SerialCPU");
            EstatisticaResumo c = buscar(relatorio.comparativoPrincipal, ds, "ParallelCPU");
            EstatisticaResumo g = buscar(relatorio.comparativoPrincipal, ds, "ParallelGPU");

            String nomeCurto = ds.replace(".txt", "").replace("CorpusCombinado-5x", "Corpus 5x");
            double mb = (s != null) ? s.getTamanhoBytes() / (1024.0 * 1024.0) : 0.0;
            int palavras = (s != null) ? s.getTotalPalavrasTexto() : 0;
            rotulosX[i] = String.format(Locale.US, "%s\n%.2f MB (%dk pal.)", nomeCurto, mb, palavras / 1000);

            if (s != null) serialY[i] = s.getMediaTotalMs();
            if (c != null) cpuY[i] = c.getMediaTotalMs();
            if (g != null) gpuY[i] = g.getMediaTotalMs();
        }

        List<PainelGraficoLinhas.SerieLinhas> series = List.of(
                new PainelGraficoLinhas.SerieLinhas("SerialCPU (1 thread)", COR_SERIAL, serialY, false, true),
                new PainelGraficoLinhas.SerieLinhas("ParallelCPU (" + threadsCpu + " threads)", COR_PARALLEL_CPU, cpuY, false, true),
                new PainelGraficoLinhas.SerieLinhas("ParallelGPU (OpenCL)", COR_PARALLEL_GPU, gpuY, false, true)
        );

        return new PainelGraficoLinhas(
                "Impacto do Volume de Dados no Tempo Total de Execução",
                "Evolução do tempo médio total (ms) à medida que o tamanho do arquivo de entrada cresce",
                "Conjunto de Dados / Tamanho do Texto",
                "Tempo Médio Total (ms)",
                rotulosX,
                series,
                " ms"
        );
    }

    private static PainelGraficoLinhas criarGraficoEscalabilidadeThreads(RelatorioBenchmark relatorio) {
        List<Integer> threadsLista = extrairThreads(relatorio.escalabilidadeNucleos);
        List<String> datasets = extrairDatasets(relatorio.escalabilidadeNucleos);

        String[] rotulosX = new String[threadsLista.size()];
        for (int i = 0; i < threadsLista.size(); i++) {
            int t = threadsLista.get(i);
            rotulosX[i] = t + (t == 1 ? " thread" : " threads");
        }

        Color[] paleta = {COR_SERIAL, COR_PARALLEL_CPU, COR_PARALLEL_GPU, COR_ROXO};
        List<PainelGraficoLinhas.SerieLinhas> series = new ArrayList<>();

        for (int d = 0; d < datasets.size(); d++) {
            String ds = datasets.get(d);
            double[] valores = new double[threadsLista.size()];
            for (int tIdx = 0; tIdx < threadsLista.size(); tIdx++) {
                int t = threadsLista.get(tIdx);
                EstatisticaResumo est = buscarPorThreads(relatorio.escalabilidadeNucleos, ds, t);
                valores[tIdx] = (est != null) ? est.getMediaProcMs() : 0.0;
            }
            String nomeCurto = ds.replace(".txt", "").replace("CorpusCombinado-5x", "Corpus 5x (21 MB)");
            boolean mostrarRotulo = (d == datasets.size() - 1) || (d == 2);
            series.add(new PainelGraficoLinhas.SerieLinhas(
                    nomeCurto, paleta[d % paleta.length], valores, false, mostrarRotulo));
        }

        return new PainelGraficoLinhas(
                "Escalabilidade do ParallelCPU por Número de Threads",
                "Tempo médio de processamento (ms) variando o tamanho do pool de threads (CPU com "
                        + relatorio.nucleosDisponiveis + " núcleos lógicos)",
                "Número de Threads no ExecutorService",
                "Tempo de Processamento (ms)",
                rotulosX,
                series,
                " ms"
        );
    }

    private static PainelGraficoLinhas criarGraficoSpeedup(RelatorioBenchmark relatorio) {
        List<Integer> threadsLista = extrairThreads(relatorio.escalabilidadeNucleos);
        List<String> datasets = extrairDatasets(relatorio.escalabilidadeNucleos);

        String[] rotulosX = new String[threadsLista.size()];
        double[] speedupIdealLimitado = new double[threadsLista.size()];
        for (int i = 0; i < threadsLista.size(); i++) {
            int t = threadsLista.get(i);
            rotulosX[i] = t + (t == 1 ? " thread" : " threads");
            // Limite teórico considerando a quantidade real de núcleos da CPU do ambiente
            speedupIdealLimitado[i] = Math.min(t, relatorio.nucleosDisponiveis);
        }

        Color[] paleta = {COR_SERIAL, COR_PARALLEL_CPU, COR_PARALLEL_GPU, COR_ROXO};
        List<PainelGraficoLinhas.SerieLinhas> series = new ArrayList<>();

        // Linha de referência (teto de núcleos físicos/lógicos)
        series.add(new PainelGraficoLinhas.SerieLinhas(
                "Limite Teórico (" + relatorio.nucleosDisponiveis + " núcleos)",
                COR_CINZA, speedupIdealLimitado, true, false));

        for (int d = 0; d < datasets.size(); d++) {
            String ds = datasets.get(d);
            EstatisticaResumo baseline1t = buscarPorThreads(relatorio.escalabilidadeNucleos, ds, 1);
            double t1Proc = (baseline1t != null) ? baseline1t.getMediaProcMs() : 1.0;

            double[] speedups = new double[threadsLista.size()];
            for (int tIdx = 0; tIdx < threadsLista.size(); tIdx++) {
                int t = threadsLista.get(tIdx);
                EstatisticaResumo est = buscarPorThreads(relatorio.escalabilidadeNucleos, ds, t);
                double tpProc = (est != null && est.getMediaProcMs() > 0) ? est.getMediaProcMs() : t1Proc;
                speedups[tIdx] = t1Proc / tpProc;
            }
            String nomeCurto = ds.replace(".txt", "").replace("CorpusCombinado-5x", "Corpus 5x (21 MB)");
            boolean mostrarRotulo = (d == datasets.size() - 1);
            series.add(new PainelGraficoLinhas.SerieLinhas(
                    nomeCurto, paleta[d % paleta.length], speedups, false, mostrarRotulo));
        }

        return new PainelGraficoLinhas(
                "Speedup do ParallelCPU em Função do Número de Threads",
                "Speedup de processamento (T1 / Tp) comparado ao limite teórico de núcleos disponíveis",
                "Número de Threads no Pool",
                "Speedup (x)",
                rotulosX,
                series,
                "x"
        );
    }

    private static List<String> extrairDatasets(List<EstatisticaResumo> lista) {
        Set<String> set = new LinkedHashSet<>();
        for (EstatisticaResumo e : lista) {
            set.add(e.getDataset());
        }
        return new ArrayList<>(set);
    }

    private static List<Integer> extrairThreads(List<EstatisticaResumo> lista) {
        Set<Integer> set = new LinkedHashSet<>();
        for (EstatisticaResumo e : lista) {
            set.add(e.getNumThreads());
        }
        return new ArrayList<>(set);
    }

    private static EstatisticaResumo buscar(List<EstatisticaResumo> lista, String dataset, String algoritmo) {
        for (EstatisticaResumo e : lista) {
            if (e.getDataset().equals(dataset) && e.getAlgoritmo().equals(algoritmo)) {
                return e;
            }
        }
        return null;
    }

    private static EstatisticaResumo buscarPorThreads(List<EstatisticaResumo> lista, String dataset, int threads) {
        for (EstatisticaResumo e : lista) {
            if (e.getDataset().equals(dataset) && e.getNumThreads() == threads) {
                return e;
            }
        }
        return null;
    }
}
