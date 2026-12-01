package com.paralelismo.model;

import java.util.Locale;

/**
 * Representa o resultado de uma única execução de contagem de palavras.
 */
public class ResultadoContagem {
    private final String algoritmo;
    private final String dataset;
    private final long tamanhoBytes;
    private final int totalPalavrasTexto;
    private final String palavraBuscada;
    private final long ocorrencias;
    private final double tempoTotalMs;
    private final double tempoProcessamentoMs;
    private final int numThreads;
    private final int amostra;
    private final String dispositivo;

    public ResultadoContagem(
            String algoritmo,
            String dataset,
            long tamanhoBytes,
            int totalPalavrasTexto,
            String palavraBuscada,
            long ocorrencias,
            double tempoTotalMs,
            double tempoProcessamentoMs,
            int numThreads,
            int amostra,
            String dispositivo) {
        this.algoritmo = algoritmo;
        this.dataset = dataset;
        this.tamanhoBytes = tamanhoBytes;
        this.totalPalavrasTexto = totalPalavrasTexto;
        this.palavraBuscada = palavraBuscada;
        this.ocorrencias = ocorrencias;
        this.tempoTotalMs = tempoTotalMs;
        this.tempoProcessamentoMs = tempoProcessamentoMs;
        this.numThreads = numThreads;
        this.amostra = amostra;
        this.dispositivo = dispositivo;
    }

    public String getAlgoritmo() {
        return algoritmo;
    }

    public String getDataset() {
        return dataset;
    }

    public long getTamanhoBytes() {
        return tamanhoBytes;
    }

    public int getTotalPalavrasTexto() {
        return totalPalavrasTexto;
    }

    public String getPalavraBuscada() {
        return palavraBuscada;
    }

    public long getOcorrencias() {
        return ocorrencias;
    }

    public double getTempoTotalMs() {
        return tempoTotalMs;
    }

    public double getTempoProcessamentoMs() {
        return tempoProcessamentoMs;
    }

    public int getNumThreads() {
        return numThreads;
    }

    public int getAmostra() {
        return amostra;
    }

    public String getDispositivo() {
        return dispositivo;
    }

    /**
     * Formatação resumida conforme especificação do projeto.
     */
    public String formatarResumo() {
        return String.format(Locale.US, "%s: %d ocorrências em %.2f ms (processamento: %.2f ms | threads/unidades: %d)",
                algoritmo, ocorrencias, tempoTotalMs, tempoProcessamentoMs, numThreads);
    }

    @Override
    public String toString() {
        return formatarResumo();
    }
}
