package com.paralelismo.algoritmos;

import com.paralelismo.model.ResultadoContagem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Implementação paralela na CPU (ParallelCPU):
 * utiliza um pool de threads (ExecutorService) para particionar o texto em blocos
 * alinhados a fronteiras de palavras e contar ocorrências em paralelo.
 */
public class ParallelCPU {

    /**
     * Executa utilizando todos os núcleos lógicos disponíveis na máquina.
     */
    public static ResultadoContagem executar(Path caminhoArquivo, String palavra) throws IOException {
        return executar(caminhoArquivo, palavra, Runtime.getRuntime().availableProcessors(), 1);
    }

    /**
     * Executa configurando explicitamente a quantidade de threads/núcleos.
     */
    public static ResultadoContagem executar(Path caminhoArquivo, String palavra, int numThreads) throws IOException {
        return executar(caminhoArquivo, palavra, numThreads, 1);
    }

    /**
     * Executa a contagem paralela em CPU especificando o número de threads e o índice da amostra.
     *
     * @param caminhoArquivo caminho do arquivo .txt de entrada
     * @param palavra        palavra a ser contabilizada
     * @param numThreads     número de threads no pool
     * @param amostra        identificador da execução (amostra)
     * @return resultado com contagem e métricas de tempo
     */
    public static ResultadoContagem executar(Path caminhoArquivo, String palavra, int numThreads, int amostra)
            throws IOException {
        if (palavra == null || palavra.trim().isEmpty()) {
            throw new IllegalArgumentException("A palavra de busca não pode ser vazia.");
        }
        int threads = Math.max(1, numThreads);

        long inicioTotal = System.nanoTime();

        long tamanhoBytes = Files.size(caminhoArquivo);
        String conteudo = TextoUtil.lerArquivo(caminhoArquivo);
        String textoNorm = TextoUtil.normalizarMinusculas(conteudo);
        String alvoNorm = TextoUtil.normalizarMinusculas(palavra.trim());

        char[] textoChars = textoNorm.toCharArray();
        char[] alvoChars = alvoNorm.toCharArray();

        long inicioProc = System.nanoTime();
        long[] stats = contarPalavrasParalelo(textoChars, alvoChars, threads);
        long fimProc = System.nanoTime();

        long fimTotal = System.nanoTime();

        long ocorrencias = stats[0];
        int totalPalavras = (int) stats[1];

        double tempoTotalMs = (fimTotal - inicioTotal) / 1_000_000.0;
        double tempoProcMs = (fimProc - inicioProc) / 1_000_000.0;

        return new ResultadoContagem(
                "ParallelCPU",
                caminhoArquivo.getFileName().toString(),
                tamanhoBytes,
                totalPalavras,
                palavra.trim(),
                ocorrencias,
                tempoTotalMs,
                tempoProcMs,
                threads,
                amostra,
                "CPU (" + threads + " threads)"
        );
    }

    /**
     * Divide o vetor de caracteres em partições respeitando fronteiras de palavras
     * e distribui a contagem em um pool fixo de threads.
     *
     * @return vetor [ocorrencias, totalPalavras]
     */
    public static long[] contarPalavrasParalelo(char[] textoChars, char[] alvoChars, int numThreads) {
        int len = textoChars.length;
        if (len == 0 || alvoChars.length == 0) {
            return new long[]{0, 0};
        }

        // Calcula pontos de corte alinhados fora de palavras para não dividir tokens ao meio
        int[] limites = calcularParticoesAlinhadas(textoChars, numThreads);
        int particoesAtivas = limites.length - 1;

        ExecutorService pool = Executors.newFixedThreadPool(particoesAtivas);
        List<Callable<long[]>> tarefas = new ArrayList<>(particoesAtivas);

        for (int p = 0; p < particoesAtivas; p++) {
            final int inicio = limites[p];
            final int fim = limites[p + 1];
            tarefas.add(() -> contarNaParticao(textoChars, alvoChars, inicio, fim));
        }

        long totalOcorrencias = 0;
        long totalPalavras = 0;

        try {
            List<Future<long[]>> resultados = pool.invokeAll(tarefas);
            for (Future<long[]> f : resultados) {
                long[] parcial = f.get();
                totalOcorrencias += parcial[0];
                totalPalavras += parcial[1];
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Execução paralela interrompida.", e);
        } catch (ExecutionException e) {
            throw new RuntimeException("Erro durante contagem paralela na CPU.", e.getCause());
        } finally {
            pool.shutdown();
        }

        return new long[]{totalOcorrencias, totalPalavras};
    }

    /**
     * Calcula intervalos [limites[i], limites[i+1]) que nunca cortam uma palavra ao meio.
     */
    private static int[] calcularParticoesAlinhadas(char[] textoChars, int numThreads) {
        int len = textoChars.length;
        int blocos = Math.min(numThreads, Math.max(1, len / 64));
        int[] pontos = new int[blocos + 1];
        pontos[0] = 0;
        pontos[blocos] = len;

        int tamanhoBase = len / blocos;
        for (int i = 1; i < blocos; i++) {
            int corte = Math.max(pontos[i - 1], i * tamanhoBase);
            // Avança até sair de dentro de uma palavra, se necessário
            while (corte < len && TextoUtil.ehCaracterePalavra(textoChars[corte])) {
                corte++;
            }
            pontos[i] = corte;
        }
        return pontos;
    }

    /**
     * Loop de contagem dentro de uma partição [inicio, fim) atribuída a uma thread.
     */
    private static long[] contarNaParticao(char[] textoChars, char[] alvoChars, int inicio, int fim) {
        int wordLen = alvoChars.length;
        long ocorrencias = 0;
        long totalPalavras = 0;

        int i = inicio;
        while (i < fim) {
            while (i < fim && !TextoUtil.ehCaracterePalavra(textoChars[i])) {
                i++;
            }
            if (i >= fim) {
                break;
            }
            int inicioPalavra = i;
            while (i < fim && TextoUtil.ehCaracterePalavra(textoChars[i])) {
                i++;
            }
            totalPalavras++;

            if ((i - inicioPalavra) == wordLen) {
                boolean igual = true;
                for (int k = 0; k < wordLen; k++) {
                    if (textoChars[inicioPalavra + k] != alvoChars[k]) {
                        igual = false;
                        break;
                    }
                }
                if (igual) {
                    ocorrencias++;
                }
            }
        }
        return new long[]{ocorrencias, totalPalavras};
    }
}
