package com.paralelismo.algoritmos;

import com.paralelismo.model.ResultadoContagem;
import org.jocl.CL;
import org.jocl.Pointer;
import org.jocl.Sizeof;
import org.jocl.cl_command_queue;
import org.jocl.cl_context;
import org.jocl.cl_context_properties;
import org.jocl.cl_device_id;
import org.jocl.cl_kernel;
import org.jocl.cl_mem;
import org.jocl.cl_platform_id;
import org.jocl.cl_program;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.jocl.CL.*;

// Contagem paralela com OpenCL via JOCL 2.0.4 (usa GPU por prioridade, com fallback se nao houver)
public class ParallelGPU {

    public static final String KERNEL_SOURCE =
            "inline int is_word_char(ushort c) {\n" +
            "    return (c >= (ushort)'a' && c <= (ushort)'z')\n" +
            "        || (c >= (ushort)'A' && c <= (ushort)'Z')\n" +
            "        || (c >= (ushort)'0' && c <= (ushort)'9')\n" +
            "        || (c >= 0x00C0 && c <= 0x00D6)\n" +
            "        || (c >= 0x00D8 && c <= 0x00F6)\n" +
            "        || (c >= 0x00F8 && c <= 0x00FF);\n" +
            "}\n" +
            "\n" +
            "__kernel void contar_palavra(\n" +
            "        __global const ushort* texto,\n" +
            "        const int textLen,\n" +
            "        __global const ushort* palavra,\n" +
            "        const int wordLen,\n" +
            "        const int numWorkItems,\n" +
            "        __global int* contagensParciais) {\n" +
            "    int gid = get_global_id(0);\n" +
            "    if (gid >= numWorkItems) {\n" +
            "        return;\n" +
            "    }\n" +
            "    int maxPos = textLen - wordLen + 1;\n" +
            "    if (maxPos <= 0 || wordLen <= 0) {\n" +
            "        contagensParciais[gid] = 0;\n" +
            "        return;\n" +
            "    }\n" +
            "    int chunkSize = (maxPos + numWorkItems - 1) / numWorkItems;\n" +
            "    int start = gid * chunkSize;\n" +
            "    int end = start + chunkSize;\n" +
            "    if (end > maxPos) {\n" +
            "        end = maxPos;\n" +
            "    }\n" +
            "    int localCount = 0;\n" +
            "    for (int i = start; i < end; i++) {\n" +
            "        if (i > 0 && is_word_char(texto[i - 1])) {\n" +
            "            continue;\n" +
            "        }\n" +
            "        int afterPos = i + wordLen;\n" +
            "        if (afterPos < textLen && is_word_char(texto[afterPos])) {\n" +
            "            continue;\n" +
            "        }\n" +
            "        int match = 1;\n" +
            "        for (int k = 0; k < wordLen; k++) {\n" +
            "            if (texto[i + k] != palavra[k]) {\n" +
            "                match = 0;\n" +
            "                break;\n" +
            "            }\n" +
            "        }\n" +
            "        if (match) {\n" +
            "            localCount++;\n" +
            "        }\n" +
            "    }\n" +
            "    contagensParciais[gid] = localCount;\n" +
            "}\n";

    private static final int WORK_ITEMS_PADRAO = 2048;

    private static boolean inicializado = false;
    private static cl_context context;
    private static cl_command_queue commandQueue;
    private static cl_program program;
    private static cl_kernel kernel;
    private static String nomeDispositivo = "Desconhecido";
    private static String nomePlataforma = "Desconhecida";
    private static String tipoDispositivo = "Desconhecido";
    private static int unidadesComputacao = 1;
    private static double tempoInicializacaoOpenCLMs = 0.0;

    // Inicializa contexto OpenCL e compila o kernel uma unica vez
    @SuppressWarnings("deprecation")
    public static synchronized void inicializarOpenCL() {
        if (inicializado) {
            return;
        }
        long inicioInit = System.nanoTime();
        CL.setExceptionsEnabled(true);

        int[] numPlatformsArray = new int[1];
        clGetPlatformIDs(0, null, numPlatformsArray);
        int numPlatforms = numPlatformsArray[0];
        if (numPlatforms == 0) {
            throw new IllegalStateException(
                    "Nenhuma plataforma OpenCL encontrada no sistema. Instale os drivers OpenCL da GPU ou pocl-opencl-icd.");
        }

        cl_platform_id[] platforms = new cl_platform_id[numPlatforms];
        clGetPlatformIDs(platforms.length, platforms, null);

        cl_platform_id plataformaEscolhida = null;
        cl_device_id dispositivoEscolhido = null;
        Exception ultimoErro = null;

        // Tenta pegar uma GPU primeiro
        for (cl_platform_id platform : platforms) {
            int[] numDevicesArray = new int[1];
            try {
                clGetDeviceIDs(platform, CL_DEVICE_TYPE_GPU, 0, null, numDevicesArray);
                if (numDevicesArray[0] > 0) {
                    cl_device_id[] devices = new cl_device_id[numDevicesArray[0]];
                    clGetDeviceIDs(platform, CL_DEVICE_TYPE_GPU, devices.length, devices, null);
                    plataformaEscolhida = platform;
                    dispositivoEscolhido = devices[0];
                    tipoDispositivo = "GPU";
                    break;
                }
            } catch (Exception e) {
                ultimoErro = e;
                if (e.getMessage() == null || !e.getMessage().contains("CL_DEVICE_NOT_FOUND")) {
                    System.err.println("Aviso ao consultar GPU OpenCL: " + e.getMessage());
                }
            }
        }

        // Fallback para qualquer dispositivo OpenCL se a maquina nao tiver GPU
        if (dispositivoEscolhido == null) {
            for (cl_platform_id platform : platforms) {
                int[] numDevicesArray = new int[1];
                try {
                    clGetDeviceIDs(platform, CL_DEVICE_TYPE_ALL, 0, null, numDevicesArray);
                    if (numDevicesArray[0] > 0) {
                        cl_device_id[] devices = new cl_device_id[numDevicesArray[0]];
                        clGetDeviceIDs(platform, CL_DEVICE_TYPE_ALL, devices.length, devices, null);
                        plataformaEscolhida = platform;
                        dispositivoEscolhido = devices[0];
                        tipoDispositivo = "OpenCL Fallback (CPU/Emulado)";
                        break;
                    }
                } catch (Exception e) {
                    ultimoErro = e;
                    System.err.println("Aviso ao consultar dispositivo OpenCL (fallback): " + e.getMessage());
                }
            }
        }

        if (dispositivoEscolhido == null) {
            throw new IllegalStateException(
                    "Nenhum dispositivo OpenCL disponível nas plataformas detectadas.", ultimoErro);
        }

        nomePlataforma = obterInfoPlataforma(plataformaEscolhida, CL_PLATFORM_NAME);
        nomeDispositivo = obterInfoDispositivoString(dispositivoEscolhido, CL_DEVICE_NAME);
        unidadesComputacao = obterInfoDispositivoInt(dispositivoEscolhido, CL_DEVICE_MAX_COMPUTE_UNITS);

        cl_context_properties contextProperties = new cl_context_properties();
        contextProperties.addProperty(CL_CONTEXT_PLATFORM, plataformaEscolhida);

        context = clCreateContext(
                contextProperties, 1, new cl_device_id[]{dispositivoEscolhido},
                null, null, null);

        commandQueue = clCreateCommandQueue(context, dispositivoEscolhido, 0, null);

        program = clCreateProgramWithSource(context, 1, new String[]{KERNEL_SOURCE}, null, null);
        clBuildProgram(program, 0, null, null, null, null);

        kernel = clCreateKernel(program, "contar_palavra", null);

        tempoInicializacaoOpenCLMs = (System.nanoTime() - inicioInit) / 1_000_000.0;
        inicializado = true;
    }

    public static ResultadoContagem executar(Path caminhoArquivo, String palavra) throws IOException {
        return executar(caminhoArquivo, palavra, WORK_ITEMS_PADRAO, 1);
    }

    public static ResultadoContagem executar(Path caminhoArquivo, String palavra, int numWorkItems, int amostra)
            throws IOException {
        if (palavra == null || palavra.trim().isEmpty()) {
            throw new IllegalArgumentException("A palavra de busca não pode ser vazia.");
        }
        inicializarOpenCL();

        int workItems = Math.max(1, numWorkItems);

        long inicioTotal = System.nanoTime();

        long tamanhoBytes = Files.size(caminhoArquivo);
        String conteudo = TextoUtil.lerArquivo(caminhoArquivo);
        String textoNorm = TextoUtil.normalizarMinusculas(conteudo);
        String alvoNorm = TextoUtil.normalizarMinusculas(palavra.trim());

        char[] textoChars = textoNorm.toCharArray();
        char[] alvoChars = alvoNorm.toCharArray();

        int textLen = textoChars.length;
        int wordLen = alvoChars.length;

        long inicioProc = System.nanoTime();
        long ocorrencias = executarKernelOpenCL(textoChars, textLen, alvoChars, wordLen, workItems);
        long fimProc = System.nanoTime();

        long fimTotal = System.nanoTime();

        // Contagem total de palavras calculada fora do tempo medido
        int totalPalavras = TextoUtil.contarTotalPalavras(textoNorm);

        double tempoTotalMs = (fimTotal - inicioTotal) / 1_000_000.0;
        double tempoProcMs = (fimProc - inicioProc) / 1_000_000.0;

        String descricaoDispositivo = String.format("%s [%s | %d CUs | %d work-items]",
                nomeDispositivo, tipoDispositivo, unidadesComputacao, workItems);

        return new ResultadoContagem(
                "ParallelGPU",
                caminhoArquivo.getFileName().toString(),
                tamanhoBytes,
                totalPalavras,
                palavra.trim(),
                ocorrencias,
                tempoTotalMs,
                tempoProcMs,
                unidadesComputacao,
                amostra,
                descricaoDispositivo
        );
    }

    public static synchronized long executarKernelOpenCL(
            char[] textoChars, int textLen, char[] alvoChars, int wordLen, int numWorkItems) {
        if (textLen == 0 || wordLen == 0 || textLen < wordLen) {
            return 0;
        }

        int[] contagensParciais = new int[numWorkItems];

        cl_mem memTexto = null;
        cl_mem memPalavra = null;
        cl_mem memSaida = null;

        try {
            memTexto = clCreateBuffer(
                    context,
                    CL_MEM_READ_ONLY | CL_MEM_COPY_HOST_PTR,
                    (long) Sizeof.cl_ushort * textLen,
                    Pointer.to(textoChars),
                    null);

            memPalavra = clCreateBuffer(
                    context,
                    CL_MEM_READ_ONLY | CL_MEM_COPY_HOST_PTR,
                    (long) Sizeof.cl_ushort * wordLen,
                    Pointer.to(alvoChars),
                    null);

            memSaida = clCreateBuffer(
                    context,
                    CL_MEM_WRITE_ONLY,
                    (long) Sizeof.cl_int * numWorkItems,
                    null,
                    null);

            clSetKernelArg(kernel, 0, Sizeof.cl_mem, Pointer.to(memTexto));
            clSetKernelArg(kernel, 1, Sizeof.cl_int, Pointer.to(new int[]{textLen}));
            clSetKernelArg(kernel, 2, Sizeof.cl_mem, Pointer.to(memPalavra));
            clSetKernelArg(kernel, 3, Sizeof.cl_int, Pointer.to(new int[]{wordLen}));
            clSetKernelArg(kernel, 4, Sizeof.cl_int, Pointer.to(new int[]{numWorkItems}));
            clSetKernelArg(kernel, 5, Sizeof.cl_mem, Pointer.to(memSaida));

            long[] globalWorkSize = new long[]{numWorkItems};

            clEnqueueNDRangeKernel(
                    commandQueue, kernel, 1, null,
                    globalWorkSize, null, 0, null, null);

            clEnqueueReadBuffer(
                    commandQueue, memSaida, CL_TRUE, 0,
                    (long) Sizeof.cl_int * numWorkItems,
                    Pointer.to(contagensParciais), 0, null, null);

            clFinish(commandQueue);

            long soma = 0;
            for (int c : contagensParciais) {
                soma += c;
            }
            return soma;
        } finally {
            if (memTexto != null) clReleaseMemObject(memTexto);
            if (memPalavra != null) clReleaseMemObject(memPalavra);
            if (memSaida != null) clReleaseMemObject(memSaida);
        }
    }

    public static synchronized void finalizarOpenCL() {
        if (!inicializado) {
            return;
        }
        if (kernel != null) clReleaseKernel(kernel);
        if (program != null) clReleaseProgram(program);
        if (commandQueue != null) clReleaseCommandQueue(commandQueue);
        if (context != null) clReleaseContext(context);
        inicializado = false;
    }

    public static String getNomeDispositivo() {
        return nomeDispositivo;
    }

    public static String getNomePlataforma() {
        return nomePlataforma;
    }

    public static String getTipoDispositivo() {
        return tipoDispositivo;
    }

    public static int getUnidadesComputacao() {
        return unidadesComputacao;
    }

    public static double getTempoInicializacaoOpenCLMs() {
        return tempoInicializacaoOpenCLMs;
    }

    private static String obterInfoPlataforma(cl_platform_id platform, int paramName) {
        long[] size = new long[1];
        clGetPlatformInfo(platform, paramName, 0, null, size);
        byte[] buffer = new byte[(int) size[0]];
        clGetPlatformInfo(platform, paramName, buffer.length, Pointer.to(buffer), null);
        return new String(buffer, StandardCharsets.UTF_8).trim();
    }

    private static String obterInfoDispositivoString(cl_device_id device, int paramName) {
        long[] size = new long[1];
        clGetDeviceInfo(device, paramName, 0, null, size);
        byte[] buffer = new byte[(int) size[0]];
        clGetDeviceInfo(device, paramName, buffer.length, Pointer.to(buffer), null);
        return new String(buffer, StandardCharsets.UTF_8).trim();
    }

    private static int obterInfoDispositivoInt(cl_device_id device, int paramName) {
        int[] values = new int[1];
        clGetDeviceInfo(device, paramName, Sizeof.cl_int, Pointer.to(values), null);
        return values[0];
    }
}
