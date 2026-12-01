package com.paralelismo.algoritmos;

import com.paralelismo.model.ResultadoContagem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Implementação serial na CPU (SerialCPU):
 * utiliza um loop simples sequencial para iterar sobre cada palavra do texto
 * e contabilizar as ocorrências exatas da palavra buscada (case-insensitive).
 */
public class SerialCPU {

    /**
     * Executa a contagem serial de ocorrências de uma palavra em um arquivo de texto.
     *
     * @param caminhoArquivo caminho do arquivo .txt de entrada
     * @param palavra        palavra a ser contabilizada
     * @return resultado contendo contagem e tempos de execução
     */
    public static ResultadoContagem executar(Path caminhoArquivo, String palavra) throws IOException {
        return executar(caminhoArquivo, palavra, 1);
    }

    /**
     * Executa a contagem serial identificando o número da amostra.
     */
    public static ResultadoContagem executar(Path caminhoArquivo, String palavra, int amostra) throws IOException {
        if (palavra == null || palavra.trim().isEmpty()) {
            throw new IllegalArgumentException("A palavra de busca não pode ser vazia.");
        }

        long inicioTotal = System.nanoTime();

        long tamanhoBytes = Files.size(caminhoArquivo);
        String conteudo = TextoUtil.lerArquivo(caminhoArquivo);
        String textoNorm = TextoUtil.normalizarMinusculas(conteudo);
        String alvoNorm = TextoUtil.normalizarMinusculas(palavra.trim());

        char[] textoChars = textoNorm.toCharArray();
        char[] alvoChars = alvoNorm.toCharArray();

        long inicioProc = System.nanoTime();
        long[] stats = contarPalavrasSerial(textoChars, alvoChars);
        long fimProc = System.nanoTime();

        long fimTotal = System.nanoTime();

        long ocorrencias = stats[0];
        int totalPalavras = (int) stats[1];

        double tempoTotalMs = (fimTotal - inicioTotal) / 1_000_000.0;
        double tempoProcMs = (fimProc - inicioProc) / 1_000_000.0;

        return new ResultadoContagem(
                "SerialCPU",
                caminhoArquivo.getFileName().toString(),
                tamanhoBytes,
                totalPalavras,
                palavra.trim(),
                ocorrencias,
                tempoTotalMs,
                tempoProcMs,
                1,
                amostra,
                "CPU (1 thread)"
        );
    }

    /**
     * Loop simples que percorre sequencialmente cada palavra do texto,
     * comparando-a com a palavra alvo.
     *
     * @return vetor [ocorrencias, totalPalavras]
     */
    public static long[] contarPalavrasSerial(char[] textoChars, char[] alvoChars) {
        int len = textoChars.length;
        int wordLen = alvoChars.length;
        long ocorrencias = 0;
        long totalPalavras = 0;

        int i = 0;
        while (i < len) {
            // Ignora delimitadores (espaços, pontuação, quebras de linha)
            while (i < len && !TextoUtil.ehCaracterePalavra(textoChars[i])) {
                i++;
            }
            if (i >= len) {
                break;
            }
            int inicioPalavra = i;
            // Percorre todos os caracteres da palavra atual
            while (i < len && TextoUtil.ehCaracterePalavra(textoChars[i])) {
                i++;
            }
            totalPalavras++;

            int tamanhoPalavra = i - inicioPalavra;
            if (tamanhoPalavra == wordLen) {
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
