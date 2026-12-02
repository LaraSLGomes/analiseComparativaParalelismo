# Análise Comparativa de Algoritmos com Uso de Paralelismo

> **Repositório GitHub:** [https://github.com/LaraSLGomes/analiseComparativaParalelismo](https://github.com/LaraSLGomes/analiseComparativaParalelismo)

---

## 1. Resumo

Este trabalho compara o desempenho de três algoritmos de busca e contagem de palavras em arquivos de texto implementados em **Java**: uma versão serial na CPU (`SerialCPU`), uma versão paralela na CPU com pool de threads (`ParallelCPU`) e uma versão paralela na GPU com OpenCL (`ParallelGPU`) usando a biblioteca **JOCL 2.0.4**.

Os testes foram feitos em um computador com chip **Apple M5** (10 núcleos lógicos de CPU e GPU Apple M5 com 8 unidades de computação), usando os três arquivos de texto da pasta `Amostras/` — `Dracula-165307.txt` (0,85 MB), `MobyDick-217452.txt` (1,22 MB) e `DonQuixote-388208.txt` (2,12 MB) — mais um quarto arquivo gerado na execução concatenando os três textos 5 vezes (`CorpusCombinado-5x.txt`, 20,95 MB). Para cada cenário foram feitas **5 repetições medidas**, com registro dos resultados em arquivos **CSV** e geração de gráficos em **Java Swing (`Graphics2D`)**. Também foram avaliadas variações no número de threads da CPU (`1, 2, 4, 8, 16`) e no número de *work-items* da GPU (`64` a `8192`). Os resultados mostram que os três métodos retornam a mesma contagem exata de palavras, que o paralelismo em CPU reduziu o tempo total em todos os cenários (com speedup de processamento de até 5,67x no arquivo de 20,95 MB) e que o desempenho na GPU depende diretamente da quantidade de *work-items* configurada no kernel, além de ficar limitado pela parcela sequencial de leitura de arquivo e normalização do texto.

---

## 2. Introdução

Contar ocorrências de palavras em textos grandes é uma operação comum em indexação, análise de logs e processamento de documentos. Em computadores atuais, que contam com CPUs de vários núcleos e GPUs voltadas a processamento paralelo, dividir essa tarefa entre várias threads ou executá-la na GPU pode reduzir o tempo de execução — desde que o ganho obtido compense o custo de criar threads, sincronizar resultados ou transferir dados para a GPU.

Neste projeto, implementamos três versões do mesmo algoritmo de contagem em Java. Todas recebem o caminho de um arquivo `.txt` e a palavra a ser buscada, fazem comparação sem diferenciar maiúsculas de minúsculas (*case-insensitive*) e retornam a quantidade de ocorrências encontradas junto com o tempo gasto:

1. **`SerialCPU` (Serial na CPU):** percorre o texto do início ao fim em uma única thread com um loop simples, identificando cada palavra e verificando se ela coincide com a palavra buscada.
2. **`ParallelCPU` (Paralelo na CPU):** cria um pool fixo de threads (`Executors.newFixedThreadPool`), divide o vetor de caracteres do texto em blocos alinhados fora de palavras (para evitar cortar uma palavra no meio) e soma os resultados retornados pelos `Future<long[]>`. Por padrão, o programa usa o número de núcleos lógicos informados pela JVM (`Runtime.getRuntime().availableProcessors()`), mas o valor pode ser configurado.
3. **`ParallelGPU` (Paralelo na GPU com OpenCL / JOCL 2.0.4):** envia o texto normalizado (`char[]`, tratado como `ushort*` em UTF-16) e a palavra alvo para buffers na memória do dispositivo OpenCL e executa o kernel `contar_palavra`. Cada *work-item* percorre uma faixa de posições iniciais do texto, acumula as correspondências em uma variável local e grava o total parcial em um vetor de saída, evitando disputas de escrita atômica na memória global. O código procura primeiro uma GPU (`CL_DEVICE_TYPE_GPU`) e só recorre a outro dispositivo OpenCL (`CL_DEVICE_TYPE_ALL`) caso a máquina não tenha GPU compatível.

### Padronização da contagem entre CPU e GPU

Se a versão em CPU contar palavras inteiras e o kernel em GPU fizer apenas busca de substring, os números finais divergem (por exemplo, contar `"no"` dentro de `"not"`). Para evitar isso, as três implementações usam a mesma definição de caractere de palavra (`ehCaracterePalavra` em Java e `is_word_char` em OpenCL C), aceitando letras ASCII, dígitos e letras acentuadas do bloco Latin-1 (`á, é, í, ó, ú, ñ, ç`), necessárias no texto em espanhol de *Don Quixote*. Durante o benchmark, o programa verifica se os três algoritmos encontraram exatamente o mesmo total de ocorrências antes de prosseguir.

---

## 3. Metodologia

### 3.1. Ambiente utilizado nos testes

Os dados presentes nos arquivos CSV e nos gráficos deste repositório foram coletados na seguinte máquina:

| Item | Configuração registrada |
| :--- | :--- |
| **Sistema Operacional** | macOS 27.2.1 (build `26B131`, Apple Silicon) |
| **JDK / JVM** | Java(TM) SE 26.0.1 (build `26.0.1+8-34`, Java HotSpot(TM) 64-Bit Server VM) |
| **Processador (CPU)** | Apple M5 — 10 núcleos lógicos disponíveis para a JVM (`availableProcessors() = 10`) |
| **Dispositivo OpenCL (GPU)** | Apple M5 (`CL_DEVICE_TYPE_GPU`) — 8 unidades de computação (8 CUs) |
| **Biblioteca OpenCL em Java** | `jocl-2.0.4.jar` |
| **Configuração padrão na Fase 1** | `SerialCPU`: 1 thread; `ParallelCPU`: 10 threads; `ParallelGPU`: 2048 *work-items* |

### 3.2. Requisitos, biblioteca necessária e como executar

O projeto depende apenas do JDK e de **uma biblioteca externa**, que já está incluída no repositório para evitar problemas na correção:

- **JDK 17 ou superior:** fornece `javac`, `java` e `javax.swing` (os gráficos são desenhados diretamente com `Graphics2D`, sem bibliotecas externas de gráficos).
- **`jocl-2.0.4.jar` — onde colocar:** o arquivo deve permanecer **na pasta raiz do projeto** (`analiseComparativaParalelismo/jocl-2.0.4.jar`), local onde já está versionado no repositório. Ele contém as classes `org.jocl.*` e as bibliotecas nativas para Windows, macOS e Linux.
- **Suporte OpenCL no sistema operacional:**
  - **macOS / Windows:** normalmente já disponível via driver da GPU (Apple, NVIDIA, AMD ou Intel).
  - **Linux (Ubuntu/Debian):** para GPU dedicada, instalar o pacote ICD do fabricante (`nvidia-opencl-icd`, `intel-opencl-icd` ou `mesa-opencl-icd`); em máquinas sem GPU física, instalar `sudo apt-get install ocl-icd-opencl-dev pocl-opencl-icd` (o pacote `ocl-icd-opencl-dev` fornece o `libOpenCL.so` exigido pelo JOCL 2.0.4).

#### Estrutura de pastas

```text
analiseComparativaParalelismo/
├── Amostras/                                  # Arquivos .txt de entrada
│   ├── Dracula-165307.txt
│   ├── MobyDick-217452.txt
│   └── DonQuixote-388208.txt
├── jocl-2.0.4.jar                             # Biblioteca JOCL (manter na raiz)
├── src/com/paralelismo/
│   ├── Main.java                              # Entrada principal (CLI, benchmark e Swing)
│   ├── algoritmos/
│   │   ├── AnalisadorPalavras.java            # Métodos SerialCPU, ParallelCPU e ParallelGPU
│   │   ├── SerialCPU.java                     # Contagem serial em CPU
│   │   ├── ParallelCPU.java                   # Contagem paralela com ExecutorService
│   │   ├── ParallelGPU.java                   # Contagem paralela com OpenCL / JOCL 2.0.4
│   │   └── TextoUtil.java                     # Leitura UTF-8 e regra de caractere de palavra
│   ├── benchmark/
│   │   ├── FrameworkBenchmark.java            # Execução das 3 fases de teste
│   │   └── ExportadorCSV.java                 # Escrita dos arquivos CSV
│   ├── graficos/
│   │   ├── PainelGraficoBarras.java           # Gráfico de barras agrupadas (Swing)
│   │   ├── PainelGraficoLinhas.java           # Gráfico de linhas/speedup (Swing)
│   │   ├── GeradorGraficos.java               # Exportação dos gráficos em PNG
│   │   └── JanelaVisualizacao.java            # Janela interativa Swing
│   └── model/
│       ├── ResultadoContagem.java             # Dados de uma repetição
│       └── EstatisticaResumo.java             # Média, mediana, desvio padrão, speedup e eficiência
├── resultados/                                # CSVs gerados pelo benchmark
├── graficos/                                  # Gráficos PNG gerados pelo Java Swing
├── compilar_e_executar.sh                     # Script Linux/macOS
├── compilar_e_executar.bat                    # Script Windows
└── README.md                                  # Este relatório
```

#### Comandos para compilar e executar

**macOS / Linux:**
```bash
# Compila, executa o benchmark completo, gera CSVs/PNGs e abre a janela Swing
./compilar_e_executar.sh

# Benchmark completo apenas no terminal (sem abrir interface gráfica)
./compilar_e_executar.sh --headless

# Busca pontual em um arquivo específico
./compilar_e_executar.sh --buscar Amostras/Dracula-165307.txt dracula

# Abrir apenas a interface interativa Swing
./compilar_e_executar.sh --gui
```

**Windows (Prompt de Comando / PowerShell):**
```bat
compilar_e_executar.bat
compilar_e_executar.bat --buscar Amostras\MobyDick-217452.txt whale
```

**Compilação e execução manual:**
```bash
mkdir -p bin
javac -encoding UTF-8 -cp jocl-2.0.4.jar -d bin src/com/paralelismo/Main.java src/com/paralelismo/model/*.java src/com/paralelismo/algoritmos/*.java src/com/paralelismo/benchmark/*.java src/com/paralelismo/graficos/*.java

# macOS/Linux (separador ':')
java -cp bin:jocl-2.0.4.jar com.paralelismo.Main --buscar Amostras/Dracula-165307.txt dracula

# Windows (separador ';')
java -cp bin;jocl-2.0.4.jar com.paralelismo.Main --buscar Amostras\Dracula-165307.txt dracula
```

### 3.3. Conjuntos de dados testados

Os testes usaram os três arquivos fornecidos em `Amostras/` (diferentes em tamanho, idioma e frequência da palavra buscada) e um quarto arquivo maior montado temporariamente durante a execução do benchmark, concatenando os três livros 5 vezes:

| Arquivo | Tamanho | Total de palavras | Idioma / característica | Palavra buscada | Ocorrências |
| :--- | :---: | :---: | :--- | :---: | :---: |
| `Dracula-165307.txt` | 0,85 MB (890 KB) | 166.773 | Inglês — romance epistolar | `"dracula"` | **40** |
| `MobyDick-217452.txt` | 1,22 MB (1.276 KB) | 222.562 | Inglês — romance marítimo | `"whale"` | **1.244** |
| `DonQuixote-388208.txt` | 2,12 MB (2.226 KB) | 386.784 | Espanhol — texto com acentuação | `"quijote"` | **2.245** |
| `CorpusCombinado-5x.txt` | 20,95 MB (21.963 KB) | 3.880.595 | Multilíngue (3 livros repetidos 5x) | `"no"` | **37.255** |

### 3.4. Protocolo de medição e métricas

O benchmark implementado em `FrameworkBenchmark.java` executa três fases em sequência, todas na mesma JVM:

- **Inicialização OpenCL:** o contexto OpenCL e a compilação do kernel `contar_palavra` ocorrem uma única vez antes da Fase 1, evitando incluir o custo de compilação do programa C em todas as repetições.
- **Aquecimento (*warm-up*):**
  - Na **Fase 1** (comparativo principal), são executadas **3 rodadas de aquecimento** por dataset para cada algoritmo antes das medições.
  - Na **Fase 2** (escalabilidade por threads no `ParallelCPU`) e na **Fase 3** (variação de *work-items* no `ParallelGPU`), é executada **1 rodada de aquecimento** por configuração antes das medições.
- **Repetições medidas:** em todas as fases e configurações foram coletadas **5 repetições** consecutivas (acima do mínimo de 3 pedido no enunciado). Como as repetições ocorrem na mesma JVM e em sequência, trata-se de medições repetidas e não de amostras estritamente independentes.
- **Tempos registrados:**
  - **Tempo total (`tempo_total_ms`):** inclui leitura e preparação do arquivo (`Files.readString`, decodificação UTF-8, conversão para minúsculas com `toLowerCase` e criação do `char[]` — podendo aproveitar o cache do sistema operacional entre repetições) além da contagem.
  - **Tempo de processamento (`tempo_processamento_ms`):** mede apenas a etapa de contagem em memória (loop serial, execução no pool de threads ou alocação/cópia de buffers + execução do kernel + leitura de volta no OpenCL).
- **Estatísticas calculadas:** média ($\bar{x}$), mediana, desvio padrão amostral ($s$), mínimo, máximo, **speedup** ($S_p = \frac{T_{\text{serial}}}{T_p}$) e **eficiência** ($E_p = \frac{S_p}{p} \times 100\%$). Também usamos a **Lei de Amdahl** ($S_{\max}(p) = \frac{1}{(1 - P) + \frac{P}{p}}$) como referência para entender o teto de ganho no tempo total quando parte do código permanece sequencial.

Arquivos CSV produzidos em `resultados/`:
- [`resultados/resultados_detalhados.csv`](resultados/resultados_detalhados.csv) — todas as 60 repetições individuais da Fase 1;
- [`resultados/resultados_estatisticas.csv`](resultados/resultados_estatisticas.csv) — resumo estatístico da Fase 1;
- [`resultados/resultados_escalabilidade_nucleos.csv`](resultados/resultados_escalabilidade_nucleos.csv) — variação de `1, 2, 4, 8, 16` threads na Fase 2;
- [`resultados/resultados_opencl_workitems.csv`](resultados/resultados_opencl_workitems.csv) — variação de `64, 256, 1024, 2048, 8192` *work-items* na Fase 3.

---

## 4. Resultados e Discussão

### 4.1. Exemplo de saída no formato especificado (baseado na 1ª repetição do CSV)

O bloco abaixo ilustra o formato de apresentação de resultados adotado pelo programa, preenchido com os valores da **1ª repetição** de `Dracula-165307.txt` registrada em `resultados/resultados_detalhados.csv`:

```text
Arquivo: Amostras/Dracula-165307.txt | Palavra: "dracula" | Threads ParallelCPU: 10
-----------------------------------------------------------------
SerialCPU: 40 ocorrências em 4.64 ms
ParallelCPU: 40 ocorrências em 3.17 ms
ParallelGPU: 40 ocorrências em 3.99 ms
```

*(Ao executar o comando avulso `--buscar Amostras/Dracula-165307.txt dracula`, o programa imprime exatamente nesse formato, porém os tempos tendem a ser maiores na primeira chamada isolada porque não há aquecimento prévio da JVM/JIT nem cache prévio do arquivo pelo sistema operacional. Vale notar que, em `ParallelGPU.java`, a chamada `inicializarOpenCL()` — onde ocorre a criação do contexto e a compilação do kernel — acontece antes de `inicioTotal = System.nanoTime()`, ficando fora do tempo medido.)*

### 4.2. Fase 1 — Comparativo principal (`SerialCPU` vs. `ParallelCPU` vs. `ParallelGPU`)

A tabela abaixo resume as **5 repetições** da Fase 1 com `ParallelCPU` usando os **10 núcleos lógicos** do Apple M5 e `ParallelGPU` executando na **GPU Apple M5 (8 CUs)** com **2048 *work-items***:

| Dataset (palavra) | Ocorrências | Algoritmo | Média Total (ms) | Mediana (ms) | Desvio Padrão (ms) | Média Proc. (ms) | Speedup Total | Speedup Proc. |
| :--- | :---: | :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **Dracula** (`"dracula"`, 0,85 MB) | 40 | `SerialCPU` (1t) | 4,20 | 4,18 | ± 0,28 | 1,70 | 1,00x | 1,00x |
| **Dracula** (`"dracula"`, 0,85 MB) | 40 | `ParallelCPU` (10t) | **2,81** | **2,73** | ± 0,21 | **0,55** | **1,50x** | **3,09x** |
| **Dracula** (`"dracula"`, 0,85 MB) | 40 | `ParallelGPU` (8 CUs) | 3,56 | 3,47 | ± 0,24 | 1,28 | 1,18x | 1,33x |
| **MobyDick** (`"whale"`, 1,22 MB) | 1.244 | `SerialCPU` (1t) | 5,72 | 5,54 | ± 0,37 | 2,30 | 1,00x | 1,00x |
| **MobyDick** (`"whale"`, 1,22 MB) | 1.244 | `ParallelCPU` (10t) | **4,03** | **4,15** | ± 0,19 | **0,69** | **1,42x** | **3,34x** |
| **MobyDick** (`"whale"`, 1,22 MB) | 1.244 | `ParallelGPU` (8 CUs) | 4,89 | 4,84 | ± 0,24 | 1,57 | 1,17x | 1,46x |
| **DonQuixote** (`"quijote"`, 2,12 MB) | 2.245 | `SerialCPU` (1t) | 10,05 | 9,99 | ± 0,17 | 4,23 | 1,00x | 1,00x |
| **DonQuixote** (`"quijote"`, 2,12 MB) | 2.245 | `ParallelCPU` (10t) | **6,63** | **6,64** | ± 0,15 | **0,99** | **1,52x** | **4,29x** |
| **DonQuixote** (`"quijote"`, 2,12 MB) | 2.245 | `ParallelGPU` (8 CUs) | 8,44 | 8,14 | ± 0,60 | 2,57 | 1,19x | 1,64x |
| **Corpus 5x** (`"no"`, 20,95 MB) | 37.255 | `SerialCPU` (1t) | 95,62 | 94,96 | ± 1,21 | 40,95 | 1,00x | 1,00x |
| **Corpus 5x** (`"no"`, 20,95 MB) | 37.255 | `ParallelCPU` (10t) | **73,56** | **68,36** | ± 13,55 | **8,25** | **1,30x** | **4,97x** |
| **Corpus 5x** (`"no"`, 20,95 MB) | 37.255 | `ParallelGPU` (8 CUs) | 99,09 | 98,89 | ± 5,52 | 23,26 | 0,96x | 1,76x |

![Comparativo de Tempo Total nas Amostras Originais](graficos/grafico_comparativo_amostras_originais.png)

![Tempo de Processamento Puro Excluindo Leitura e Preparação do Arquivo](graficos/grafico_comparativo_processamento.png)

![Impacto do Volume de Dados no Tempo Total de Execução](graficos/grafico_impacto_tamanho_texto.png)

#### O que os números da Fase 1 mostram

1. **`ParallelCPU` foi o mais rápido nos quatro conjuntos de dados:** mesmo nos três livros menores (0,85 MB a 2,12 MB), o `ParallelCPU` com 10 threads reduziu o tempo total em cerca de 30% a 34% em relação ao `SerialCPU` (speedups totais de **1,42x a 1,52x**). Olhando só o tempo de processamento em memória, a redução foi ainda maior: de `1,70 ms` para `0,55 ms` em *Dracula* (**3,09x**), de `4,23 ms` para `0,99 ms` em *Don Quixote* (**4,29x**) e de `40,95 ms` para `8,25 ms` no *Corpus 5x* (**4,97x**).
2. **Por que o speedup total ficou em torno de 1,30x–1,52x mesmo com 10 núcleos:** no *Corpus 5x*, o `SerialCPU` gastou `95,62 ms` no total e `40,95 ms` na contagem em si. Isso significa que cerca de **57,2% do tempo** ($1 - P \approx 0{,}572$) corresponde à parte que continua sequencial: leitura e preparação do arquivo (`Files.readString`, decodificação UTF-8, `toLowerCase()` e montagem do `char[]`, mesmo com eventual aproveitamento do cache do sistema operacional). Aplicando a **Lei de Amdahl** para $p = 10$ núcleos sobre a fração paralelizável de 42,8% ($P \approx 0{,}428$):
   $$S_{\max}(10) = \frac{1}{0{,}572 + \frac{0{,}428}{10}} \approx 1{,}63\times$$
   Esse cálculo ajuda a explicar por que o ganho total não chega perto de 10x, mesmo quando o núcleo de contagem acelera quase 5x.
3. **Desempenho do `ParallelGPU` na Fase 1 (com 2048 *work-items*):** nos três livros originais, a GPU superou o `SerialCPU` tanto no tempo total (**1,17x a 1,19x**) quanto no processamento (**1,33x a 1,64x**), ficando atrás do `ParallelCPU`. Já no *Corpus 5x*, embora a etapa OpenCL (`23,26 ms`) tenha sido mais rápida que o loop serial (`40,95 ms`, ganho de **1,76x**), o tempo total médio (`99,09 ms`) ficou próximo — e ligeiramente acima — do `SerialCPU` (`95,62 ms`). Parte dessa diferença vem da parcela fora do kernel (`~75,8 ms` no `ParallelGPU` contra `~54,7 ms` no `SerialCPU`), provavelmente influenciada por alocações grandes na heap Java (vetores de ~42 MB em UTF-16) e coleta de lixo durante a sequência de execuções. Como mostra a Fase 3 abaixo, aumentar o número de *work-items* de `2048` para `8192` reduziu bastante tanto o tempo do kernel quanto o tempo total da GPU.
4. **Variabilidade nas medições:** no *Corpus 5x*, o `ParallelCPU` teve desvio padrão alto (`± 13,55 ms`), pois duas das cinco repetições oscilaram para `85,60 ms` e `90,34 ms`, enquanto as demais ficaram entre `60,78 ms` e `68,36 ms` (mediana `68,36 ms`). Com apenas 5 repetições, picos pontuais de escalonamento ou coleta de lixo (GC) afetam bastante a média.

---

### 4.3. Fase 2 — Escalabilidade por número de threads (`ParallelCPU`)

Na Fase 2, o `ParallelCPU` foi executado com **1, 2, 4, 8 e 16 threads** em cada dataset (5 repetições por configuração, após 1 aquecimento):

| Dataset | Threads | Média Total (ms) | Desvio Padrão Total (ms) | Média Proc. (ms) | Speedup Proc. ($T_1/T_p$) | Speedup Total (vs Serial) | Eficiência Total ($S_p/p$) |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **Dracula** (0,85 MB) | 1 | 4,51 | ± 0,86 | 1,82 | 1,00x | 0,93x | 93,2% |
| **Dracula** (0,85 MB) | 2 | 3,15 | ± 0,09 | 0,91 | 2,01x | 1,33x | 66,6% |
| **Dracula** (0,85 MB) | 4 | 2,82 | ± 0,07 | 0,57 | 3,17x | 1,49x | 37,3% |
| **Dracula** (0,85 MB) | **8** | **2,76** | ± 0,15 | **0,53** | **3,43x** | **1,52x** | 19,0% |
| **Dracula** (0,85 MB) | 16 | 2,79 | ± 0,14 | 0,57 | 3,21x | 1,50x | 9,4% |
| **MobyDick** (1,22 MB) | 1 | 5,80 | ± 0,32 | 2,35 | 1,00x | 0,99x | 98,6% |
| **MobyDick** (1,22 MB) | 2 | 4,51 | ± 0,20 | 1,23 | 1,91x | 1,27x | 63,4% |
| **MobyDick** (1,22 MB) | **4** | **3,81** | ± 0,12 | 0,78 | 3,01x | **1,50x** | 37,5% |
| **MobyDick** (1,22 MB) | 8 | 3,94 | ± 0,25 | **0,64** | **3,69x** | 1,45x | 18,2% |
| **MobyDick** (1,22 MB) | 16 | 3,95 | ± 0,50 | 0,71 | 3,33x | 1,45x | 9,0% |
| **DonQuixote** (2,12 MB) | 1 | 9,95 | ± 0,09 | 4,29 | 1,00x | 1,01x | 101,0% |
| **DonQuixote** (2,12 MB) | 2 | 8,05 | ± 0,31 | 2,20 | 1,95x | 1,25x | 62,4% |
| **DonQuixote** (2,12 MB) | 4 | 8,75 | ± 3,96 | 1,85 | 2,32x | 1,15x | 28,7% |
| **DonQuixote** (2,12 MB) | 8 | 8,88 | ± 1,96 | 1,61 | 2,66x | 1,13x | 14,2% |
| **DonQuixote** (2,12 MB) | **16** | **6,81** | ± 0,22 | **1,00** | **4,30x** | **1,48x** | 9,2% |
| **Corpus 5x** (20,95 MB) | 1 | 97,61 | ± 4,62 | 42,08 | 1,00x | 0,98x | 98,0% |
| **Corpus 5x** (20,95 MB) | 2 | 75,82 | ± 0,84 | 21,23 | 1,98x | 1,26x | 63,1% |
| **Corpus 5x** (20,95 MB) | 4 | 64,98 | ± 0,14 | 10,92 | 3,85x | 1,47x | 36,8% |
| **Corpus 5x** (20,95 MB) | 8 | 62,93 | ± 1,15 | 7,70 | 5,47x | 1,52x | 19,0% |
| **Corpus 5x** (20,95 MB) | **16** | **62,17** | ± 0,33 | **7,42** | **5,67x** | **1,54x** | 9,6% |

![Escalabilidade do ParallelCPU por Número de Threads](graficos/grafico_escalabilidade_nucleos.png)

![Speedup do ParallelCPU em Função do Número de Threads](graficos/grafico_speedup_nucleos.png)

#### Observações sobre escalabilidade na CPU

- **Ganho quase linear até 4 threads no arquivo maior:** no *Corpus 5x*, o tempo de processamento caiu de `42,08 ms` (1 thread) para `21,23 ms` (2 threads, **1,98x**) e `10,92 ms` (4 threads, **3,85x**).
- **Retorno decrescente entre 8 e 16 threads:** de 4 para 8 threads no *Corpus 5x*, o processamento caiu para `7,70 ms` (**5,47x**); de 8 para 16 threads, o ganho foi pequeno (`7,42 ms`, **5,67x**), ficando abaixo do limite teórico de 10 núcleos. Isso é esperado porque (i) processadores Apple Silicon combinam núcleos de desempenho e núcleos de eficiência, que processam suas fatias em ritmos diferentes; (ii) várias threads varrendo simultaneamente um vetor grande disputam largura de banda de memória; e (iii) acima de 10 threads há mais threads que núcleos lógicos disponíveis.
- **Arquivos menores saturam mais cedo:** em *Dracula* e *MobyDick*, o ganho praticamente estabilizou entre **4 e 8 threads** (com tempos médios próximos entre 4, 8 e 16 threads), já que o processamento dura menos de 1 ms e o custo de gerenciar mais threads passa a pesar.
- **Ruído pontual em *Don Quixote* (4 e 8 threads):** nas configurações de 4 e 8 threads de *Don Quixote*, a média total subiu para `8,75 ms` e `8,88 ms` com desvio padrão elevado (`± 3,96 ms` e `± 1,96 ms`), puxada por repetições isoladas (em 4 threads, a mediana foi `6,98 ms` enquanto o máximo chegou a `15,83 ms`). Como cada configuração dessa fase teve apenas 1 aquecimento e 5 repetições, pequenas interferências do sistema operacional ou da JVM aparecem mais claramente.

---

### 4.4. Fase 3 — Granularidade OpenCL (*Work-Items*) no `ParallelGPU`

Na Fase 3, variou-se o número global de *work-items* enviados ao kernel `contar_palavra` na GPU Apple M5 sobre o `CorpusCombinado-5x.txt` (20,95 MB):

| Work-Items Globais | Média Total (ms) | Mediana (ms) | Desvio Padrão Total (ms) | Kernel + Memória OpenCL (ms) | Speedup Total (vs Serial) | Speedup Proc. (vs Serial) |
| :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **64** | 175,28 | 175,42 | ± 2,21 | 119,16 | 0,55x | 0,34x |
| **256** | 92,00 | 91,82 | ± 1,97 | 35,07 | 1,04x | 1,17x |
| **1.024** | 80,57 | 82,55 | ± 4,67 | 24,80 | 1,19x | 1,65x |
| **2.048** | 73,23 | 73,42 | ± 2,42 | 17,04 | 1,31x | 2,40x |
| **8.192** | **65,33** | **65,19** | **± 0,37** | **10,12** | **1,46x** | **4,05x** |

Essa fase deixa claro o papel da granularidade na GPU:

- Com apenas **64 *work-items***, a GPU fica subutilizada — cada *work-item* precisa varrer uma fatia muito grande do texto (~340 mil caracteres), fazendo o tempo de kernel + memória subir para `119,16 ms` (quase 3x mais lento que o `SerialCPU`).
- À medida que o número de *work-items* cresce (`256 -> 1024 -> 2048 -> 8192`), o trabalho se distribui melhor pelas 8 unidades de computação da GPU Apple M5. Em **8.192 *work-items***, o tempo de kernel + memória caiu para **`10,12 ms`** (redução de **11,8x** frente a 64 *work-items* e **4,05x** mais rápido que o processamento serial na CPU), levando o tempo total a **`65,33 ms ± 0,37 ms`** — superando claramente o `SerialCPU` (`95,62 ms`) e ficando bem próximo dos melhores tempos do `ParallelCPU` (`62,17 ms`–`62,93 ms`).
- Vale notar também que, na Fase 3, o mesmo ajuste de `2048` *work-items* registrou `73,23 ms` total (`17,04 ms` de kernel + memória), melhor do que os `99,09 ms` observados na Fase 1 — um indício de que o aquecimento acumulado ao longo do benchmark e a menor variabilidade de memória favoreceram as medições posteriores.

---

## 5. Conclusão

A comparação entre `SerialCPU`, `ParallelCPU` e `ParallelGPU` no ambiente Apple M5 (10 núcleos de CPU e GPU com 8 unidades de computação) levou às seguintes conclusões:

1. **Consistência dos resultados:** ao usar a mesma definição de caractere de palavra em Java e em OpenCL C, os três algoritmos retornaram exatamente as mesmas contagens em todos os textos (40 ocorrências de `"dracula"`, 1.244 de `"whale"`, 2.245 de `"quijote"` e 37.255 de `"no"`).
2. **Melhor desempenho geral no `ParallelCPU`:** o paralelismo via `ExecutorService` reduziu o tempo total em todos os tamanhos de entrada testados, chegando a **1,52x** de speedup total em *Don Quixote* e **1,54x** no *Corpus 5x* (com até **5,67x** de speedup no processamento em memória). Nos arquivos menores (até 1,22 MB), usar entre 4 e 8 threads já entregou praticamente todo o ganho possível; no arquivo de 20,95 MB, o ganho seguiu crescendo até 8–16 threads, porém com eficiência decrescente por thread.
3. **Sensibilidade da GPU à configuração de *work-items*:** com `2048` *work-items* (padrão da Fase 1), a GPU superou o `SerialCPU` nos três livros menores, mas ficou próxima do serial no arquivo de 20,95 MB. Quando o número de *work-items* foi elevado para `8192` na Fase 3, o tempo de kernel + memória caiu para `10,12 ms` e o tempo total para `65,33 ms` (speedup total de **1,46x** sobre o `SerialCPU`), aproximando-se do desempenho do `ParallelCPU`.
4. **Limitação da parte sequencial (Lei de Amdahl):** em todos os algoritmos, mais da metade do tempo total no arquivo de 20,95 MB foi gasta fora da contagem (leitura e preparação do arquivo: `Files.readString`, decodificação UTF-8, conversão para minúsculas e criação do `char[]`, ainda que parte dos dados possa vir do cache do sistema operacional). Para reduzir ainda mais o tempo total em versões futuras, seria necessário paralelizar também a leitura e normalização em blocos (por exemplo, com `FileChannel` ou `MappedByteBuffer`) e testar arquivos ainda maiores.
5. **Limitações do experimento:** os testes foram feitos em uma única máquina (Apple M5, cuja arquitetura de memória unificada reduz o custo de transferência CPU–GPU em comparação com GPUs discretas em barramento PCIe), com 5 repetições por configuração e sem teste estatístico formal de hipóteses. Além disso, as Fases 2 e 3 usaram apenas 1 rodada de aquecimento por configuração, o que contribuiu para alguns picos de variância observados nos dados.

---

## 6. Referências

1. AMDAHL, G. M. **Validity of the single processor approach to achieving large scale computing capabilities**. In: *Proceedings of the April 18–20, 1967, Spring Joint Computer Conference (AFIPS '67)*. ACM, 1967, p. 483–485.
2. GOETZ, B. et al. **Java Concurrency in Practice**. Boston: Addison-Wesley Professional, 2006.
3. KHRONOS GROUP. **The OpenCL Specification**. Disponível em: [https://www.khronos.org/opencl/](https://www.khronos.org/opencl/).
4. JOCL — **Java bindings for OpenCL (v2.0.4)**. Disponível em: [http://www.jocl.org/](http://www.jocl.org/).
5. ORACLE. **Java Platform, Standard Edition API Specification (`java.util.concurrent`, `javax.swing`)**. Disponível em: [https://docs.oracle.com/en/java/javase/21/docs/api/](https://docs.oracle.com/en/java/javase/21/docs/api/).
6. PROJECT GUTENBERG. **Textos de domínio público utilizados como amostras** (*Dracula*, *Moby Dick* e *Don Quijote*). Disponível em: [https://www.gutenberg.org/](https://www.gutenberg.org/).

---

## 7. Anexos — Códigos das Implementações

### Anexo A — Utilitário Comum de Fronteira de Palavras (`src/com/paralelismo/algoritmos/TextoUtil.java`)

```java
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
```

### Anexo B — Implementação Serial na CPU (`src/com/paralelismo/algoritmos/SerialCPU.java`)

```java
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
```

### Anexo C — Implementação Paralela na CPU (`src/com/paralelismo/algoritmos/ParallelCPU.java`)

```java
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
```

### Anexo D — Implementação Paralela na GPU via OpenCL / JOCL 2.0.4 (`src/com/paralelismo/algoritmos/ParallelGPU.java`)

*(Abaixo são reproduzidos integralmente o kernel OpenCL C `contar_palavra` e os métodos `executar` e `executarKernelOpenCL` de `ParallelGPU.java`; a classe completa, incluindo a inicialização/seleção de dispositivo OpenCL e métodos auxiliares de metadados, está no repositório em `src/com/paralelismo/algoritmos/ParallelGPU.java`.)*

**Kernel OpenCL C (`KERNEL_SOURCE` em `ParallelGPU.java`):**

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
    if (gid >= numWorkItems) {
        return;
    }
    int maxPos = textLen - wordLen + 1;
    if (maxPos <= 0 || wordLen <= 0) {
        contagensParciais[gid] = 0;
        return;
    }
    int chunkSize = (maxPos + numWorkItems - 1) / numWorkItems;
    int start = gid * chunkSize;
    int end = start + chunkSize;
    if (end > maxPos) {
        end = maxPos;
    }
    int localCount = 0;
    for (int i = start; i < end; i++) {
        // Verifica se a posição i é o início exato de uma palavra
        if (i > 0 && is_word_char(texto[i - 1])) {
            continue;
        }
        // Verifica se i + wordLen é o final exato da palavra
        int afterPos = i + wordLen;
        if (afterPos < textLen && is_word_char(texto[afterPos])) {
            continue;
        }
        // Comparação caractere a caractere
        int match = 1;
        for (int k = 0; k < wordLen; k++) {
            if (texto[i + k] != palavra[k]) {
                match = 0;
                break;
            }
        }
        if (match) {
            localCount++;
        }
    }
    contagensParciais[gid] = localCount;
}
```

**Métodos `executar` e `executarKernelOpenCL` (reprodução integral de `ParallelGPU.java`):**

```java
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

        // Metadado informativo calculado fora da janela de medição de desempenho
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
```

### Anexo E — Link do Projeto no GitHub

Todo o código-fonte completo, scripts de compilação/execução, arquivos CSV de resultados e gráficos PNG estão disponíveis no GitHub:

**[https://github.com/LaraSLGomes/analiseComparativaParalelismo](https://github.com/LaraSLGomes/analiseComparativaParalelismo)**
