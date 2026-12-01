package com.paralelismo.graficos;

import com.paralelismo.algoritmos.AnalisadorPalavras;
import com.paralelismo.benchmark.FrameworkBenchmark.RelatorioBenchmark;
import com.paralelismo.model.ResultadoContagem;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.File;
import java.nio.file.Path;
import java.util.Map;

/**
 * Interface gráfica Java Swing para visualização interativa dos gráficos gerados
 * e execução sob demanda dos algoritmos SerialCPU, ParallelCPU e ParallelGPU.
 */
public class JanelaVisualizacao extends JFrame {

    private final AnalisadorPalavras analisador = new AnalisadorPalavras();

    public JanelaVisualizacao(RelatorioBenchmark relatorio) {
        super("Análise Comparativa de Paralelismo — SerialCPU vs ParallelCPU vs ParallelGPU");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1200, 740);
        setLocationRelativeTo(null);

        JTabbedPane abas = new JTabbedPane();
        abas.setFont(new Font("SansSerif", Font.BOLD, 12));

        // Aba interativa para testar qualquer arquivo .txt e palavra
        abas.addTab("Execução Interativa", criarPainelInterativo());

        // Abas com os gráficos construídos a partir do benchmark
        if (relatorio != null) {
            Map<String, JPanel> paineis = GeradorGraficos.construirPaineis(relatorio);
            String[] titulosAbas = {
                    "Amostras Originais",
                    "Processamento Puro",
                    "Impacto do Tamanho",
                    "Escalabilidade (Threads)",
                    "Speedup (Threads)"
            };
            int idx = 0;
            for (JPanel painel : paineis.values()) {
                String titulo = (idx < titulosAbas.length) ? titulosAbas[idx] : "Gráfico " + (idx + 1);
                abas.addTab(titulo, painel);
                idx++;
            }
        }

        add(abas, BorderLayout.CENTER);
    }

    private JPanel criarPainelInterativo() {
        JPanel raiz = new JPanel(new BorderLayout(12, 12));
        raiz.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        raiz.setBackground(Color.WHITE);

        JPanel painelControles = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 8));
        painelControles.setBackground(new Color(245, 247, 250));
        painelControles.setBorder(BorderFactory.createTitledBorder("Configuração da Busca"));

        JTextField campoArquivo = new JTextField("Amostras/Dracula-165307.txt", 28);
        JButton btnEscolher = new JButton("Selecionar .txt...");
        JTextField campoPalavra = new JTextField("dracula", 14);
        JSpinner spinnerThreads = new JSpinner(new SpinnerNumberModel(
                Math.max(2, Runtime.getRuntime().availableProcessors()), 1, 64, 1));
        JButton btnExecutar = new JButton("Executar SerialCPU, ParallelCPU e ParallelGPU");
        btnExecutar.setBackground(new Color(37, 99, 235));
        btnExecutar.setForeground(Color.WHITE);
        btnExecutar.setFocusPainted(false);

        painelControles.add(new JLabel("Arquivo:"));
        painelControles.add(campoArquivo);
        painelControles.add(btnEscolher);
        painelControles.add(new JLabel("Palavra:"));
        painelControles.add(campoPalavra);
        painelControles.add(new JLabel("Threads CPU:"));
        painelControles.add(spinnerThreads);
        painelControles.add(btnExecutar);

        JTextArea areaSaida = new JTextArea();
        areaSaida.setEditable(false);
        areaSaida.setFont(new Font("Monospaced", Font.PLAIN, 13));
        areaSaida.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        areaSaida.setText("Selecione um arquivo .txt, informe a palavra desejada e clique em Executar.\n"
                + "As abas ao lado exibem os gráficos gerados a partir do benchmark completo.\n");

        btnEscolher.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser(new File("Amostras"));
            if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                campoArquivo.setText(chooser.getSelectedFile().getPath());
            }
        });

        btnExecutar.addActionListener(e -> {
            Path arquivo = Path.of(campoArquivo.getText().trim());
            String palavra = campoPalavra.getText().trim();
            int threads = (Integer) spinnerThreads.getValue();
            if (palavra.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Informe uma palavra para busca.", "Aviso",
                        JOptionPane.WARNING_MESSAGE);
                return;
            }
            btnExecutar.setEnabled(false);
            areaSaida.append("\n--- Executando busca por \"" + palavra + "\" em " + arquivo.getFileName() + " ---\n");

            new SwingWorker<String, Void>() {
                @Override
                protected String doInBackground() throws Exception {
                    ResultadoContagem rSerial = analisador.SerialCPU(arquivo, palavra);
                    ResultadoContagem rParCpu = analisador.ParallelCPU(arquivo, palavra, threads);
                    ResultadoContagem rParGpu = analisador.ParallelGPU(arquivo, palavra);
                    return rSerial.formatarResumo() + "\n"
                            + rParCpu.formatarResumo() + "\n"
                            + rParGpu.formatarResumo() + "\n";
                }

                @Override
                protected void done() {
                    try {
                        areaSaida.append(get());
                    } catch (Exception ex) {
                        areaSaida.append("Erro: " + ex.getMessage() + "\n");
                    } finally {
                        btnExecutar.setEnabled(true);
                    }
                }
            }.execute();
        });

        raiz.add(painelControles, BorderLayout.NORTH);
        raiz.add(new JScrollPane(areaSaida), BorderLayout.CENTER);
        return raiz;
    }

    public static void exibir(RelatorioBenchmark relatorio) {
        SwingUtilities.invokeLater(() -> {
            JanelaVisualizacao janela = new JanelaVisualizacao(relatorio);
            janela.setVisible(true);
        });
    }
}
