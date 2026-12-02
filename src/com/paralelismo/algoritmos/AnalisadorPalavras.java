package com.paralelismo.algoritmos;

import com.paralelismo.model.ResultadoContagem;

import java.io.IOException;
import java.nio.file.Path;

// Reune os tres metodos pedidos: SerialCPU, ParallelCPU e ParallelGPU
public class AnalisadorPalavras {

    public ResultadoContagem SerialCPU(Path arquivoTxt, String palavra) throws IOException {
        return SerialCPU.executar(arquivoTxt, palavra);
    }

    public ResultadoContagem ParallelCPU(Path arquivoTxt, String palavra) throws IOException {
        return ParallelCPU.executar(arquivoTxt, palavra);
    }

    public ResultadoContagem ParallelCPU(Path arquivoTxt, String palavra, int numThreads) throws IOException {
        return ParallelCPU.executar(arquivoTxt, palavra, numThreads);
    }

    public ResultadoContagem ParallelGPU(Path arquivoTxt, String palavra) throws IOException {
        return ParallelGPU.executar(arquivoTxt, palavra);
    }
}
