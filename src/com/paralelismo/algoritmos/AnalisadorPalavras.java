package com.paralelismo.algoritmos;

import com.paralelismo.model.ResultadoContagem;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Fachada principal expondo os três métodos solicitados com os nomes exatos:
 * SerialCPU, ParallelCPU e ParallelGPU.
 */
public class AnalisadorPalavras {

    /**
     * Versão serial na CPU: itera sequencialmente sobre cada palavra do texto.
     */
    public ResultadoContagem SerialCPU(Path arquivoTxt, String palavra) throws IOException {
        return SerialCPU.executar(arquivoTxt, palavra);
    }

    /**
     * Versão paralela na CPU: usa pool de threads com os núcleos disponíveis na máquina.
     */
    public ResultadoContagem ParallelCPU(Path arquivoTxt, String palavra) throws IOException {
        return ParallelCPU.executar(arquivoTxt, palavra);
    }

    /**
     * Versão paralela na CPU com número configurável de núcleos/threads.
     */
    public ResultadoContagem ParallelCPU(Path arquivoTxt, String palavra, int numThreads) throws IOException {
        return ParallelCPU.executar(arquivoTxt, palavra, numThreads);
    }

    /**
     * Versão paralela na GPU via OpenCL (JOCL 2.0.4).
     */
    public ResultadoContagem ParallelGPU(Path arquivoTxt, String palavra) throws IOException {
        return ParallelGPU.executar(arquivoTxt, palavra);
    }
}
