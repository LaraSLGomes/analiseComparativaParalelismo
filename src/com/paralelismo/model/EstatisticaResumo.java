package com.paralelismo.model;

import java.util.Arrays;
import java.util.List;

// Resumo estatistico de varias repeticoes (media, mediana, desvio padrao, speedup e eficiencia)
public class EstatisticaResumo {
    private final String algoritmo;
    private final String dataset;
    private final long tamanhoBytes;
    private final int totalPalavrasTexto;
    private final String palavraBuscada;
    private final long ocorrencias;
    private final int numThreads;
    private final int numAmostras;
    private final double mediaTotalMs;
    private final double medianaTotalMs;
    private final double desvioPadraoTotalMs;
    private final double minimoTotalMs;
    private final double maximoTotalMs;
    private final double mediaProcMs;
    private final double desvioPadraoProcMs;
    private double speedup;
    private double eficiencia;

    public EstatisticaResumo(
            String algoritmo,
            String dataset,
            long tamanhoBytes,
            int totalPalavrasTexto,
            String palavraBuscada,
            long ocorrencias,
            int numThreads,
            int numAmostras,
            double mediaTotalMs,
            double medianaTotalMs,
            double desvioPadraoTotalMs,
            double minimoTotalMs,
            double maximoTotalMs,
            double mediaProcMs,
            double desvioPadraoProcMs) {
        this.algoritmo = algoritmo;
        this.dataset = dataset;
        this.tamanhoBytes = tamanhoBytes;
        this.totalPalavrasTexto = totalPalavrasTexto;
        this.palavraBuscada = palavraBuscada;
        this.ocorrencias = ocorrencias;
        this.numThreads = numThreads;
        this.numAmostras = numAmostras;
        this.mediaTotalMs = mediaTotalMs;
        this.medianaTotalMs = medianaTotalMs;
        this.desvioPadraoTotalMs = desvioPadraoTotalMs;
        this.minimoTotalMs = minimoTotalMs;
        this.maximoTotalMs = maximoTotalMs;
        this.mediaProcMs = mediaProcMs;
        this.desvioPadraoProcMs = desvioPadraoProcMs;
        this.speedup = 1.0;
        this.eficiencia = 1.0;
    }

    public static EstatisticaResumo calcular(List<ResultadoContagem> amostras) {
        if (amostras == null || amostras.isEmpty()) {
            throw new IllegalArgumentException("Lista de amostras não pode ser vazia.");
        }
        ResultadoContagem ref = amostras.get(0);
        int n = amostras.size();
        double[] totais = new double[n];
        double[] procs = new double[n];

        double somaTotal = 0.0;
        double somaProc = 0.0;
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;

        for (int i = 0; i < n; i++) {
            double t = amostras.get(i).getTempoTotalMs();
            double p = amostras.get(i).getTempoProcessamentoMs();
            totais[i] = t;
            procs[i] = p;
            somaTotal += t;
            somaProc += p;
            if (t < min) min = t;
            if (t > max) max = t;
        }

        double mediaTotal = somaTotal / n;
        double mediaProc = somaProc / n;

        double varTotal = 0.0;
        double varProc = 0.0;
        for (int i = 0; i < n; i++) {
            double dt = totais[i] - mediaTotal;
            double dp = procs[i] - mediaProc;
            varTotal += dt * dt;
            varProc += dp * dp;
        }
        double dpTotal = (n > 1) ? Math.sqrt(varTotal / (n - 1)) : 0.0;
        double dpProc = (n > 1) ? Math.sqrt(varProc / (n - 1)) : 0.0;

        Arrays.sort(totais);
        double mediana = (n % 2 == 0)
                ? (totais[n / 2 - 1] + totais[n / 2]) / 2.0
                : totais[n / 2];

        return new EstatisticaResumo(
                ref.getAlgoritmo(),
                ref.getDataset(),
                ref.getTamanhoBytes(),
                ref.getTotalPalavrasTexto(),
                ref.getPalavraBuscada(),
                ref.getOcorrencias(),
                ref.getNumThreads(),
                n,
                mediaTotal,
                mediana,
                dpTotal,
                min,
                max,
                mediaProc,
                dpProc
        );
    }

    public void calcularSpeedupEEficiencia(double tempoBaselineSerialMs) {
        if (mediaTotalMs > 0 && tempoBaselineSerialMs > 0) {
            this.speedup = tempoBaselineSerialMs / mediaTotalMs;
            int divisor = Math.max(1, numThreads);
            this.eficiencia = this.speedup / divisor;
        }
    }

    public String getAlgoritmo() { return algoritmo; }
    public String getDataset() { return dataset; }
    public long getTamanhoBytes() { return tamanhoBytes; }
    public int getTotalPalavrasTexto() { return totalPalavrasTexto; }
    public String getPalavraBuscada() { return palavraBuscada; }
    public long getOcorrencias() { return ocorrencias; }
    public int getNumThreads() { return numThreads; }
    public int getNumAmostras() { return numAmostras; }
    public double getMediaTotalMs() { return mediaTotalMs; }
    public double getMedianaTotalMs() { return medianaTotalMs; }
    public double getDesvioPadraoTotalMs() { return desvioPadraoTotalMs; }
    public double getMinimoTotalMs() { return minimoTotalMs; }
    public double getMaximoTotalMs() { return maximoTotalMs; }
    public double getMediaProcMs() { return mediaProcMs; }
    public double getDesvioPadraoProcMs() { return desvioPadraoProcMs; }
    public double getSpeedup() { return speedup; }
    public double getEficiencia() { return eficiencia; }
}
