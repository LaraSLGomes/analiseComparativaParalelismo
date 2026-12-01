package com.paralelismo.algoritmos;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Utilitários compartilhados entre SerialCPU, ParallelCPU e ParallelGPU
 * para garantir definição rigorosamente idêntica de fronteiras de palavra.
 */
public final class TextoUtil {

    private TextoUtil() {
    }

    /**
     * Lê o arquivo UTF-8 completo como String.
     */
    public static String lerArquivo(Path caminho) throws IOException {
        return Files.readString(caminho, StandardCharsets.UTF_8);
    }

    /**
     * Normaliza o texto para minúsculas usando Locale.ROOT para consistência
     * entre implementações CPU e kernel OpenCL.
     */
    public static String normalizarMinusculas(String texto) {
        return texto.toLowerCase(Locale.ROOT);
    }

    /**
     * Define se um caractere (UTF-16 BMP) pertence a uma palavra:
     * letras ASCII, dígitos ASCII e letras acentuadas Latin-1 (ex.: á, é, í, ó, ú, ñ, ç).
     * Esta exata mesma regra é replicada no kernel OpenCL (is_word_char).
     */
    public static boolean ehCaracterePalavra(char c) {
        return (c >= 'a' && c <= 'z')
                || (c >= 'A' && c <= 'Z')
                || (c >= '0' && c <= '9')
                || (c >= 0x00C0 && c <= 0x00D6)
                || (c >= 0x00D8 && c <= 0x00F6)
                || (c >= 0x00F8 && c <= 0x00FF);
    }

    /**
     * Conta o total de palavras presentes no texto usando a mesma definição de palavra.
     */
    public static int contarTotalPalavras(String texto) {
        int total = 0;
        boolean dentroPalavra = false;
        int len = texto.length();
        for (int i = 0; i < len; i++) {
            if (ehCaracterePalavra(texto.charAt(i))) {
                if (!dentroPalavra) {
                    total++;
                    dentroPalavra = true;
                }
            } else {
                dentroPalavra = false;
            }
        }
        return total;
    }

    /**
     * Conta ocorrências exatas da palavra alvo em uma fatia [inicio, fim) do texto.
     * Como cada posição de início de palavra é avaliada de forma independente,
     * o particionamento entre threads/work-items não quebra palavras nas fronteiras.
     */
    public static long contarOcorrenciasNaFaixa(char[] texto, char[] palavraAlvo, int inicio, int fim) {
        int textLen = texto.length;
        int wordLen = palavraAlvo.length;
        if (wordLen == 0 || textLen < wordLen) {
            return 0;
        }
        int limite = Math.min(fim, textLen - wordLen + 1);
        long contagem = 0;

        for (int i = inicio; i < limite; i++) {
            // Verifica fronteira esquerda: início do texto ou caractere anterior não-palavra
            if (i > 0 && ehCaracterePalavra(texto[i - 1])) {
                continue;
            }
            // Verifica fronteira direita: fim do texto ou caractere posterior não-palavra
            int posFim = i + wordLen;
            if (posFim < textLen && ehCaracterePalavra(texto[posFim])) {
                continue;
            }
            // Compara caractere a caractere com a palavra alvo
            boolean match = true;
            for (int k = 0; k < wordLen; k++) {
                if (texto[i + k] != palavraAlvo[k]) {
                    match = false;
                    break;
                }
            }
            if (match) {
                contagem++;
            }
        }
        return contagem;
    }
}
