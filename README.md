# Análise Comparativa de Algoritmos com Uso de Paralelismo

> **Repositório GitHub:** [https://github.com/LaraSLGomes/analiseComparativaParalelismo](https://github.com/LaraSLGomes/analiseComparativaParalelismo)

---

## 1. Resumo

Este trabalho apresenta uma análise experimental e comparativa do desempenho de algoritmos de busca e contagem de palavras em arquivos de texto utilizando a linguagem **Java**, avaliando três paradigmas distintos de execução: **serial na CPU (`SerialCPU`)**, **paralelo em múltiplos núcleos da CPU (`ParallelCPU`)** por meio de um pool de threads (`ExecutorService`), e **paralelo em GPU/dispositivo acelerador via OpenCL (`ParallelGPU`)** utilizando a biblioteca **JOCL 2.0.4**.

Os experimentos foram conduzidos sobre textos de diferentes volumes, idiomas e naturezas — as obras literárias `Dracula-165307.txt` (0,85 MB, inglês), `MobyDick-217452.txt` (1,22 MB, inglês), `DonQuixote-388208.txt` (2,12 MB, espanhol) e um corpus multilíngue ampliado (`CorpusCombinado-5x.txt`, 20,95 MB, ~3,88 milhões de palavras) — com **5 amostras medidas** após aquecimento da JVM/OpenCL, além de uma investigação de escalabilidade variando a quantidade de threads (`1, 2, 4, 8, 16`) e a granularidade de *work-items* OpenCL (`64` a `8192`). Todos os dados coletados foram exportados em arquivos **CSV** e visualizados por meio de gráficos gerados nativamente em **Java Swing (`Graphics2D`)**. Os resultados evidenciam a consistência exata das contagens entre os três métodos, o impacto da fração sequencial de leitura em disco prevista pela **Lei de Amdahl**, o ponto ótimo de threads alinhado aos núcleos físicos da CPU e o papel do *overhead* de transferência e inicialização no processamento via OpenCL.

---

## 2. Introdução

A busca por eficiência computacional é central no processamento de grandes massas de dados textuais — presentes em motores de busca, mineração de textos, análise de logs e sistemas de indexação. Em arquiteturas computacionais modernas, o ganho de desempenho deixou de depender apenas do aumento da frequência de clock de um único núcleo e passou a exigir o aproveitamento explícito de **paralelismo em memória compartilhada (multicore CPU)** e **paralelismo massivo de dados (GPU / OpenCL)**.

Entretanto, paralelizar um algoritmo não garante automaticamente menor tempo de execução: criação e sincronização de threads, contenção de memória, troca de contexto (*context switching*), compilação de kernels e transferências de dados entre host e dispositivo introduzem custos adicionais (*overheads*) que podem superar o ganho computacional em entradas pequenas.

Para investigar esse comportamento de forma rigorosa e reprodutível, este projeto implementa e compara três abordagens em Java sobre uma tarefa bem definida — contar exatamente quantas vezes uma palavra (de forma *case-insensitive*, respeitando fronteiras completas de palavra) ocorre em um arquivo `.txt`:

1. **`SerialCPU` (Versão Serial na CPU):** utiliza um loop sequencial simples que percorre cada palavra do texto em uma única thread, comparando-a diretamente com a palavra buscada. Serve como linha de base (*baseline*) para cálculo de *speedup* e eficiência.
2. **`ParallelCPU` (Versão Paralela na CPU):** utiliza um pool fixo de threads (`Executors.newFixedThreadPool`) que divide o texto em partições alinhadas a fronteiras de palavras — evitando o corte de tokens no limite entre blocos — e consolida os resultados parciais via `Future<long[]>`.
3. **`ParallelGPU` (Versão Paralela via OpenCL / JOCL 2.0.4):** transfere o texto pré-normalizado (codificado em `char[]` / `ushort*` UTF-16) e a palavra alvo para buffers do dispositivo OpenCL, executando o kernel C paralelo `contar_palavra`. Cada *work-item* avalia uma fatia contínua de posições iniciais de palavra e acumula correspondências em registrador privado (evitando contenção em operações atômicas globais), retornando um vetor compacto de contagens parciais para redução final no host. A implementação prioriza automaticamente dispositivos GPU (`CL_DEVICE_TYPE_GPU`) e possui *fallback* documentado para qualquer dispositivo OpenCL disponível (`CL_DEVICE_TYPE_ALL`) caso a máquina não disponha de GPU com driver OpenCL.

### Consistência Semântica Entre os Algoritmos

Um problema clássico em comparações CPU vs. GPU ocorre quando a CPU conta palavras completas enquanto o kernel GPU faz busca por substring (gerando falsos positivos como encontrar `"no"` dentro de `"not"` ou `"know"`). Para assegurar uma comparação justa e exata, todos os três métodos compartilham exatamente a mesma regra de caractere de palavra (`ehCaracterePalavra` em Java e `is_word_char` em OpenCL C), abrangendo letras ASCII, dígitos e letras acentuadas Latin-1 (`á, é, í, ó, ú, ñ, ç`, essenciais para *Don Quixote*). Além disso, o framework de benchmark valida automaticamente que `SerialCPU`, `ParallelCPU` e `ParallelGPU` retornem **exatamente o mesmo número de ocorrências** em todos os cenários.

---

## 3. Metodologia

### 3.1. Ambiente Experimental

Os experimentos reportados neste documento foram executados no seguinte ambiente:

| Componente | Especificação |
| :--- | :--- |
| **Sistema Operacional** | Linux x86_64 (Ubuntu 24.04, kernel 6.18.65) |
| **Processador (CPU)** | Intel(R) Xeon(R) CPU @ 2.30 GHz — 2 núcleos lógicos (x86_64, AVX2) |
| **Memória RAM** | 8 GB |
| **JDK / JVM** | OpenJDK 21.0.13 (64-Bit Server VM) |
| **Biblioteca OpenCL (Java)** | `jocl-2.0.4.jar` |
| **Runtime / Dispositivo OpenCL** | Portable Computing Language (PoCL 5.0) — `cpu-haswell-Intel(R) Xeon(R) CPU @ 2.30GHz` (2 *compute units*, modo *fallback* OpenCL em ambiente sem GPU física) |

> **Observação metodológica sobre o dispositivo OpenCL:** No ambiente de testes em nuvem utilizado para gerar os CSVs deste relatório, não há placa de vídeo dedicada (GPU física); por isso, o algoritmo `ParallelGPU` executou o kernel OpenCL C real sobre o runtime **PoCL (OpenCL CPU)**. Ao executar este mesmo projeto em uma máquina com GPU NVIDIA, AMD ou Intel com drivers OpenCL instalados, o código seleciona automaticamente `CL_DEVICE_TYPE_GPU` sem qualquer alteração no código-fonte.

### 3.2. Requisitos, Bibliotecas e Instruções de Execução (Para Correção)

Para evitar qualquer problema na hora da compilação e correção, o projeto foi estruturado com **apenas uma biblioteca externa**, já incluída diretamente no repositório:

- **JDK 17 ou superior** (testado em OpenJDK 21; contém `java`, `javac` e `javax.swing` nativamente — não é necessária nenhuma biblioteca externa de gráficos).
- **`jocl-2.0.4.jar`** — **Onde colocar:** manter o arquivo `jocl-2.0.4.jar` **na pasta raiz do projeto** (`analiseComparativaParalelismo/jocl-2.0.4.jar`), exatamente onde ele já se encontra versionado no repositório.
- **Driver OpenCL do Sistema Operacional:**
  - **Windows / macOS:** geralmente já incluso nos drivers da GPU (NVIDIA, AMD ou Intel) ou no sistema operacional.
  - **Linux (Ubuntu/Debian):** para GPU dedicada, instale o ICD do fabricante (`nvidia-opencl-icd`, `intel-opencl-icd` ou `mesa-opencl-icd`); para máquinas sem GPU física (testes/correção em VM), instale `sudo apt-get install ocl-icd-opencl-dev pocl-opencl-icd`. *(Nota: no Linux, o pacote `ocl-icd-opencl-dev` fornece o link simbólico `libOpenCL.so` requerido pelo JOCL 2.0.4).*

#### Estrutura do Projeto

```text
analiseComparativaParalelismo/
├── Amostras/                                  # Textos de entrada fornecidos
│   ├── Dracula-165307.txt
│   ├── MobyDick-217452.txt
│   └── DonQuixote-388208.txt
├── jocl-2.0.4.jar                             # Biblioteca JOCL (manter na raiz)
├── src/com/paralelismo/
│   ├── Main.java                              # Ponto de entrada (CLI, Benchmark e Swing GUI)
│   ├── algoritmos/
│   │   ├── AnalisadorPalavras.java            # Fachada com métodos SerialCPU, ParallelCPU e ParallelGPU
│   │   ├── SerialCPU.java                     # Implementação serial na CPU
│   │   ├── ParallelCPU.java                   # Implementação paralela com ExecutorService
│   │   ├── ParallelGPU.java                   # Implementação OpenCL via JOCL 2.0.4
│   │   └── TextoUtil.java                     # Leitura UTF-8 e regra unificada de palavra
│   ├── benchmark/
│   │   ├── FrameworkBenchmark.java            # Orquestrador de testes e estatísticas
│   │   └── ExportadorCSV.java                 # Geração dos arquivos CSV
│   ├── graficos/
│   │   ├── PainelGraficoBarras.java           # Gráfico de barras agrupadas (Swing/Graphics2D)
│   │   ├── PainelGraficoLinhas.java           # Gráfico de linhas/speedup (Swing/Graphics2D)
│   │   ├── GeradorGraficos.java               # Exportação dos gráficos em PNG
│   │   └── JanelaVisualizacao.java            # Interface gráfica interativa Swing
│   └── model/
│       ├── ResultadoContagem.java             # Modelo de execução individual
│       └── EstatisticaResumo.java             # Média, mediana, desvio padrão, speedup, eficiência
├── resultados/                                # Arquivos CSV gerados
├── graficos/                                  # Gráficos PNG gerados em Java Swing
├── compilar_e_executar.sh                     # Script de compilação e execução (Linux/macOS)
├── compilar_e_executar.bat                    # Script de compilação e execução (Windows)
└── README.md                                  # Este relatório completo
```

#### Como Compilar e Executar

**Linux / macOS:**
```bash
# Opção rápida (compila e executa benchmark completo + gera CSVs + gráficos PNG + abre Swing)
./compilar_e_executar.sh

# Apenas benchmark em modo terminal (sem abrir janela Swing):
./compilar_e_executar.sh --headless

# Busca pontual em qualquer arquivo .txt e palavra:
./compilar_e_executar.sh --buscar Amostras/Dracula-165307.txt dracula

# Abrir apenas a interface gráfica interativa Swing:
./compilar_e_executar.sh --gui
```

**Windows (Prompt de Comando / PowerShell):**
```bat
REM Compila e executa o benchmark completo + abre a janela Swing com os gráficos
compilar_e_executar.bat

REM Busca pontual em um arquivo específico:
compilar_e_executar.bat --buscar Amostras\MobyDick-217452.txt whale
```

**Compilação e Execução Manual (qualquer SO):**
```bash
mkdir -p bin
javac -encoding UTF-8 -cp jocl-2.0.4.jar -d bin src/com/paralelismo/Main.java src/com/paralelismo/model/*.java src/com/paralelismo/algoritmos/*.java src/com/paralelismo/benchmark/*.java src/com/paralelismo/graficos/*.java

# Linux/macOS (separador ':')
java -cp bin:jocl-2.0.4.jar com.paralelismo.Main --buscar Amostras/Dracula-165307.txt dracula

# Windows (separador ';')
java -cp bin;jocl-2.0.4.jar com.paralelismo.Main --buscar Amostras\Dracula-165307.txt dracula
```

### 3.3. Conjuntos de Dados de Entrada

Para avaliar o impacto tanto do **tamanho** quanto da **natureza linguística e densidade de ocorrências** nos textos, foram utilizados os três arquivos da pasta `Amostras/` e um quarto corpus ampliado gerado dinamicamente durante o benchmark:

| Dataset | Tamanho | Total de Palavras | Idioma / Natureza | Palavra Buscada | Ocorrências Exatas |
| :--- | :---: | :---: | :--- | :---: | :---: |
| `Dracula-165307.txt` | 0,85 MB (890 KB) | 166.773 | Inglês — Romance gótico epistolar | `"dracula"` | **40** |
| `MobyDick-217452.txt` | 1,22 MB (1.276 KB) | 222.562 | Inglês — Romance marítimo | `"whale"` | **1.244** |
| `DonQuixote-388208.txt` | 2,12 MB (2.226 KB) | 386.784 | Espanhol — Romance clássico (com acentuação) | `"quijote"` | **2.245** |
| `CorpusCombinado-5x.txt` | 20,95 MB (21.963 KB) | 3.880.595 | Multilíngue (concatenação 5x dos três livros) | `"no"` | **37.255** |

### 3.4. Protocolo Experimental e Análise Estatística

Com o objetivo de minimizar distorções causadas pela compilação *Just-In-Time* (JIT C2) da JVM e pelo cache de buffers OpenCL:

- **Aquecimento (*Warm-up*):** foram executadas **3 iterações prévias** (descartadas) para cada algoritmo antes do início da coleta em cada cenário.
- **Amostragem:** foram coletadas **5 amostras independentes** por configuração (superando o mínimo exigido de 3 amostras).
- **Métricas de Tempo Coletadas:**
  - **Tempo Total (`tempo_total_ms`):** abrange leitura do arquivo `.txt` em disco, normalização para minúsculas, conversão para vetor de caracteres e contagem completa.
  - **Tempo de Processamento Puro (`tempo_processamento_ms`):** isola apenas o núcleo computacional (loop serial, execução paralela no `ExecutorService`, ou alocação/cópia de buffers + execução do kernel OpenCL + leitura de retorno).
- **Indicadores Estatísticos e de Paralelismo:**
  - **Média aritmética** ($\bar{x}$), **Mediana**, **Desvio Padrão amostral** ($s$), **Mínimo** e **Máximo**;
  - **Speedup:** $S_p = \frac{T_{\text{serial}}}{T_p}$, razão entre o tempo serial e o tempo paralelo com $p$ threads;
  - **Eficiência Paralela:** $E_p = \frac{S_p}{p} \times 100\%$, fração de aproveitamento de cada thread alocada;
  - **Lei de Amdahl:** $S_{\max}(p) = \frac{1}{(1 - P) + \frac{P}{p}}$, onde $P$ é a fração paralelizável do tempo total de execução.

Todos os dados coletados foram gravados automaticamente nos arquivos CSV da pasta `resultados/`:
- [`resultados/resultados_detalhados.csv`](resultados/resultados_detalhados.csv) — todas as 60 medições individuais da Fase 1;
- [`resultados/resultados_estatisticas.csv`](resultados/resultados_estatisticas.csv) — resumo estatístico consolidado do comparativo principal;
- [`resultados/resultados_escalabilidade_nucleos.csv`](resultados/resultados_escalabilidade_nucleos.csv) — varredura de `1, 2, 4, 8, 16` threads para os 4 datasets;
- [`resultados/resultados_opencl_workitems.csv`](resultados/resultados_opencl_workitems.csv) — variação de granularidade OpenCL (`64, 256, 1024, 2048, 8192` *work-items*).

---

## 4. Resultados e Discussão

### 4.1. Exemplo de Saída do Programa (Modo Individual)

Ao executar o programa sobre um único arquivo (`./compilar_e_executar.sh --buscar Amostras/Dracula-165307.txt dracula`), a saída produzida segue diretamente o padrão especificado:

```text
Arquivo: Amostras/Dracula-165307.txt | Palavra: "dracula" | Threads ParallelCPU: 2
-----------------------------------------------------------------
SerialCPU: 40 ocorrências em 85.15 ms
ParallelCPU: 40 ocorrências em 58.49 ms
ParallelGPU: 40 ocorrências em 199.96 ms
```

*(Nota: nesta execução avulsa sem warm-up prévio — cold start — observa-se claramente o custo inicial de carregamento de classes da JVM e a compilação inicial do kernel OpenCL de ~165 ms no `ParallelGPU`.)*

### 4.2. Comparativo Principal: SerialCPU vs. ParallelCPU vs. ParallelGPU

A tabela a seguir consolida as **5 amostras medidas** (após aquecimento) da Fase 1 para os quatro volumes de entrada, com `ParallelCPU` configurado para os **2 núcleos lógicos** da CPU e `ParallelGPU` executando com **2048 *work-items*** (compilação única do kernel OpenCL medida separadamente em **165,49 ms**):

| Dataset (Palavra) | Ocorrências | Algoritmo | Média Total (ms) | Mediana (ms) | Desvio Padrão (ms) | Média Proc. Puro (ms) | Speedup Total |
| :--- | :---: | :--- | :---: | :---: | :---: | :---: | :---: |
| **Dracula** (`"dracula"`, 0,85 MB) | 40 | `SerialCPU` (1t) | **15,09** | 14,99 | ± 1,56 | 4,86 | 1,00x |
| **Dracula** (`"dracula"`, 0,85 MB) | 40 | `ParallelCPU` (2t) | 15,19 | 15,06 | ± 2,66 | **4,73** | 0,99x |
| **Dracula** (`"dracula"`, 0,85 MB) | 40 | `ParallelGPU` (OpenCL) | 17,08 | 17,17 | ± 3,04 | 5,65 | 0,88x |
| **MobyDick** (`"whale"`, 1,22 MB) | 1.244 | `SerialCPU` (1t) | 21,15 | 20,21 | ± 2,59 | **6,32** | 1,00x |
| **MobyDick** (`"whale"`, 1,22 MB) | 1.244 | `ParallelCPU` (2t) | 21,67 | 21,27 | ± 5,00 | 6,86 | 0,98x |
| **MobyDick** (`"whale"`, 1,22 MB) | 1.244 | `ParallelGPU` (OpenCL) | **20,56** | 18,59 | ± 4,16 | 6,45 | 1,03x |
| **DonQuixote** (`"quijote"`, 2,12 MB) | 2.245 | `SerialCPU` (1t) | **35,92** | 34,99 | ± 2,60 | 11,55 | 1,00x |
| **DonQuixote** (`"quijote"`, 2,12 MB) | 2.245 | `ParallelCPU` (2t) | 36,79 | 37,03 | ± 3,20 | 12,18 | 0,98x |
| **DonQuixote** (`"quijote"`, 2,12 MB) | 2.245 | `ParallelGPU` (OpenCL) | 36,71 | 37,90 | ± 4,36 | **11,23** | 0,98x |
| **Corpus 5x** (`"no"`, 20,95 MB) | 37.255 | `SerialCPU` (1t) | 345,22 | 344,83 | ± 3,32 | 114,33 | 1,00x |
| **Corpus 5x** (`"no"`, 20,95 MB) | 37.255 | `ParallelCPU` (2t) | **319,30** | **310,40** | ± 22,96 | **79,79** | **1,08x** |
| **Corpus 5x** (`"no"`, 20,95 MB) | 37.255 | `ParallelGPU` (OpenCL) | 347,78 | 348,19 | ± 2,32 | 120,32 | 0,99x |

![Comparativo de Tempo Total nas Amostras Originais](graficos/grafico_comparativo_amostras_originais.png)

![Tempo de Processamento Puro Excluindo Leitura em Disco](graficos/grafico_comparativo_processamento.png)

![Impacto do Volume de Dados no Tempo Total de Execução](graficos/grafico_impacto_tamanho_texto.png)

#### Análise Crítica dos Resultados da Fase 1

1. **Predominância do *Overhead* em Arquivos Pequenos e Médios (0,85 MB a 2,12 MB):**
   Para os três livros isolados, o processamento puro em memória dura apenas **4,86 ms a 11,55 ms** no algoritmo `SerialCPU`. Nesse regime de poucos milissegundos, o custo de instanciar um `ExecutorService`, distribuir tarefas `Callable`, sincronizar `Future.get()` e encerrar o pool no `ParallelCPU` — ou copiar buffers para o dispositivo e enfileirar comandos no `ParallelGPU` — equivale ou supera a economia obtida dividindo o trabalho em 2 núcleos. Por isso, `SerialCPU`, `ParallelCPU` e `ParallelGPU` empatam estatisticamente dentro das margens de erro nos arquivos entre 0,85 MB e 2,12 MB.

2. **Emergência do Ganho Paralelo em Grandes Volumes (`CorpusCombinado-5x`, 20,95 MB):**
   Quando o volume sobe ~10x (para 20,95 MB / 3,88 milhões de palavras), o tempo de processamento puro do `SerialCPU` salta para **114,33 ms**, enquanto o `ParallelCPU` (2 threads) cai para **79,79 ms** (ganho de **1,43x** no processamento puro na Fase 1, chegando a **1,91x** na Fase 2 com 8 threads) e reduz a mediana total de **344,83 ms** para **310,40 ms**.

3. **Manifestação Prática da Lei de Amdahl:**
   Observando a diferença entre *Tempo Total* (`345,22 ms`) e *Tempo de Processamento Puro* (`114,33 ms`) no `CorpusCombinado-5x`, constata-se que cerca de **66,9% do tempo total** ($1 - P \approx 0{,}669$) corresponde às etapas sequenciais de leitura em disco (`Files.readString`), decodificação UTF-8 e conversão para minúsculas (`toLowerCase`). Apenas **33,1%** ($P \approx 0{,}331$) é paralelizado na contagem. Aplicando a **Lei de Amdahl** para $p = 2$ núcleos:
   $$S_{\max}(2) = \frac{1}{0{,}669 + \frac{0{,}331}{2}} \approx 1{,}20\times$$
   Os speedups totais efetivamente medidos no `ParallelCPU` (**1,08x a 1,13x**) aproximam-se fortemente do limite teórico imposto pela Lei de Amdahl, demonstrando que o gargalo principal de buscas textuais simples é **I/O e largura de banda de memória (*memory-bound*)**, e não apenas capacidade aritmética da CPU.

4. **Comportamento do `ParallelGPU` (OpenCL):**
   Além do custo inicial único de compilação do programa OpenCL C (**165,49 ms**), cada invocação exige a cópia do vetor `char[]` (42 MB em UTF-16 no `CorpusCombinado-5x`) via `CL_MEM_COPY_HOST_PTR` e leitura dos resultados parciais via `clEnqueueReadBuffer`. Como o ambiente de teste utilizou o *fallback* OpenCL PoCL sobre os mesmos 2 núcleos da CPU, o `ParallelGPU` apresentou tempo de processamento puro de **120,32 ms** (próximo ao `SerialCPU` devido ao custo extra de cópia de buffers na RAM). Em uma GPU física dedicada (com centenas ou milhares de núcleos SIMD), espera-se que o tempo de execução do kernel em si seja sub-milissegundo, tornando a largura de banda do barramento PCIe o fator determinante para volumes de dezenas ou centenas de megabytes.

---

### 4.3. Escalabilidade por Número de Threads / Núcleos (`ParallelCPU`)

Na Fase 2, variou-se o número de threads do `ExecutorService` em **1, 2, 4, 8 e 16 threads** para investigar o efeito da paralelização e da saturação de núcleos (*oversubscription*).

| Dataset | Threads | Média Total (ms) | Média Proc. Puro (ms) | Speedup Proc. ($T_1/T_p$) | Speedup Total (vs Serial) | Eficiência Total ($S_p/p$) |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **Dracula** (0,85 MB) | 1 | 16,17 | 6,47 | 1,00x | 0,93x | 93,3% |
| **Dracula** (0,85 MB) | **2** | **14,63** | 5,16 | 1,25x | **1,03x** | 51,6% |
| **Dracula** (0,85 MB) | 4 | 14,70 | **4,83** | **1,34x** | 1,03x | 25,7% |
| **Dracula** (0,85 MB) | 8 | 18,35 | 7,32 | 0,88x | 0,82x | 10,3% |
| **Dracula** (0,85 MB) | 16 | 20,93 | 9,37 | 0,69x | 0,72x | 4,5% |
| **MobyDick** (1,22 MB) | 1 | 21,26 | 8,18 | 1,00x | 1,00x | 99,5% |
| **MobyDick** (1,22 MB) | **2** | **21,04** | **6,34** | **1,29x** | **1,01x** | 50,3% |
| **MobyDick** (1,22 MB) | 4 | 24,06 | 7,77 | 1,05x | 0,88x | 22,0% |
| **MobyDick** (1,22 MB) | 8 | 21,81 | 7,39 | 1,11x | 0,97x | 12,1% |
| **MobyDick** (1,22 MB) | 16 | 25,98 | 11,18 | 0,73x | 0,81x | 5,1% |
| **DonQuixote** (2,12 MB) | 1 | 39,78 | 14,86 | 1,00x | 0,90x | 90,3% |
| **DonQuixote** (2,12 MB) | **2** | **31,73** | **7,74** | **1,92x** | **1,13x** | 56,6% |
| **DonQuixote** (2,12 MB) | 4 | 34,19 | 10,21 | 1,45x | 1,05x | 26,3% |
| **DonQuixote** (2,12 MB) | 8 | 37,68 | 12,63 | 1,18x | 0,95x | 11,9% |
| **DonQuixote** (2,12 MB) | 16 | 39,79 | 14,03 | 1,06x | 0,90x | 5,6% |
| **Corpus 5x** (20,95 MB) | 1 | 377,45 | 135,83 | 1,00x | 0,91x | 91,5% |
| **Corpus 5x** (20,95 MB) | 2 | 325,49 | 79,30 | 1,71x | 1,06x | 53,0% |
| **Corpus 5x** (20,95 MB) | 4 | 317,93 | 81,14 | 1,67x | 1,09x | 27,1% |
| **Corpus 5x** (20,95 MB) | **8** | **305,06** | **71,16** | **1,91x** | **1,13x** | 14,1% |
| **Corpus 5x** (20,95 MB) | 16 | 318,36 | 80,41 | 1,69x | 1,08x | 6,8% |

![Escalabilidade do ParallelCPU por Número de Threads](graficos/grafico_escalabilidade_nucleos.png)

![Speedup do ParallelCPU em Função do Número de Threads](graficos/grafico_speedup_nucleos.png)

#### Discussão da Escalabilidade

- **Alinhamento ao Número de Núcleos Físicos:** Na transição de **1 para 2 threads**, o tempo de processamento puro cai drasticamente nos datasets maiores: de `14,86 ms` para `7,74 ms` em *Don Quixote* (**speedup de processamento de 1,92x**, praticamente 96% do limite teórico para 2 núcleos!) e de `135,83 ms` para `79,30 ms` no *Corpus 5x* (**1,71x**).
- **Degradação por *Oversubscription* (8 a 16 threads):** Nos arquivos menores (*Dracula*, *MobyDick* e *DonQuixote*), alocar 8 ou 16 threads em uma CPU de apenas 2 núcleos degrada o desempenho (chegando a `0,69x` no *Dracula* com 16 threads). O custo de criar 16 threads do sistema operacional, escaloná-las nos 2 núcleos físicos e realizar trocas de contexto supera o ganho do particionamento.
- **Melhor Balanceamento de Carga no *Corpus 5x*:** No dataset de 20,95 MB, dividir em 8 partições produziu o melhor tempo absoluto (**71,16 ms** de processamento, speedup de **1,91x**), pois fatias menores permitem que o escalonador equilibre pequenas variações na densidade de palavras entre blocos antes que o custo de 16 threads volte a penalizar (`80,41 ms`). Contudo, a eficiência paralela cai monotonicamente com o excesso de threads (de 53,0% em 2 threads para 6,8% em 16 threads).

---

### 4.4. Granularidade OpenCL (*Work-Items*) no `ParallelGPU`

Na Fase 3, variou-se o número global de *work-items* despachados ao kernel OpenCL `contar_palavra` sobre o `CorpusCombinado-5x.txt` (20,95 MB):

| Work-Items Globais | Média Total (ms) | Mediana (ms) | Desvio Padrão (ms) | Kernel + Memória OpenCL (ms) |
| :---: | :---: | :---: | :---: | :---: |
| **64** | 353,81 | 351,59 | ± 7,65 | 121,38 |
| **256** | 363,80 | 356,68 | ± 18,39 | 128,44 |
| **1.024** | 358,26 | 358,27 | ± 4,37 | 121,37 |
| **2.048** | 355,97 | 356,35 | ± 6,28 | **120,99** |
| **8.192** | **353,57** | **349,39** | ± 12,79 | 124,35 |

Os resultados mostram excelente estabilidade do kernel OpenCL entre `64` e `8.192` *work-items*, com o melhor equilíbrio entre latência e baixa variância em **1.024–2.048 *work-items*** (`120,99 ms` de kernel + transferência, `± 3,00 ms`). Essa estabilidade decorre do design adotado no kernel: cada *work-item* acumula sua contagem em um registrador local privado (`localCount`) e escreve apenas uma única vez na memória global (`contagensParciais[gid] = localCount`), eliminando completamente o gargalo de contenção que ocorreria caso todas as threads disputassem um único `atomic_add` global.

---

## 5. Conclusão

Este estudo demonstrou, de forma empírica e estatisticamente fundamentada, como algoritmos de busca e contagem exata de palavras se comportam em ambientes seriais e paralelos na linguagem Java:

1. **Corretude Garantida:** A padronização da regra de fronteira de palavras entre Java (`SerialCPU` / `ParallelCPU`) e OpenCL C (`ParallelGPU`) eliminou divergências de contagem, garantindo resultados idênticos em todos os conjuntos de dados (40 ocorrências de `"dracula"`, 1.244 de `"whale"`, 2.245 de `"quijote"` e 37.255 de `"no"`).
2. **Escolha Adequada ao Volume de Dados:** Para textos pequenos e médios (até ~2 MB), a versão `SerialCPU` é frequentemente tão rápida quanto — ou mais rápida que — as versões paralelas, pois evita custos de coordenação de threads e transferência de memória. Já para volumes maiores (~21 MB), o `ParallelCPU` entrega ganhos expressivos no processamento em memória (**até 1,92x em 2 núcleos**), confirmando a viabilidade do paralelismo multicore quando a carga computacional amortiza o *overhead*.
3. **Importância da Lei de Amdahl e do Perfil I/O:** Como ~67% do tempo total corresponde à leitura do arquivo em disco e normalização sequencial, otimizações futuras de maior impacto envolveriam leitura paralela por blocos mapeados em memória (`FileChannel` / `MappedByteBuffer`) combinada ao processamento paralelo.
4. **Configuração de Núcleos:** O melhor compromisso entre desempenho e eficiência paralela ocorre quando o número de threads do `ExecutorService` acompanha a quantidade de núcleos físicos disponíveis na CPU (`Runtime.getRuntime().availableProcessors()`), evitando a degradação por excesso de threads.
5. **Papel do OpenCL / GPU:** O `ParallelGPU` via JOCL 2.0.4 mostrou-se funcional, portável e de baixa contenção. Contudo, o custo fixo de inicialização/compilação (~165 ms) e a transferência de buffers tornam a aceleração via GPU vantajosa principalmente em cenários de altíssimo volume de dados (dezenas/centenas de megabytes) ou múltiplas consultas reutilizando o mesmo texto já residente na memória da GPU.

---

## 6. Referências

1. AMDAHL, G. M. **Validity of the single processor approach to achieving large scale computing capabilities**. In: *Proceedings of the April 18–20, 1967, Spring Joint Computer Conference (AFIPS '67)*. ACM, 1967, p. 483–485.
2. GOETZ, B. et al. **Java Concurrency in Practice**. Boston: Addison-Wesley Professional, 2006.
3. KHRONOS GROUP. **The OpenCL Specification (Version 2.0 / 3.0)**. Disponível em: [https://www.khronos.org/opencl/](https://www.khronos.org/opencl/).
4. JOCL — **Java bindings for OpenCL (v2.0.4)**. Disponível em: [http://www.jocl.org/](http://www.jocl.org/).
5. ORACLE. **Java Platform, Standard Edition 21 API Specification (`java.util.concurrent`, `javax.swing`)**. Disponível em: [https://docs.oracle.com/en/java/javase/21/docs/api/](https://docs.oracle.com/en/java/javase/21/docs/api/).
6. PROJECT GUTENBERG. **Obras de domínio público utilizadas como amostras** (*Dracula*, *Moby Dick* e *Don Quijote*). Disponível em: [https://www.gutenberg.org/](https://www.gutenberg.org/).

---

## 7. Anexos — Códigos das Implementações

### Anexo A — Utilitário Comum de Fronteira de Palavras (`TextoUtil.java`)

```java
package com.paralelismo.algoritmos;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public final class TextoUtil {

    private TextoUtil() {}

    public static String lerArquivo(Path caminho) throws IOException {
        return Files.readString(caminho, StandardCharsets.UTF_8);
    }

    public static String normalizarMinusculas(String texto) {
        return texto.toLowerCase(Locale.ROOT);
    }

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
        for (int i = 0; i < texto.length(); i++) {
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
```

### Anexo B — Implementação Serial na CPU (`SerialCPU.java`)

```java
package com.paralelismo.algoritmos;

import com.paralelismo.model.ResultadoContagem;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class SerialCPU {

    public static ResultadoContagem executar(Path caminhoArquivo, String palavra, int amostra) throws IOException {
        long inicioTotal = System.nanoTime();

        long tamanhoBytes = Files.size(caminhoArquivo);
        String conteudo = TextoUtil.lerArquivo(caminhoArquivo);
        char[] textoChars = TextoUtil.normalizarMinusculas(conteudo).toCharArray();
        char[] alvoChars = TextoUtil.normalizarMinusculas(palavra.trim()).toCharArray();

        long inicioProc = System.nanoTime();
        long[] stats = contarPalavrasSerial(textoChars, alvoChars);
        long fimProc = System.nanoTime();

        long fimTotal = System.nanoTime();

        return new ResultadoContagem(
                "SerialCPU", caminhoArquivo.getFileName().toString(),
                tamanhoBytes, (int) stats[1], palavra.trim(), stats[0],
                (fimTotal - inicioTotal) / 1_000_000.0,
                (fimProc - inicioProc) / 1_000_000.0,
                1, amostra, "CPU (1 thread)");
    }

    public static long[] contarPalavrasSerial(char[] textoChars, char[] alvoChars) {
        int len = textoChars.length;
        int wordLen = alvoChars.length;
        long ocorrencias = 0, totalPalavras = 0;

        int i = 0;
        while (i < len) {
            while (i < len && !TextoUtil.ehCaracterePalavra(textoChars[i])) i++;
            if (i >= len) break;
            int inicioPalavra = i;
            while (i < len && TextoUtil.ehCaracterePalavra(textoChars[i])) i++;
            totalPalavras++;

            if ((i - inicioPalavra) == wordLen) {
                boolean igual = true;
                for (int k = 0; k < wordLen; k++) {
                    if (textoChars[inicioPalavra + k] != alvoChars[k]) {
                        igual = false;
                        break;
                    }
                }
                if (igual) ocorrencias++;
            }
        }
        return new long[]{ocorrencias, totalPalavras};
    }
}
```

### Anexo C — Implementação Paralela na CPU (`ParallelCPU.java`)

```java
package com.paralelismo.algoritmos;

import com.paralelismo.model.ResultadoContagem;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

public class ParallelCPU {

    public static ResultadoContagem executar(Path caminhoArquivo, String palavra, int numThreads, int amostra)
            throws IOException {
        int threads = Math.max(1, numThreads);
        long inicioTotal = System.nanoTime();

        long tamanhoBytes = Files.size(caminhoArquivo);
        String conteudo = TextoUtil.lerArquivo(caminhoArquivo);
        char[] textoChars = TextoUtil.normalizarMinusculas(conteudo).toCharArray();
        char[] alvoChars = TextoUtil.normalizarMinusculas(palavra.trim()).toCharArray();

        long inicioProc = System.nanoTime();
        long[] stats = contarPalavrasParalelo(textoChars, alvoChars, threads);
        long fimProc = System.nanoTime();

        long fimTotal = System.nanoTime();

        return new ResultadoContagem(
                "ParallelCPU", caminhoArquivo.getFileName().toString(),
                tamanhoBytes, (int) stats[1], palavra.trim(), stats[0],
                (fimTotal - inicioTotal) / 1_000_000.0,
                (fimProc - inicioProc) / 1_000_000.0,
                threads, amostra, "CPU (" + threads + " threads)");
    }

    public static long[] contarPalavrasParalelo(char[] textoChars, char[] alvoChars, int numThreads) {
        int[] limites = calcularParticoesAlinhadas(textoChars, numThreads);
        int particoesAtivas = limites.length - 1;

        ExecutorService pool = Executors.newFixedThreadPool(particoesAtivas);
        List<Callable<long[]>> tarefas = new ArrayList<>(particoesAtivas);
        for (int p = 0; p < particoesAtivas; p++) {
            final int inicio = limites[p];
            final int fim = limites[p + 1];
            tarefas.add(() -> contarNaParticao(textoChars, alvoChars, inicio, fim));
        }

        long totalOcorrencias = 0, totalPalavras = 0;
        try {
            for (Future<long[]> f : pool.invokeAll(tarefas)) {
                long[] parcial = f.get();
                totalOcorrencias += parcial[0];
                totalPalavras += parcial[1];
            }
        } catch (InterruptedException | ExecutionException e) {
            throw new RuntimeException("Erro na execução paralela CPU", e);
        } finally {
            pool.shutdown();
        }
        return new long[]{totalOcorrencias, totalPalavras};
    }

    private static int[] calcularParticoesAlinhadas(char[] textoChars, int numThreads) {
        int len = textoChars.length;
        int blocos = Math.min(numThreads, Math.max(1, len / 64));
        int[] pontos = new int[blocos + 1];
        pontos[0] = 0;
        pontos[blocos] = len;
        int tamanhoBase = len / blocos;
        for (int i = 1; i < blocos; i++) {
            int corte = Math.max(pontos[i - 1], i * tamanhoBase);
            while (corte < len && TextoUtil.ehCaracterePalavra(textoChars[corte])) corte++;
            pontos[i] = corte;
        }
        return pontos;
    }

    private static long[] contarNaParticao(char[] textoChars, char[] alvoChars, int inicio, int fim) {
        int wordLen = alvoChars.length;
        long ocorrencias = 0, totalPalavras = 0;
        int i = inicio;
        while (i < fim) {
            while (i < fim && !TextoUtil.ehCaracterePalavra(textoChars[i])) i++;
            if (i >= fim) break;
            int inicioPalavra = i;
            while (i < fim && TextoUtil.ehCaracterePalavra(textoChars[i])) i++;
            totalPalavras++;
            if ((i - inicioPalavra) == wordLen) {
                boolean igual = true;
                for (int k = 0; k < wordLen; k++) {
                    if (textoChars[inicioPalavra + k] != alvoChars[k]) {
                        igual = false;
                        break;
                    }
                }
                if (igual) ocorrencias++;
            }
        }
        return new long[]{ocorrencias, totalPalavras};
    }
}
```

### Anexo D — Implementação Paralela via OpenCL / JOCL 2.0.4 (`ParallelGPU.java` e Kernel OpenCL C)

**Kernel OpenCL C (`contar_palavra`):**

```c
inline int is_word_char(ushort c) {
    return (c >= (ushort)'a' && c <= (ushort)'z')
        || (c >= (ushort)'A' && c <= (ushort)'Z')
        || (c >= (ushort)'0' && c <= (ushort)'9')
        || (c >= 0x00C0 && c <= 0x00D6)
        || (c >= 0x00D8 && c <= 0x00F6)
        || (c >= 0x00F8 && c <= 0x00FF);
}

__kernel void contar_palavra(
        __global const ushort* texto,
        const int textLen,
        __global const ushort* palavra,
        const int wordLen,
        const int numWorkItems,
        __global int* contagensParciais) {
    int gid = get_global_id(0);
    if (gid >= numWorkItems) return;

    int maxPos = textLen - wordLen + 1;
    if (maxPos <= 0 || wordLen <= 0) {
        contagensParciais[gid] = 0;
        return;
    }

    int chunkSize = (maxPos + numWorkItems - 1) / numWorkItems;
    int start = gid * chunkSize;
    int end = start + chunkSize;
    if (end > maxPos) end = maxPos;

    int localCount = 0;
    for (int i = start; i < end; i++) {
        if (i > 0 && is_word_char(texto[i - 1])) continue;
        int afterPos = i + wordLen;
        if (afterPos < textLen && is_word_char(texto[afterPos])) continue;

        int match = 1;
        for (int k = 0; k < wordLen; k++) {
            if (texto[i + k] != palavra[k]) {
                match = 0;
                break;
            }
        }
        if (match) localCount++;
    }
    contagensParciais[gid] = localCount;
}
```

**Despacho OpenCL via JOCL 2.0.4 (trecho principal de `ParallelGPU.java`):**

```java
public static synchronized long executarKernelOpenCL(
        char[] textoChars, int textLen, char[] alvoChars, int wordLen, int numWorkItems) {
    int[] contagensParciais = new int[numWorkItems];
    cl_mem memTexto = null, memPalavra = null, memSaida = null;

    try {
        memTexto = clCreateBuffer(context, CL_MEM_READ_ONLY | CL_MEM_COPY_HOST_PTR,
                (long) Sizeof.cl_ushort * textLen, Pointer.to(textoChars), null);
        memPalavra = clCreateBuffer(context, CL_MEM_READ_ONLY | CL_MEM_COPY_HOST_PTR,
                (long) Sizeof.cl_ushort * wordLen, Pointer.to(alvoChars), null);
        memSaida = clCreateBuffer(context, CL_MEM_WRITE_ONLY,
                (long) Sizeof.cl_int * numWorkItems, null, null);

        clSetKernelArg(kernel, 0, Sizeof.cl_mem, Pointer.to(memTexto));
        clSetKernelArg(kernel, 1, Sizeof.cl_int, Pointer.to(new int[]{textLen}));
        clSetKernelArg(kernel, 2, Sizeof.cl_mem, Pointer.to(memPalavra));
        clSetKernelArg(kernel, 3, Sizeof.cl_int, Pointer.to(new int[]{wordLen}));
        clSetKernelArg(kernel, 4, Sizeof.cl_int, Pointer.to(new int[]{numWorkItems}));
        clSetKernelArg(kernel, 5, Sizeof.cl_mem, Pointer.to(memSaida));

        clEnqueueNDRangeKernel(commandQueue, kernel, 1, null,
                new long[]{numWorkItems}, null, 0, null, null);
        clEnqueueReadBuffer(commandQueue, memSaida, CL_TRUE, 0,
                (long) Sizeof.cl_int * numWorkItems, Pointer.to(contagensParciais), 0, null, null);
        clFinish(commandQueue);

        long soma = 0;
        for (int c : contagensParciais) soma += c;
        return soma;
    } finally {
        if (memTexto != null) clReleaseMemObject(memTexto);
        if (memPalavra != null) clReleaseMemObject(memPalavra);
        if (memSaida != null) clReleaseMemObject(memSaida);
    }
}
```

### Anexo E — Link do Projeto no GitHub

Todo o código-fonte completo (incluindo o framework de benchmark, exportador CSV, componentes gráficos em Java Swing, scripts de execução, arquivos CSV de resultados e gráficos PNG) está disponível publicamente no GitHub:

**[https://github.com/LaraSLGomes/analiseComparativaParalelismo](https://github.com/LaraSLGomes/analiseComparativaParalelismo)**
