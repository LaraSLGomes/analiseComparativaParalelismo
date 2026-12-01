package com.paralelismo.benchmark;

import com.paralelismo.algoritmos.ParallelCPU;
import com.paralelismo.algoritmos.ParallelGPU;
import com.paralelismo.algoritmos.SerialCPU;
import com.paralelismo.model.EstatisticaResumo;
import com.paralelismo.model.ResultadoContagem;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Framework de testes comparativos que executa os três algoritmos
 * (SerialCPU, ParallelCPU e ParallelGPU) sobre múltiplos textos e configurações
 * de núcleos, coleta estatísticas com warm-up e exporta os resultados em CSV.
 */
public class FrameworkBenchmark {

    public static class CenarioTeste {
        public final String nomeExibicao;
        public final Path arquivo;
        public final String palavra;
        public final boolean temporario;

        public CenarioTeste(String nomeExibicao, Path arquivo, String palavra, boolean temporario) {
            this.nomeExibicao = nomeExibicao;
            this.arquivo = arquivo;
            this.palavra = palavra;
            this.temporario = temporario;
        }
    }

    public static class RelatorioBenchmark {
        public final List<ResultadoContagem> todosDetalhados = new ArrayList<>();
        public final List<EstatisticaResumo> comparativoPrincipal = new ArrayList<>();
        public final List<EstatisticaResumo> escalabilidadeNucleos = new ArrayList<>();
        public final List<EstatisticaResumo> granularidadeOpenCL = new ArrayList<>();
        public final int nucleosDisponiveis = Runtime.getRuntime().availableProcessors();
        public String dispositivoOpenCL = "";
        public String plataformaOpenCL = "";
        public double tempoInitOpenCLMs = 0.0;
    }

    private final int numWarmup;
    private final int numAmostras;
    private final int[] configuracoesThreads;
    private final int[] configuracoesWorkItems;

    public FrameworkBenchmark() {
        this(3, 5, new int[]{1, 2, 4, 8, 16}, new int[]{64, 256, 1024, 2048, 8192});
    }

    public FrameworkBenchmark(int numWarmup, int numAmostras, int[] configuracoesThreads, int[] configuracoesWorkItems) {
        this.numWarmup = numWarmup;
        this.numAmostras = numAmostras;
        this.configuracoesThreads = configuracoesThreads;
        this.configuracoesWorkItems = configuracoesWorkItems;
    }

    /**
     * Executa toda a bateria experimental utilizando os arquivos da pasta Amostras
     * mais um corpus ampliado (5x) gerado dinamicamente para avaliar grandes volumes.
     */
    public RelatorioBenchmark executarBateriaCompleta(Path pastaAmostras, Path pastaResultados) throws IOException {
        RelatorioBenchmark relatorio = new RelatorioBenchmark();

        // Inicializa OpenCL previamente para capturar metadados e tempo de compilação do kernel
        ParallelGPU.inicializarOpenCL();
        relatorio.dispositivoOpenCL = ParallelGPU.getNomeDispositivo() + " (" + ParallelGPU.getTipoDispositivo() + ")";
        relatorio.plataformaOpenCL = ParallelGPU.getNomePlataforma();
        relatorio.tempoInitOpenCLMs = ParallelGPU.getTempoInicializacaoOpenCLMs();

        System.out.println("=================================================================");
        System.out.println("   ANÁLISE COMPARATIVA DE ALGORITMOS COM USO DE PARALELISMO");
        System.out.println("=================================================================");
        System.out.printf(Locale.US, "Núcleos lógicos da CPU : %d%n", relatorio.nucleosDisponiveis);
        System.out.printf(Locale.US, "Plataforma OpenCL      : %s%n", relatorio.plataformaOpenCL);
        System.out.printf(Locale.US, "Dispositivo OpenCL     : %s (%d compute units)%n",
                relatorio.dispositivoOpenCL, ParallelGPU.getUnidadesComputacao());
        System.out.printf(Locale.US, "Compilação OpenCL (1x) : %.2f ms%n", relatorio.tempoInitOpenCLMs);
        System.out.printf(Locale.US, "Protocolo              : %d warm-up + %d amostras medidas%n", numWarmup, numAmostras);
        System.out.println("-----------------------------------------------------------------");

        Path dracula = pastaAmostras.resolve("Dracula-165307.txt");
        Path mobyDick = pastaAmostras.resolve("MobyDick-217452.txt");
        Path donQuixote = pastaAmostras.resolve("DonQuixote-388208.txt");

        // Gera corpus ampliado (5x a soma dos três livros -> ~22 MB) temporariamente
        Path corpusAmpliado = pastaResultados.resolve("CorpusCombinado-5x.txt");
        Files.createDirectories(pastaResultados);
        gerarCorpusCombinado(List.of(dracula, mobyDick, donQuixote), 5, corpusAmpliado);

        List<CenarioTeste> cenarios = List.of(
                new CenarioTeste("Dracula-165307.txt", dracula, "dracula", false),
                new CenarioTeste("MobyDick-217452.txt", mobyDick, "whale", false),
                new CenarioTeste("DonQuixote-388208.txt", donQuixote, "quijote", false),
                new CenarioTeste("CorpusCombinado-5x.txt", corpusAmpliado, "no", true)
        );

        int threadsPadrao = Math.max(2, relatorio.nucleosDisponiveis);

        try {
            Map<String, Double> baselineSerialPorDataset = new LinkedHashMap<>();

            // 1) Comparativo principal: SerialCPU vs ParallelCPU (nucleos disponíveis) vs ParallelGPU
            System.out.println("\n[FASE 1] Comparativo Principal: SerialCPU vs ParallelCPU vs ParallelGPU");
            for (CenarioTeste cenario : cenarios) {
                System.out.printf(Locale.US, "\n>>> Dataset: %s (%.2f MB) | Palavra: \"%s\"%n",
                        cenario.nomeExibicao,
                        Files.size(cenario.arquivo) / (1024.0 * 1024.0),
                        cenario.palavra);

                // Warm-up
                for (int w = 0; w < numWarmup; w++) {
                    SerialCPU.executar(cenario.arquivo, cenario.palavra, 0);
                    ParallelCPU.executar(cenario.arquivo, cenario.palavra, threadsPadrao, 0);
                    ParallelGPU.executar(cenario.arquivo, cenario.palavra, 2048, 0);
                }

                // Amostras SerialCPU
                List<ResultadoContagem> amostrasSerial = new ArrayList<>();
                for (int a = 1; a <= numAmostras; a++) {
                    ResultadoContagem r = SerialCPU.executar(cenario.arquivo, cenario.palavra, a);
                    amostrasSerial.add(r);
                    relatorio.todosDetalhados.add(r);
                }
                EstatisticaResumo estSerial = EstatisticaResumo.calcular(amostrasSerial);
                estSerial.calcularSpeedupEEficiencia(estSerial.getMediaTotalMs());
                baselineSerialPorDataset.put(cenario.nomeExibicao, estSerial.getMediaTotalMs());
                relatorio.comparativoPrincipal.add(estSerial);

                // Amostras ParallelCPU
                List<ResultadoContagem> amostrasParCPU = new ArrayList<>();
                for (int a = 1; a <= numAmostras; a++) {
                    ResultadoContagem r = ParallelCPU.executar(cenario.arquivo, cenario.palavra, threadsPadrao, a);
                    amostrasParCPU.add(r);
                    relatorio.todosDetalhados.add(r);
                }
                EstatisticaResumo estParCPU = EstatisticaResumo.calcular(amostrasParCPU);
                estParCPU.calcularSpeedupEEficiencia(estSerial.getMediaTotalMs());
                relatorio.comparativoPrincipal.add(estParCPU);

                // Amostras ParallelGPU
                List<ResultadoContagem> amostrasParGPU = new ArrayList<>();
                for (int a = 1; a <= numAmostras; a++) {
                    ResultadoContagem r = ParallelGPU.executar(cenario.arquivo, cenario.palavra, 2048, a);
                    amostrasParGPU.add(r);
                    relatorio.todosDetalhados.add(r);
                }
                EstatisticaResumo estParGPU = EstatisticaResumo.calcular(amostrasParGPU);
                estParGPU.calcularSpeedupEEficiencia(estSerial.getMediaTotalMs());
                relatorio.comparativoPrincipal.add(estParGPU);

                // Validação rigorosa de consistência entre os três algoritmos
                if (estSerial.getOcorrencias() != estParCPU.getOcorrencias()
                        || estSerial.getOcorrencias() != estParGPU.getOcorrencias()) {
                    throw new IllegalStateException(String.format(
                            "Divergência de contagem em %s! Serial=%d, ParallelCPU=%d, ParallelGPU=%d",
                            cenario.nomeExibicao,
                            estSerial.getOcorrencias(),
                            estParCPU.getOcorrencias(),
                            estParGPU.getOcorrencias()));
                }

                System.out.printf(Locale.US, "  SerialCPU   : %d ocorrências | média %.2f ms (± %.2f ms) | proc %.2f ms%n",
                        estSerial.getOcorrencias(), estSerial.getMediaTotalMs(),
                        estSerial.getDesvioPadraoTotalMs(), estSerial.getMediaProcMs());
                System.out.printf(Locale.US, "  ParallelCPU : %d ocorrências | média %.2f ms (± %.2f ms) | proc %.2f ms | speedup %.2fx (%d threads)%n",
                        estParCPU.getOcorrencias(), estParCPU.getMediaTotalMs(),
                        estParCPU.getDesvioPadraoTotalMs(), estParCPU.getMediaProcMs(),
                        estParCPU.getSpeedup(), threadsPadrao);
                System.out.printf(Locale.US, "  ParallelGPU : %d ocorrências | média %.2f ms (± %.2f ms) | proc %.2f ms | speedup %.2fx%n",
                        estParGPU.getOcorrencias(), estParGPU.getMediaTotalMs(),
                        estParGPU.getDesvioPadraoTotalMs(), estParGPU.getMediaProcMs(),
                        estParGPU.getSpeedup());
            }

            // 2) Investigação de escalabilidade com variação do número de threads/núcleos (Objetivo 3)
            System.out.println("\n[FASE 2] Escalabilidade ParallelCPU por Número de Threads (1, 2, 4, 8, 16)");
            for (CenarioTeste cenario : cenarios) {
                double baselineSerial = baselineSerialPorDataset.get(cenario.nomeExibicao);
                System.out.printf(Locale.US, "\n>>> Escalabilidade em %s (baseline SerialCPU = %.2f ms):%n",
                        cenario.nomeExibicao, baselineSerial);

                for (int t : configuracoesThreads) {
                    // Warm-up rápido por configuração
                    ParallelCPU.executar(cenario.arquivo, cenario.palavra, t, 0);

                    List<ResultadoContagem> amostras = new ArrayList<>();
                    for (int a = 1; a <= numAmostras; a++) {
                        ResultadoContagem r = ParallelCPU.executar(cenario.arquivo, cenario.palavra, t, a);
                        amostras.add(r);
                    }
                    EstatisticaResumo est = EstatisticaResumo.calcular(amostras);
                    est.calcularSpeedupEEficiencia(baselineSerial);
                    relatorio.escalabilidadeNucleos.add(est);

                    System.out.printf(Locale.US, "  %2d thread(s): média %.2f ms (± %.2f ms) | proc %.2f ms | speedup %.2fx | eficiência %.1f%%%n",
                            t, est.getMediaTotalMs(), est.getDesvioPadraoTotalMs(),
                            est.getMediaProcMs(), est.getSpeedup(), est.getEficiencia() * 100.0);
                }
            }

            // 3) Investigação de granularidade OpenCL (work-items) no maior dataset
            CenarioTeste maiorCenario = cenarios.get(cenarios.size() - 1);
            double baselineMaior = baselineSerialPorDataset.get(maiorCenario.nomeExibicao);
            System.out.printf(Locale.US, "\n[FASE 3] Granularidade OpenCL (Work-Items) em %s%n", maiorCenario.nomeExibicao);
            for (int wi : configuracoesWorkItems) {
                ParallelGPU.executar(maiorCenario.arquivo, maiorCenario.palavra, wi, 0);
                List<ResultadoContagem> amostras = new ArrayList<>();
                for (int a = 1; a <= numAmostras; a++) {
                    ResultadoContagem r = ParallelGPU.executar(maiorCenario.arquivo, maiorCenario.palavra, wi, a);
                    // Armazena quantidade de work-items no campo numThreads para o CSV específico
                    amostras.add(new ResultadoContagem(
                            "ParallelGPU-" + wi + "wi",
                            r.getDataset(),
                            r.getTamanhoBytes(),
                            r.getTotalPalavrasTexto(),
                            r.getPalavraBuscada(),
                            r.getOcorrencias(),
                            r.getTempoTotalMs(),
                            r.getTempoProcessamentoMs(),
                            wi,
                            a,
                            r.getDispositivo()
                    ));
                }
                EstatisticaResumo est = EstatisticaResumo.calcular(amostras);
                est.calcularSpeedupEEficiencia(baselineMaior);
                relatorio.granularidadeOpenCL.add(est);
                System.out.printf(Locale.US, "  %5d work-items: média %.2f ms (± %.2f ms) | kernel+mem %.2f ms%n",
                        wi, est.getMediaTotalMs(), est.getDesvioPadraoTotalMs(), est.getMediaProcMs());
            }

            // Exportação dos arquivos CSV (Objetivo 4)
            Path csvDetalhados = pastaResultados.resolve("resultados_detalhados.csv");
            Path csvEstatisticas = pastaResultados.resolve("resultados_estatisticas.csv");
            Path csvEscalabilidade = pastaResultados.resolve("resultados_escalabilidade_nucleos.csv");
            Path csvOpenCL = pastaResultados.resolve("resultados_opencl_workitems.csv");

            ExportadorCSV.exportarDetalhados(csvDetalhados, relatorio.todosDetalhados);
            ExportadorCSV.exportarEstatisticas(csvEstatisticas, relatorio.comparativoPrincipal);
            ExportadorCSV.exportarEstatisticas(csvEscalabilidade, relatorio.escalabilidadeNucleos);
            ExportadorCSV.exportarEstatisticas(csvOpenCL, relatorio.granularidadeOpenCL);

            System.out.println("\n[CSV] Arquivos exportados com sucesso em: " + pastaResultados.toAbsolutePath());
        } finally {
            // Remove o arquivo temporário grande para não poluir o repositório Git
            Files.deleteIfExists(corpusAmpliado);
        }

        return relatorio;
    }

    private void gerarCorpusCombinado(List<Path> arquivos, int repeticoes, Path destino) throws IOException {
        StringBuilder sb = new StringBuilder();
        for (Path p : arquivos) {
            sb.append(Files.readString(p, StandardCharsets.UTF_8)).append("\n");
        }
        String bloco = sb.toString();
        try (BufferedWriter w = Files.newBufferedWriter(destino, StandardCharsets.UTF_8)) {
            for (int i = 0; i < repeticoes; i++) {
                w.write(bloco);
            }
        }
    }
}
