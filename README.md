# Análise Comparativa de Algoritmos com Uso de Paralelismo

> **Disciplina:** Computação Paralela
> **Alunos:** André Lima Morais (2410378) e Lara Stephanny (2410494)
> **Repositório no GitHub:** [https://github.com/LaraSLGomes/analiseComparativaParalelismo](https://github.com/LaraSLGomes/analiseComparativaParalelismo)

---

## 1. Resumo

Este trabalho compara o desempenho de três algoritmos de busca e contagem de palavras em arquivos de texto implementados em Java: uma versão serial na CPU (`SerialCPU`), uma versão paralela na CPU com pool de threads (`ParallelCPU`) e uma versão paralela na GPU com OpenCL (`ParallelGPU`) usando a biblioteca JOCL 2.0.4.

Os testes foram executados em um computador com chip Apple M5 (10 núcleos lógicos de CPU e GPU Apple M5 com 8 unidades de computação), rodando macOS 27.2.1 e Java 26.0.1. Como entrada, usamos os três textos da pasta `Amostras/` (`Dracula-165307.txt` com 0,85 MB, `MobyDick-217452.txt` com 1,22 MB e `DonQuixote-388208.txt` com 2,12 MB) e um quarto texto maior gerado durante o benchmark ao concatenar os três livros 5 vezes (`CorpusCombinado-5x.txt`, 20,95 MB). Em cada cenário foram registradas 5 repetições em arquivos CSV, a partir dos quais foram gerados gráficos usando Java Swing (`Graphics2D`). Também testamos a variação no número de threads da CPU (`1, 2, 4, 8, 16`) e no número de *work-items* da GPU (`64` a `8192`). Os três algoritmos produziram a mesma contagem exata de palavras em todos os arquivos. O `ParallelCPU` obteve os menores tempos médios totais em todos os cenários (chegando a 5,67x de ganho na etapa de contagem do arquivo de 20,95 MB), enquanto o desempenho do `ParallelGPU` variou bastante conforme o número de *work-items* configurado. Em todos os casos, o ganho no tempo total ficou limitado pela parcela sequencial de leitura e preparação do texto.

---

## 2. Introdução

Contar ocorrências de palavras em textos grandes é uma tarefa comum em indexação, análise de logs e processamento de documentos. Com processadores multicore e GPUs disponíveis em máquinas comuns, dividir o trabalho entre threads na CPU ou enviar o processamento para a GPU pode reduzir o tempo de execução, desde que o ganho compense o custo de coordenação das threads ou de transferência dos dados.

Neste projeto foram implementadas três versões em Java para o mesmo problema. Cada método recebe o caminho de um arquivo `.txt` e uma palavra de busca, ignora diferenças entre maiúsculas e minúsculas (*case-insensitive*) e retorna a contagem de ocorrências junto com o tempo de execução:

1. `SerialCPU`: percorre o texto do início ao fim em uma única thread usando um loop simples, identificando cada palavra e comparando com a palavra buscada.
2. `ParallelCPU`: usa um pool fixo de threads (`Executors.newFixedThreadPool`), divide o vetor de caracteres em blocos alinhados fora de palavras (para não cortar nenhuma palavra ao meio) e soma os resultados dos `Future<long[]>`. Por padrão usa `Runtime.getRuntime().availableProcessors()`, mas aceita um número explícito de threads.
3. `ParallelGPU`: usa OpenCL através da biblioteca JOCL 2.0.4. O texto normalizado (`char[]`, tratado como `ushort*` em UTF-16) e a palavra alvo são enviados para buffers na memória do dispositivo OpenCL, onde roda o kernel `contar_palavra`. Cada *work-item* percorre uma faixa de posições iniciais do texto, conta as ocorrências em uma variável local e grava o total parcial no vetor de saída, evitando contenção em operações atômicas na memória global. O código tenta selecionar uma GPU (`CL_DEVICE_TYPE_GPU`) primeiro e só usa outro dispositivo (`CL_DEVICE_TYPE_ALL`) caso a máquina não tenha GPU compatível.

### Consistência da contagem entre CPU e GPU

Um erro comum ao comparar CPU e GPU nesse tipo de problema é contar palavras inteiras na CPU enquanto a GPU faz busca por substring (o que contaria `"no"` dentro de `"not"`, por exemplo). Para evitar diferenças na contagem, as três versões aplicam a mesma regra de caractere de palavra (`ehCaracterePalavra` em Java e `is_word_char` em OpenCL C), considerando letras ASCII, dígitos e letras acentuadas Latin-1 (`á, é, í, ó, ú, ñ, ç`), usadas no texto em espanhol de *Don Quixote*. Durante o benchmark, o código compara as contagens dos três métodos e interrompe a execução caso haja divergência.

---

## 3. Metodologia

### 3.1. Ambiente utilizado nos testes

Os CSVs e gráficos deste repositório foram gerados na seguinte configuração:

| Item | Configuração registrada |
| :--- | :--- |
| **Sistema Operacional** | macOS 27.2.1 (build `26B131`, Apple Silicon) |
| **JDK / JVM** | Java(TM) SE 26.0.1 (build `26.0.1+8-34`, Java HotSpot(TM) 64-Bit Server VM) |
| **Processador (CPU)** | Apple M5 (10 núcleos lógicos disponíveis para a JVM, `availableProcessors() = 10`) |
| **Dispositivo OpenCL (GPU)** | Apple M5 (`CL_DEVICE_TYPE_GPU`, 8 unidades de computação) |
| **Biblioteca OpenCL em Java** | `jocl-2.0.4.jar` |
| **Configuração padrão na Fase 1** | `SerialCPU`: 1 thread; `ParallelCPU`: 10 threads; `ParallelGPU`: 2048 *work-items* |

### 3.2. Requisitos, biblioteca externa e instruções de execução

O projeto usa apenas o JDK padrão e uma única biblioteca externa, já incluída no repositório para facilitar a execução na correção:

- JDK 17 ou superior: traz `javac`, `java` e `javax.swing` (os gráficos são desenhados direto com `Graphics2D`, sem dependências externas).
- `jocl-2.0.4.jar`: deve ficar na pasta raiz do projeto (`analiseComparativaParalelismo/jocl-2.0.4.jar`), onde já está salvo. O `.jar` inclui as classes `org.jocl.*` e as bibliotecas nativas para Windows, macOS e Linux.
- Driver OpenCL do sistema operacional: no macOS e no Windows normalmente já vem instalado com o driver da GPU (Apple, NVIDIA, AMD ou Intel). No Linux (Ubuntu/Debian), é preciso instalar o ICD da GPU (`nvidia-opencl-icd`, `intel-opencl-icd` ou `mesa-opencl-icd`) ou, em máquinas sem GPU física, `sudo apt-get install ocl-icd-opencl-dev pocl-opencl-icd` (o pacote `ocl-icd-opencl-dev` fornece o `libOpenCL.so` usado pelo JOCL).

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
│   │   ├── AnalisadorPalavras.java            # Metodos SerialCPU, ParallelCPU e ParallelGPU
│   │   ├── SerialCPU.java                     # Contagem serial em CPU
│   │   ├── ParallelCPU.java                   # Contagem paralela com ExecutorService
│   │   ├── ParallelGPU.java                   # Contagem paralela com OpenCL / JOCL 2.0.4
│   │   └── TextoUtil.java                     # Leitura UTF-8 e regra de caractere de palavra
│   ├── benchmark/
│   │   ├── FrameworkBenchmark.java            # Execucao das 3 fases de teste
│   │   └── ExportadorCSV.java                 # Escrita dos arquivos CSV
│   ├── graficos/
│   │   ├── PainelGraficoBarras.java           # Grafico de barras agrupadas (Swing)
│   │   ├── PainelGraficoLinhas.java           # Grafico de linhas/speedup (Swing)
│   │   ├── GeradorGraficos.java               # Exportacao dos graficos em PNG
│   │   └── JanelaVisualizacao.java            # Janela interativa Swing
│   └── model/
│       ├── ResultadoContagem.java             # Dados de uma repeticao
│       └── EstatisticaResumo.java             # Media, mediana, desvio padrao, speedup e eficiencia
├── resultados/                                # CSVs gerados pelo benchmark
├── graficos/                                  # Graficos PNG gerados pelo Java Swing
├── compilar_e_executar.sh                     # Script Linux/macOS
├── compilar_e_executar.bat                    # Script Windows
└── README.md                                  # Este relatorio
```

#### Como compilar e executar

No macOS ou Linux:
```bash
# Compila, roda o benchmark completo, gera CSVs/PNGs e abre a janela Swing
./compilar_e_executar.sh

# Benchmark completo apenas no terminal (sem abrir janela)
./compilar_e_executar.sh --headless

# Busca avulsa em um arquivo especifico
./compilar_e_executar.sh --buscar Amostras/Dracula-165307.txt dracula

# Abrir apenas a interface grafica Swing
./compilar_e_executar.sh --gui
```

No Windows (Prompt de Comando ou PowerShell):
```bat
compilar_e_executar.bat
compilar_e_executar.bat --buscar Amostras\MobyDick-217452.txt whale
```

Compilação e execução manual:
```bash
mkdir -p bin
javac -encoding UTF-8 -cp jocl-2.0.4.jar -d bin src/com/paralelismo/Main.java src/com/paralelismo/model/*.java src/com/paralelismo/algoritmos/*.java src/com/paralelismo/benchmark/*.java src/com/paralelismo/graficos/*.java

# macOS/Linux (separador ':')
java -cp bin:jocl-2.0.4.jar com.paralelismo.Main --buscar Amostras/Dracula-165307.txt dracula

# Windows (separador ';')
java -cp bin;jocl-2.0.4.jar com.paralelismo.Main --buscar Amostras\Dracula-165307.txt dracula
```

### 3.3. Conjuntos de dados testados

Os testes usaram os três arquivos fornecidos em `Amostras/` (variando tamanho, idioma e quantidade de ocorrências da palavra buscada) e um quarto texto maior criado temporariamente durante o benchmark, concatenando os três livros 5 vezes:

| Arquivo | Tamanho | Total de palavras | Idioma / característica | Palavra buscada | Ocorrências |
| :--- | :---: | :---: | :--- | :---: | :---: |
| `Dracula-165307.txt` | 0,85 MB (890 KB) | 166.773 | Inglês (romance epistolar) | `"dracula"` | **40** |
| `MobyDick-217452.txt` | 1,22 MB (1.276 KB) | 222.562 | Inglês (romance marítimo) | `"whale"` | **1.244** |
| `DonQuixote-388208.txt` | 2,12 MB (2.226 KB) | 386.784 | Espanhol (texto com acentuação) | `"quijote"` | **2.245** |
| `CorpusCombinado-5x.txt` | 20,95 MB (21.963 KB) | 3.880.595 | Multilíngue (3 livros repetidos 5x) | `"no"` | **37.255** |

### 3.4. Protocolo de medição e métricas

O benchmark em `FrameworkBenchmark.java` executa três fases na mesma JVM:

- O contexto OpenCL e a compilação do kernel `contar_palavra` são feitos uma única vez antes da Fase 1, fora das janelas de medição.
- Na Fase 1 (comparativo principal), rodam **3 aquecimentos** por dataset para cada algoritmo antes das medições. Na Fase 2 (escalabilidade por threads no `ParallelCPU`) e na Fase 3 (variação de *work-items* no `ParallelGPU`), roda **1 aquecimento** por configuração antes das medições.
- Em todas as fases e configurações foram coletadas **5 repetições** consecutivas (acima do mínimo de 3 pedido na atividade). Como todas ocorrem na mesma JVM em sequência, tratamos os dados como repetições medidas, e não como amostras estritamente independentes.
- Foram registrados dois tempos por execução: o **tempo total (`tempo_total_ms`)**, que inclui leitura e preparação do arquivo (`Files.readString`, decodificação UTF-8, `toLowerCase` e conversão para `char[]`, podendo aproveitar o cache do sistema operacional entre repetições) além da contagem; e o **tempo de processamento (`tempo_processamento_ms`)**, que mede apenas a etapa de contagem em memória (loop serial, pool de threads ou alocação/cópia de buffers + execução do kernel + leitura do retorno no OpenCL).
- A partir das 5 repetições, o programa calcula média ($\bar{x}$), mediana, desvio padrão amostral ($s$), mínimo, máximo, speedup ($S_p = \frac{T_{\text{serial}}}{T_p}$) e eficiência ($E_p = \frac{S_p}{p} \times 100\%$). Também usamos a Lei de Amdahl ($S_{\max}(p) = \frac{1}{(1 - P) + \frac{P}{p}}$) para estimar o limite de ganho no tempo total considerando a fração sequencial do código.

Arquivos CSV gravados em `resultados/`:
- [`resultados/resultados_detalhados.csv`](resultados/resultados_detalhados.csv): todas as 60 repetições individuais da Fase 1;
- [`resultados/resultados_estatisticas.csv`](resultados/resultados_estatisticas.csv): resumo estatístico da Fase 1;
- [`resultados/resultados_escalabilidade_nucleos.csv`](resultados/resultados_escalabilidade_nucleos.csv): variação de `1, 2, 4, 8, 16` threads na Fase 2;
- [`resultados/resultados_opencl_workitems.csv`](resultados/resultados_opencl_workitems.csv): variação de `64, 256, 1024, 2048, 8192` *work-items* na Fase 3.

---

## 4. Resultados e Discussão

### 4.1. Exemplo de saída no formato especificado (baseado na 1ª repetição do CSV)

O bloco abaixo mostra o formato de exibição adotado pelo programa, preenchido com os valores da 1ª repetição de `Dracula-165307.txt` registrada em `resultados/resultados_detalhados.csv`:

```text
Arquivo: Amostras/Dracula-165307.txt | Palavra: "dracula" | Threads ParallelCPU: 10
-----------------------------------------------------------------
SerialCPU: 40 ocorrências em 4.64 ms
ParallelCPU: 40 ocorrências em 3.17 ms
ParallelGPU: 40 ocorrências em 3.99 ms
```

*(Ao executar o comando avulso `--buscar Amostras/Dracula-165307.txt dracula`, o programa imprime exatamente nesse formato, mas os tempos tendem a ser maiores na primeira chamada isolada porque não há aquecimento prévio da JVM/JIT nem cache prévio do arquivo no sistema operacional. Em `ParallelGPU.java`, a chamada `inicializarOpenCL()`, onde ocorre a criação do contexto e a compilação do kernel, acontece antes de `inicioTotal = System.nanoTime()`, ficando fora do tempo medido.)*

### 4.2. Fase 1: Comparativo principal (`SerialCPU` vs. `ParallelCPU` vs. `ParallelGPU`)

A tabela abaixo resume as 5 repetições da Fase 1 com `ParallelCPU` usando os 10 núcleos lógicos do Apple M5 e `ParallelGPU` executando na GPU Apple M5 (8 CUs) com 2048 *work-items*:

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

#### Análise dos resultados da Fase 1

Nos quatro conjuntos de dados, o `ParallelCPU` com 10 threads obteve o menor tempo médio. Mesmo nos três livros originais (0,85 MB a 2,12 MB), o tempo total caiu entre 30% e 34% em relação ao `SerialCPU` (speedups totais de 1,42x a 1,52x). Quando isolamos apenas a etapa de contagem em memória, a diferença fica ainda mais clara: de `1,70 ms` para `0,55 ms` em *Dracula* (3,09x), de `4,23 ms` para `0,99 ms` em *Don Quixote* (4,29x) e de `40,95 ms` para `8,25 ms` no *Corpus 5x* (4,97x).

O motivo de o speedup total ficar entre 1,30x e 1,52x, mesmo com 10 núcleos, aparece ao comparar o tempo total com o tempo de processamento no *Corpus 5x*. O `SerialCPU` levou `95,62 ms` no total e `40,95 ms` na contagem em si, o que significa que cerca de 57,2% do tempo ($1 - P \approx 0{,}572$) corresponde à parte sequencial de leitura e preparação do arquivo (`Files.readString`, decodificação UTF-8, `toLowerCase()` e montagem do `char[]`, mesmo com eventual uso do cache do sistema operacional). Aplicando a Lei de Amdahl para $p = 10$ núcleos sobre a fração paralelizável de 42,8% ($P \approx 0{,}428$):

$$S_{\max}(10) = \frac{1}{0{,}572 + \frac{0{,}428}{10}} \approx 1{,}63\times$$

Isso explica por que o ganho no tempo total fica bem abaixo de 10x, mesmo quando a contagem em memória roda quase 5 vezes mais rápido.

No caso do `ParallelGPU` com o padrão de 2048 *work-items* da Fase 1, a GPU foi mais rápida que o `SerialCPU` nos três livros menores tanto no tempo total (1,17x a 1,19x) quanto no processamento (1,33x a 1,64x), ficando atrás do `ParallelCPU`. No *Corpus 5x*, a etapa OpenCL (`23,26 ms`) continuou mais rápida que o loop serial (`40,95 ms`, ganho de 1,76x), mas o tempo total médio (`99,09 ms`) ficou próximo e um pouco acima do `SerialCPU` (`95,62 ms`). Essa diferença ocorreu fora do kernel (`~75,8 ms` no `ParallelGPU` contra `~54,7 ms` no `SerialCPU`), provavelmente por conta de alocações grandes na heap Java (vetores de ~42 MB em UTF-16) e pausas de coleta de lixo durante a sequência de execuções. Como mostra a Fase 3, aumentar os *work-items* para 8192 reduziu bastante tanto o tempo do kernel quanto o tempo total da GPU.

Também houve variabilidade maior no *Corpus 5x*: o `ParallelCPU` teve desvio padrão de `± 13,55 ms` porque duas das cinco repetições subiram para `85,60 ms` e `90,34 ms`, enquanto as outras ficaram entre `60,78 ms` e `68,36 ms` (mediana de `68,36 ms`). Com 5 repetições, oscilações pontuais de coleta de lixo ou escalonamento pesam bastante na média.

---

### 4.3. Fase 2: Escalabilidade por número de threads (`ParallelCPU`)

Na Fase 2, o `ParallelCPU` foi testado com 1, 2, 4, 8 e 16 threads em cada dataset (5 repetições por configuração após 1 aquecimento):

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

#### Análise da escalabilidade na CPU

No arquivo maior (*Corpus 5x*), o ganho no tempo de processamento acompanhou de perto o número de threads até 4 threads: caiu de `42,08 ms` (1 thread) para `21,23 ms` (2 threads, 1,98x) e `10,92 ms` (4 threads, 3,85x). Entre 4 e 8 threads caiu para `7,70 ms` (5,47x), e de 8 para 16 threads a melhora foi pequena (`7,42 ms`, 5,67x), ficando abaixo do teto de 10 núcleos. Três fatores ajudam a explicar esse comportamento: chips Apple Silicon misturam núcleos de desempenho e núcleos de eficiência (que terminam suas partições em velocidades diferentes), várias threads lendo ao mesmo tempo disputam largura de banda de memória, e com 16 threads já existem mais threads do que os 10 núcleos lógicos disponíveis.

Nos textos menores (*Dracula* e *MobyDick*), o ganho praticamente parou entre 4 e 8 threads, com tempos médios muito próximos entre 4, 8 e 16 threads. Como a contagem já dura menos de 1 ms, criar mais threads não traz redução prática.

Em *Don Quixote*, as rodadas com 4 e 8 threads tiveram médias mais altas (`8,75 ms ± 3,96 ms` e `8,88 ms ± 1,96 ms`), puxadas por repetições isoladas com pico de latência (em 4 threads, a mediana foi `6,98 ms`, mas o máximo chegou a `15,83 ms`). Como cada configuração da Fase 2 teve apenas 1 aquecimento e 5 repetições, oscilações pontuais do sistema operacional ou da JVM ficaram mais visíveis.

---

### 4.4. Fase 3: Granularidade OpenCL (*Work-Items*) no `ParallelGPU`

Na Fase 3, variamos a quantidade global de *work-items* enviados ao kernel `contar_palavra` na GPU Apple M5 sobre o `CorpusCombinado-5x.txt` (20,95 MB):

| Work-Items Globais | Média Total (ms) | Mediana (ms) | Desvio Padrão Total (ms) | Kernel + Memória OpenCL (ms) | Speedup Total (vs Serial) | Speedup Proc. (vs Serial) |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **64** | 175,28 | 175,42 | ± 2,21 | 119,16 | 0,55x | 0,34x |
| **256** | 92,00 | 91,82 | ± 1,97 | 35,07 | 1,04x | 1,17x |
| **1.024** | 80,57 | 82,55 | ± 4,67 | 24,80 | 1,19x | 1,65x |
| **2.048** | 73,23 | 73,42 | ± 2,42 | 17,04 | 1,31x | 2,40x |
| **8.192** | **65,33** | **65,19** | **± 0,37** | **10,12** | **1,46x** | **4,05x** |

Os números mostram como o desempenho na GPU depende da quantidade de *work-items*:

- Com 64 *work-items*, cada unidade de execução precisa varrer uma fatia muito grande do texto (~340 mil caracteres), subutilizando a GPU e elevando o tempo de kernel + memória para `119,16 ms` (quase 3 vezes mais lento que o `SerialCPU`).
- Conforme o número de *work-items* aumenta (`256 -> 1024 -> 2048 -> 8192`), o trabalho fica melhor distribuído nas 8 unidades de computação da GPU Apple M5. Em 8.192 *work-items*, o tempo de kernel + memória caiu para `10,12 ms` (11,8x menor que com 64 *work-items* e 4,05x mais rápido que o processamento serial na CPU), levando o tempo total para `65,33 ms ± 0,37 ms`. Nesse ponto, a GPU superou com folga o `SerialCPU` (`95,62 ms`) e ficou próxima dos melhores tempos do `ParallelCPU` (`62,17 ms` a `62,93 ms`).
- Na Fase 3, a configuração de 2048 *work-items* também registrou tempo melhor (`73,23 ms` total e `17,04 ms` de kernel + memória) do que os `99,09 ms` medidos na Fase 1, provavelmente pelo aquecimento acumulado da JVM e menor oscilação de memória ao longo do benchmark.

---

## 5. Conclusão

Os testes com `SerialCPU`, `ParallelCPU` e `ParallelGPU` no Mac com Apple M5 (10 núcleos de CPU e GPU com 8 CUs, macOS 27.2.1 e Java 26.0.1) permitiram observar alguns pontos principais:

1. Usar a mesma regra de fronteira de palavras em Java e no kernel OpenCL garantiu contagens idênticas nos três métodos para todos os arquivos (40 ocorrências de `"dracula"`, 1.244 de `"whale"`, 2.245 de `"quijote"` e 37.255 de `"no"`).
2. O `ParallelCPU` com `ExecutorService` teve o melhor desempenho geral, reduzindo o tempo total em todos os tamanhos de arquivo e alcançando até 1,52x de speedup total em *Don Quixote* e 1,54x no *Corpus 5x* (com até 5,67x na etapa de contagem). Nos textos menores (até 1,22 MB), entre 4 e 8 threads já se atinge praticamente todo o ganho; no texto de 20,95 MB houve melhora até 8-16 threads, mas com eficiência menor por thread.
3. O `ParallelGPU` com JOCL 2.0.4 mostrou forte dependência da quantidade de *work-items*. Com 2048 *work-items* na Fase 1, ficou à frente do `SerialCPU` nos três livros menores e próximo no *Corpus 5x*. Ao aumentar para 8192 *work-items* na Fase 3, o tempo de kernel + memória caiu para `10,12 ms` e o tempo total para `65,33 ms` (speedup total de 1,46x sobre o `SerialCPU`), ficando próximo do `ParallelCPU`.
4. Em todos os algoritmos, mais da metade do tempo total no arquivo de 20,95 MB foi gasta fora da contagem, na leitura e preparação do arquivo (`Files.readString`, decodificação UTF-8, `toLowerCase()` e criação do `char[]`, ainda que parte dos dados possa vir do cache do sistema operacional). Como indica a Lei de Amdahl, reduzir ainda mais o tempo total exigiria paralelizar também a leitura e a normalização em blocos (por exemplo, usando `FileChannel` ou `MappedByteBuffer`).
5. Como limitações do trabalho, os testes rodaram em uma única máquina (Apple M5, cuja memória unificada reduz o custo de transferência entre CPU e GPU comparado a GPUs dedicadas via PCIe), com 5 repetições por configuração e sem teste estatístico formal de hipóteses. Além disso, o uso de apenas 1 aquecimento por configuração nas Fases 2 e 3 contribuiu para alguns picos de variação registrados nos CSVs.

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

### Anexo A — Utilitário de Fronteira de Palavras (`src/com/paralelismo/algoritmos/TextoUtil.java`)

```java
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
```

### Anexo B — Implementação Serial na CPU (`src/com/paralelismo/algoritmos/SerialCPU.java`)

```java
package com.paralelismo.algoritmos;

import com.paralelismo.model.ResultadoContagem;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

// Contagem serial na CPU usando loop simples sobre cada palavra do texto
public class SerialCPU {

    public static ResultadoContagem executar(Path caminhoArquivo, String palavra) throws IOException {
        return executar(caminhoArquivo, palavra, 1);
    }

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

    // Retorna [ocorrencias, totalPalavras]
    public static long[] contarPalavrasSerial(char[] textoChars, char[] alvoChars) {
        int len = textoChars.length;
        int wordLen = alvoChars.length;
        long ocorrencias = 0;
        long totalPalavras = 0;

        int i = 0;
        while (i < len) {
            while (i < len && !TextoUtil.ehCaracterePalavra(textoChars[i])) {
                i++;
            }
            if (i >= len) {
                break;
            }
            int inicioPalavra = i;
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

// Contagem paralela na CPU dividindo o texto entre threads de um ExecutorService
public class ParallelCPU {

    public static ResultadoContagem executar(Path caminhoArquivo, String palavra) throws IOException {
        return executar(caminhoArquivo, palavra, Runtime.getRuntime().availableProcessors(), 1);
    }

    public static ResultadoContagem executar(Path caminhoArquivo, String palavra, int numThreads) throws IOException {
        return executar(caminhoArquivo, palavra, numThreads, 1);
    }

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

    public static long[] contarPalavrasParalelo(char[] textoChars, char[] alvoChars, int numThreads) {
        int len = textoChars.length;
        if (len == 0 || alvoChars.length == 0) {
            return new long[]{0, 0};
        }

        // Pontos de corte fora de palavras para nao dividir nenhuma palavra ao meio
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

    private static int[] calcularParticoesAlinhadas(char[] textoChars, int numThreads) {
        int len = textoChars.length;
        int blocos = Math.min(numThreads, Math.max(1, len / 64));
        int[] pontos = new int[blocos + 1];
        pontos[0] = 0;
        pontos[blocos] = len;

        int tamanhoBase = len / blocos;
        for (int i = 1; i < blocos; i++) {
            int corte = Math.max(pontos[i - 1], i * tamanhoBase);
            // Avanca ate o fim da palavra atual se o corte cair no meio dela
            while (corte < len && TextoUtil.ehCaracterePalavra(textoChars[corte])) {
                corte++;
            }
            pontos[i] = corte;
        }
        return pontos;
    }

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

*(Abaixo estão reproduzidos integralmente o kernel OpenCL C `contar_palavra` e os métodos `executar` e `executarKernelOpenCL` de `ParallelGPU.java`. A classe completa, com a inicialização OpenCL e leitura de informações do dispositivo, está em `src/com/paralelismo/algoritmos/ParallelGPU.java`.)*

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
        if (i > 0 && is_word_char(texto[i - 1])) {
            continue;
        }
        int afterPos = i + wordLen;
        if (afterPos < textLen && is_word_char(texto[afterPos])) {
            continue;
        }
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

**Métodos `executar` e `executarKernelOpenCL` (`ParallelGPU.java`):**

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
```

### Anexo E — Link do Projeto no GitHub

Todo o código-fonte completo, scripts de compilação/execução, arquivos CSV de resultados e gráficos PNG estão disponíveis no GitHub:

**[https://github.com/LaraSLGomes/analiseComparativaParalelismo](https://github.com/LaraSLGomes/analiseComparativaParalelismo)**
