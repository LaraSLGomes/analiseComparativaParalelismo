package com.paralelismo.benchmark;

import com.paralelismo.model.EstatisticaResumo;
import com.paralelismo.model.ResultadoContagem;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * Exporta resultados brutos e estatísticas consolidadas em arquivos CSV
 * padronizados (UTF-8, separador vírgula, ponto decimal) para análise posterior.
 */
public class ExportadorCSV {

    public static void exportarDetalhados(Path arquivoDestino, List<ResultadoContagem> resultados) throws IOException {
        Files.createDirectories(arquivoDestino.getParent());
        try (BufferedWriter writer = Files.newBufferedWriter(arquivoDestino, StandardCharsets.UTF_8)) {
            writer.write("dataset,tamanho_bytes,total_palavras,palavra_buscada,algoritmo,num_threads_ou_cus,amostra,ocorrencias,tempo_total_ms,tempo_processamento_ms,dispositivo");
            writer.newLine();
            for (ResultadoContagem r : resultados) {
                writer.write(String.format(Locale.US,
                        "%s,%d,%d,%s,%s,%d,%d,%d,%.4f,%.4f,\"%s\"",
                        escapar(r.getDataset()),
                        r.getTamanhoBytes(),
                        r.getTotalPalavrasTexto(),
                        escapar(r.getPalavraBuscada()),
                        escapar(r.getAlgoritmo()),
                        r.getNumThreads(),
                        r.getAmostra(),
                        r.getOcorrencias(),
                        r.getTempoTotalMs(),
                        r.getTempoProcessamentoMs(),
                        r.getDispositivo().replace("\"", "'")
                ));
                writer.newLine();
            }
        }
    }

    public static void exportarEstatisticas(Path arquivoDestino, List<EstatisticaResumo> estatisticas) throws IOException {
        Files.createDirectories(arquivoDestino.getParent());
        try (BufferedWriter writer = Files.newBufferedWriter(arquivoDestino, StandardCharsets.UTF_8)) {
            writer.write("dataset,tamanho_bytes,total_palavras,palavra_buscada,algoritmo,num_threads_ou_cus,num_amostras,ocorrencias,media_total_ms,mediana_total_ms,desvio_padrao_total_ms,min_total_ms,max_total_ms,media_proc_ms,desvio_padrao_proc_ms,speedup,eficiencia");
            writer.newLine();
            for (EstatisticaResumo e : estatisticas) {
                writer.write(String.format(Locale.US,
                        "%s,%d,%d,%s,%s,%d,%d,%d,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f",
                        escapar(e.getDataset()),
                        e.getTamanhoBytes(),
                        e.getTotalPalavrasTexto(),
                        escapar(e.getPalavraBuscada()),
                        escapar(e.getAlgoritmo()),
                        e.getNumThreads(),
                        e.getNumAmostras(),
                        e.getOcorrencias(),
                        e.getMediaTotalMs(),
                        e.getMedianaTotalMs(),
                        e.getDesvioPadraoTotalMs(),
                        e.getMinimoTotalMs(),
                        e.getMaximoTotalMs(),
                        e.getMediaProcMs(),
                        e.getDesvioPadraoProcMs(),
                        e.getSpeedup(),
                        e.getEficiencia()
                ));
                writer.newLine();
            }
        }
    }

    private static String escapar(String s) {
        if (s == null) return "";
        return s.replace(",", ";");
    }
}
