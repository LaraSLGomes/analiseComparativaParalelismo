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
 * Componente Swing (JPanel + Graphics2D) para renderização de gráficos de barras
 * agrupadas com barras de erro (± desvio padrão) e rótulos de valor.
 */
public class PainelGraficoBarras extends JPanel {

    public static class SerieBarras {
        public final String nome;
        public final Color cor;
        public final double[] valores;
        public final double[] erros;

        public SerieBarras(String nome, Color cor, double[] valores, double[] erros) {
            this.nome = nome;
            this.cor = cor;
            this.valores = valores;
            this.erros = erros;
        }
    }

    private final String titulo;
    private final String subtitulo;
    private final String rotuloEixoX;
    private final String rotuloEixoY;
    private final String[] categorias;
    private final List<SerieBarras> series;
    private final String sufixoValor;

    public PainelGraficoBarras(
            String titulo,
            String subtitulo,
            String rotuloEixoX,
            String rotuloEixoY,
            String[] categorias,
            List<SerieBarras> series,
            String sufixoValor) {
        this.titulo = titulo;
        this.subtitulo = subtitulo;
        this.rotuloEixoX = rotuloEixoX;
        this.rotuloEixoY = rotuloEixoY;
        this.categorias = categorias;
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

        // Fundo branco limpo
        g2.setColor(Color.WHITE);
        g2.fillRect(0, 0, w, h);

        int padLeft = 95;
        int padRight = 40;
        int padTop = 105;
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

        // Legenda horizontal acima da área de plotagem
        desenharLegenda(g2, w, 78);

        // Calcula valor máximo considerando barras de erro
        double maxVal = 0.0;
        for (SerieBarras s : series) {
            for (int i = 0; i < s.valores.length; i++) {
                double err = (s.erros != null && i < s.erros.length) ? s.erros[i] : 0.0;
                maxVal = Math.max(maxVal, s.valores[i] + err);
            }
        }
        double yMax = calcularTetoAgradavel(maxVal * 1.18);
        int numTicks = 5;

        // Grade horizontal e rótulos do eixo Y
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

        // Eixo Y vertical
        g2.setColor(new Color(110, 120, 136));
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawLine(padLeft, padTop, padLeft, padTop + plotH);

        // Barras agrupadas
        int nCats = categorias.length;
        int nSeries = series.size();
        double larguraGrupo = (double) plotW / nCats;
        double margemGrupo = larguraGrupo * 0.16;
        double areaBarras = larguraGrupo - 2 * margemGrupo;
        double espacoEntreBarras = 6.0;
        double larguraBarra = Math.max(12.0, (areaBarras - (nSeries - 1) * espacoEntreBarras) / nSeries);

        for (int c = 0; c < nCats; c++) {
            double xInicioGrupo = padLeft + c * larguraGrupo + margemGrupo;

            for (int sIdx = 0; sIdx < nSeries; sIdx++) {
                SerieBarras s = series.get(sIdx);
                double val = (c < s.valores.length) ? s.valores[c] : 0.0;
                double err = (s.erros != null && c < s.erros.length) ? s.erros[c] : 0.0;

                int x = (int) Math.round(xInicioGrupo + sIdx * (larguraBarra + espacoEntreBarras));
                int bw = (int) Math.round(larguraBarra);
                int bh = (int) Math.round((val / yMax) * plotH);
                int y = padTop + plotH - bh;

                // Barra com cantos superiores suaves
                g2.setColor(s.cor);
                g2.fillRoundRect(x, y, bw, Math.max(2, bh), 6, 6);
                if (bh > 6) {
                    g2.fillRect(x, y + bh - 4, bw, 4);
                }

                // Barra de erro (± desvio padrão)
                int yTopoLabel = y - 6;
                if (err > 0.01) {
                    int yErrTop = padTop + plotH - (int) Math.round(((val + err) / yMax) * plotH);
                    int yErrBot = padTop + plotH - (int) Math.round((Math.max(0.0, val - err) / yMax) * plotH);
                    int xMid = x + bw / 2;

                    g2.setColor(new Color(40, 48, 62));
                    g2.setStroke(new BasicStroke(1.4f));
                    g2.drawLine(xMid, yErrTop, xMid, yErrBot);
                    g2.drawLine(xMid - 4, yErrTop, xMid + 4, yErrTop);
                    g2.drawLine(xMid - 4, yErrBot, xMid + 4, yErrBot);
                    yTopoLabel = Math.min(yTopoLabel, yErrTop - 5);
                }

                // Rótulo numérico acima da barra
                String txtVal = String.format(Locale.US, "%.2f%s", val, sufixoValor);
                g2.setFont(new Font("SansSerif", Font.BOLD, 11));
                FontMetrics fmVal = g2.getFontMetrics();
                int tx = x + (bw - fmVal.stringWidth(txtVal)) / 2;
                g2.setColor(new Color(30, 40, 56));
                g2.drawString(txtVal, tx, Math.max(padTop + 12, yTopoLabel));
            }

            // Rótulo da categoria no eixo X (suporta 2 linhas separadas por '\n')
            g2.setFont(new Font("SansSerif", Font.BOLD, 12));
            g2.setColor(new Color(45, 55, 72));
            String[] linhas = categorias[c].split("\n");
            int xCentroGrupo = (int) Math.round(padLeft + (c + 0.5) * larguraGrupo);
            for (int l = 0; l < linhas.length; l++) {
                FontMetrics fmCat = g2.getFontMetrics();
                if (l > 0) {
                    g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
                    g2.setColor(new Color(105, 116, 134));
                    fmCat = g2.getFontMetrics();
                }
                g2.drawString(linhas[l], xCentroGrupo - fmCat.stringWidth(linhas[l]) / 2, padTop + plotH + 22 + l * 16);
            }
        }

        // Título do eixo X
        g2.setFont(new Font("SansSerif", Font.BOLD, 13));
        g2.setColor(new Color(50, 62, 80));
        FontMetrics fmX = g2.getFontMetrics();
        g2.drawString(rotuloEixoX, padLeft + (plotW - fmX.stringWidth(rotuloEixoX)) / 2, h - 22);

        // Título do eixo Y (rotacionado 90 graus)
        AffineTransform oldTx = g2.getTransform();
        g2.rotate(-Math.PI / 2.0);
        FontMetrics fmY = g2.getFontMetrics();
        g2.drawString(rotuloEixoY, -(padTop + plotH / 2 + fmY.stringWidth(rotuloEixoY) / 2), 28);
        g2.setTransform(oldTx);
    }

    private void desenharLegenda(Graphics2D g2, int larguraTotal, int yCentro) {
        g2.setFont(new Font("SansSerif", Font.BOLD, 12));
        FontMetrics fm = g2.getFontMetrics();
        int espacamento = 26;
        int larguraLegenda = 0;
        for (int i = 0; i < series.size(); i++) {
            larguraLegenda += 16 + 6 + fm.stringWidth(series.get(i).nome);
            if (i < series.size() - 1) larguraLegenda += espacamento;
        }
        int x = (larguraTotal - larguraLegenda) / 2;
        for (SerieBarras s : series) {
            g2.setColor(s.cor);
            g2.fillRoundRect(x, yCentro - 6, 14, 14, 4, 4);
            g2.setColor(new Color(45, 55, 72));
            g2.drawString(s.nome, x + 20, yCentro + 5);
            x += 20 + fm.stringWidth(s.nome) + espacamento;
        }
    }

    private static double calcularTetoAgradavel(double valor) {
        if (valor <= 0) return 10.0;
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
