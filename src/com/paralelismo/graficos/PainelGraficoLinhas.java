package com.paralelismo.graficos;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Locale;

/**
 * Componente Swing (JPanel + Graphics2D) para renderização de gráficos de linhas
 * com múltiplas séries, marcadores, linhas tracejadas de referência e rótulos.
 */
public class PainelGraficoLinhas extends JPanel {

    public static class SerieLinhas {
        public final String nome;
        public final Color cor;
        public final double[] valoresY;
        public final boolean tracejada;
        public final boolean exibirRotulos;

        public SerieLinhas(String nome, Color cor, double[] valoresY, boolean tracejada, boolean exibirRotulos) {
            this.nome = nome;
            this.cor = cor;
            this.valoresY = valoresY;
            this.tracejada = tracejada;
            this.exibirRotulos = exibirRotulos;
        }
    }

    private final String titulo;
    private final String subtitulo;
    private final String rotuloEixoX;
    private final String rotuloEixoY;
    private final String[] rotulosX;
    private final List<SerieLinhas> series;
    private final String sufixoValor;

    public PainelGraficoLinhas(
            String titulo,
            String subtitulo,
            String rotuloEixoX,
            String rotuloEixoY,
            String[] rotulosX,
            List<SerieLinhas> series,
            String sufixoValor) {
        this.titulo = titulo;
        this.subtitulo = subtitulo;
        this.rotuloEixoX = rotuloEixoX;
        this.rotuloEixoY = rotuloEixoY;
        this.rotulosX = rotulosX;
        this.series = series;
        this.sufixoValor = sufixoValor;
        setPreferredSize(new Dimension(1120, 640));
        setBackground(Color.WHITE);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        renderizar((Graphics2D) g, getWidth(), getHeight());
    }

    public BufferedImage exportarImagem(int largura, int altura) {
        BufferedImage img = new BufferedImage(largura, altura, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        renderizar(g2, largura, altura);
        g2.dispose();
        return img;
    }

    private void renderizar(Graphics2D g2, int w, int h) {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

        g2.setColor(Color.WHITE);
        g2.fillRect(0, 0, w, h);

        int padLeft = 95;
        int padRight = 55;
        int padTop = 108;
        int padBottom = 100;

        int plotW = w - padLeft - padRight;
        int plotH = h - padTop - padBottom;
        if (plotW <= 50 || plotH <= 50) return;

        // Título e subtítulo
        g2.setColor(new Color(24, 34, 52));
        g2.setFont(new Font("SansSerif", Font.BOLD, 20));
        FontMetrics fmTitulo = g2.getFontMetrics();
        g2.drawString(titulo, (w - fmTitulo.stringWidth(titulo)) / 2, 34);

        g2.setColor(new Color(95, 108, 128));
        g2.setFont(new Font("SansSerif", Font.PLAIN, 13));
        FontMetrics fmSub = g2.getFontMetrics();
        g2.drawString(subtitulo, (w - fmSub.stringWidth(subtitulo)) / 2, 56);

        desenharLegenda(g2, w, 80);

        double maxVal = 0.0;
        for (SerieLinhas s : series) {
            for (double v : s.valoresY) {
                maxVal = Math.max(maxVal, v);
            }
        }
        double yMax = calcularTetoAgradavel(maxVal * 1.18);
        int numTicks = 5;

        // Grade horizontal
        g2.setFont(new Font("SansSerif", Font.PLAIN, 12));
        FontMetrics fmTick = g2.getFontMetrics();
        for (int i = 0; i <= numTicks; i++) {
            double frac = (double) i / numTicks;
            double val = yMax * frac;
            int y = padTop + plotH - (int) Math.round(frac * plotH);

            g2.setColor(i == 0 ? new Color(110, 120, 136) : new Color(228, 233, 240));
            g2.setStroke(new BasicStroke(i == 0 ? 1.5f : 1.0f));
            g2.drawLine(padLeft, y, padLeft + plotW, y);

            String label = formatarNumeroEixo(val);
            g2.setColor(new Color(70, 80, 96));
            g2.drawString(label, padLeft - fmTick.stringWidth(label) - 10, y + 4);
        }

        // Eixo Y
        g2.setColor(new Color(110, 120, 136));
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawLine(padLeft, padTop, padLeft, padTop + plotH);

        int nPontos = rotulosX.length;
        int[] xs = new int[nPontos];
        for (int i = 0; i < nPontos; i++) {
            double frac = (nPontos == 1) ? 0.5 : (double) i / (nPontos - 1);
            xs[i] = padLeft + 40 + (int) Math.round(frac * (plotW - 80));

            // Grade vertical leve
            g2.setColor(new Color(238, 241, 246));
            g2.setStroke(new BasicStroke(1.0f));
            g2.drawLine(xs[i], padTop, xs[i], padTop + plotH);

            // Rótulos X (até 2 linhas)
            String[] linhas = rotulosX[i].split("\n");
            for (int l = 0; l < linhas.length; l++) {
                g2.setFont(new Font("SansSerif", l == 0 ? Font.BOLD : Font.PLAIN, l == 0 ? 12 : 11));
                g2.setColor(l == 0 ? new Color(45, 55, 72) : new Color(105, 116, 134));
                FontMetrics fmXLab = g2.getFontMetrics();
                g2.drawString(linhas[l], xs[i] - fmXLab.stringWidth(linhas[l]) / 2, padTop + plotH + 22 + l * 16);
            }
        }

        // Calcula coordenadas Y de todas as séries
        int[][] todosYs = new int[series.size()][nPontos];
        for (int sIdx = 0; sIdx < series.size(); sIdx++) {
            SerieLinhas s = series.get(sIdx);
            for (int i = 0; i < s.valoresY.length; i++) {
                todosYs[sIdx][i] = padTop + plotH - (int) Math.round((s.valoresY[i] / yMax) * plotH);
            }
        }

        // Desenha linhas e marcadores
        for (int sIdx = 0; sIdx < series.size(); sIdx++) {
            SerieLinhas s = series.get(sIdx);
            int[] ys = todosYs[sIdx];

            g2.setColor(s.cor);
            if (s.tracejada) {
                g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                        10.0f, new float[]{8.0f, 6.0f}, 0.0f));
            } else {
                g2.setStroke(new BasicStroke(2.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            }

            for (int i = 0; i < ys.length - 1; i++) {
                g2.drawLine(xs[i], ys[i], xs[i + 1], ys[i + 1]);
            }

            if (!s.tracejada) {
                for (int i = 0; i < ys.length; i++) {
                    g2.setColor(Color.WHITE);
                    g2.fillOval(xs[i] - 6, ys[i] - 6, 12, 12);
                    g2.setColor(s.cor);
                    g2.fillOval(xs[i] - 4, ys[i] - 4, 8, 8);
                }
            }
        }

        // Desenha rótulos com anti-colisão vertical por coluna X
        g2.setFont(new Font("SansSerif", Font.BOLD, 11));
        FontMetrics fmV = g2.getFontMetrics();
        int alturaMinima = 16;
        for (int i = 0; i < nPontos; i++) {
            java.util.List<int[]> rotulosColuna = new java.util.ArrayList<>();
            for (int sIdx = 0; sIdx < series.size(); sIdx++) {
                SerieLinhas s = series.get(sIdx);
                if (s.exibirRotulos && i < s.valoresY.length) {
                    int yDesejado = todosYs[sIdx][i] - 11;
                    rotulosColuna.add(new int[]{sIdx, yDesejado});
                }
            }
            // Ordena de cima para baixo (menor Y primeiro)
            rotulosColuna.sort(java.util.Comparator.comparingInt(a -> a[1]));
            // Empurra rótulos colidentes para cima/baixo garantindo separação mínima
            for (int r = 1; r < rotulosColuna.size(); r++) {
                int yPrev = rotulosColuna.get(r - 1)[1];
                int yCurr = rotulosColuna.get(r)[1];
                if (yCurr - yPrev < alturaMinima) {
                    rotulosColuna.get(r)[1] = yPrev + alturaMinima;
                }
            }
            // Se algum desceu abaixo do eixo X, sobe todo o bloco suavemente
            if (!rotulosColuna.isEmpty()) {
                int ultimoY = rotulosColuna.get(rotulosColuna.size() - 1)[1];
                int limiteInferior = padTop + plotH - 6;
                if (ultimoY > limiteInferior) {
                    int deslocamento = ultimoY - limiteInferior;
                    for (int[] item : rotulosColuna) {
                        item[1] = Math.max(padTop + 14, item[1] - deslocamento);
                    }
                }
            }
            for (int[] item : rotulosColuna) {
                int sIdx = item[0];
                int yPos = item[1];
                SerieLinhas s = series.get(sIdx);
                String txt = String.format(Locale.US, "%.2f%s", s.valoresY[i], sufixoValor);
                int tx = xs[i] - fmV.stringWidth(txt) / 2;
                // Pequeno halo branco para legibilidade sobre linhas de grade
                g2.setColor(new Color(255, 255, 255, 210));
                g2.fillRoundRect(tx - 3, yPos - 11, fmV.stringWidth(txt) + 6, 14, 4, 4);
                g2.setColor(s.cor.darker());
                g2.drawString(txt, tx, yPos);
            }
        }

        // Títulos dos eixos
        g2.setFont(new Font("SansSerif", Font.BOLD, 13));
        g2.setColor(new Color(50, 62, 80));
        FontMetrics fmX = g2.getFontMetrics();
        g2.drawString(rotuloEixoX, padLeft + (plotW - fmX.stringWidth(rotuloEixoX)) / 2, h - 22);

        AffineTransform oldTx = g2.getTransform();
        g2.rotate(-Math.PI / 2.0);
        FontMetrics fmY = g2.getFontMetrics();
        g2.drawString(rotuloEixoY, -(padTop + plotH / 2 + fmY.stringWidth(rotuloEixoY) / 2), 28);
        g2.setTransform(oldTx);
    }

    private void desenharLegenda(Graphics2D g2, int larguraTotal, int yCentro) {
        g2.setFont(new Font("SansSerif", Font.BOLD, 12));
        FontMetrics fm = g2.getFontMetrics();
        int espacamento = 24;
        int larguraLegenda = 0;
        for (int i = 0; i < series.size(); i++) {
            larguraLegenda += 24 + 6 + fm.stringWidth(series.get(i).nome);
            if (i < series.size() - 1) larguraLegenda += espacamento;
        }
        int x = Math.max(20, (larguraTotal - larguraLegenda) / 2);
        for (SerieLinhas s : series) {
            g2.setColor(s.cor);
            if (s.tracejada) {
                g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                        10.0f, new float[]{5.0f, 4.0f}, 0.0f));
            } else {
                g2.setStroke(new BasicStroke(2.8f));
            }
            g2.drawLine(x, yCentro, x + 20, yCentro);
            if (!s.tracejada) {
                g2.fillOval(x + 7, yCentro - 3, 6, 6);
            }
            g2.setColor(new Color(45, 55, 72));
            g2.drawString(s.nome, x + 26, yCentro + 4);
            x += 26 + fm.stringWidth(s.nome) + espacamento;
        }
    }

    private static double calcularTetoAgradavel(double valor) {
        if (valor <= 0) return 1.0;
        double exp = Math.pow(10, Math.floor(Math.log10(valor)));
        double frac = valor / exp;
        double nice;
        if (frac <= 1.2) nice = 1.2;
        else if (frac <= 1.5) nice = 1.5;
        else if (frac <= 2.0) nice = 2.0;
        else if (frac <= 3.0) nice = 3.0;
        else if (frac <= 4.0) nice = 4.0;
        else if (frac <= 5.0) nice = 5.0;
        else if (frac <= 6.0) nice = 6.0;
        else if (frac <= 8.0) nice = 8.0;
        else nice = 10.0;
        return nice * exp;
    }

    private static String formatarNumeroEixo(double v) {
        if (v >= 100) return String.format(Locale.US, "%.0f", v);
        if (v >= 10) return String.format(Locale.US, "%.1f", v);
        return String.format(Locale.US, "%.2f", v);
    }
}
