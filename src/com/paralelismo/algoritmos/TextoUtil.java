package com.paralelismo.algoritmos;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

// Funcoes de apoio usadas pelas tres versoes (CPU serial, CPU paralela e OpenCL)
public final class TextoUtil {

    private TextoUtil() {
    }

    public static String lerArquivo(Path caminho) throws IOException {
        return Files.readString(caminho, StandardCharsets.UTF_8);
    }

    public static String normalizarMinusculas(String texto) {
        return texto.toLowerCase(Locale.ROOT);
    }

    // Mesma regra usada no kernel OpenCL (is_word_char), incluindo acentos Latin-1
    public static boolean ehCaracterePalavra(char c) {
        return (c >= 'a' && c <= 'z')
                || (c >= 'A' && c <= 'Z')
                || (c >= '0' && c <= '9')
                || (c >= 0x00C0 && c <= 0x00D6)
                || (c >= 0x00D8 && c <= 0x00F6)
                || (c >= 0x00F8 && c <= 0x00FF);
    }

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
}
