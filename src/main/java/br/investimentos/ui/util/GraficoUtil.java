package br.investimentos.ui.util;

import org.jfree.chart.axis.Axis;
import org.jfree.chart.axis.CategoryAxis;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.axis.ValueAxis;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.Plot;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.category.CategoryItemRendererState;
import org.jfree.chart.renderer.category.LineAndShapeRenderer;
import org.jfree.chart.renderer.xy.XYItemRendererState;
import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
import org.jfree.chart.plot.PlotRenderingInfo;
import org.jfree.chart.ui.RectangleEdge;
import org.jfree.data.category.CategoryDataset;
import org.jfree.data.xy.XYDataset;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Estilo único dos gráficos de pontos (JFreeChart). Protótipo das variações:
 * {@code docs/prototipos/graficos-pontos.html}.
 * <ul>
 *   <li>{@link #rendererArea}: linha com área em degradê, só o último ponto destacado (Valor da cota).</li>
 *   <li>{@link #rendererHastes}: haste vertical da base até o ponto, sem linha ligando (Dividendos).</li>
 *   <li>{@link #rendererAneis}: curva suavizada com pontos ocos (Rendimento mensal/acumulado).</li>
 * </ul>
 */
public final class GraficoUtil {

    private GraficoUtil() {}

    // ── Tokens (espelham styles.css) ─────────────────────────────────────
    public static final Color FUNDO_CARD = new Color(0x16, 0x1b, 0x22);
    public static final Color BORDA      = new Color(0x2a, 0x34, 0x41);
    public static final Color FUNDO_HOVER = new Color(0x1c, 0x22, 0x30);
    public static final Color TEXTO      = new Color(0xe6, 0xed, 0xf3);
    public static final Color TEXTO_MUDO = new Color(0x7d, 0x8f, 0xa0);
    public static final Color VERDE      = new Color(0x3f, 0xb9, 0x50);
    public static final Color VERMELHO   = new Color(0xf8, 0x51, 0x49);
    public static final Color AZUL       = new Color(0x58, 0xa6, 0xff);
    public static final Color ROXO       = new Color(0xbc, 0x8c, 0xff);
    public static final Color AMBAR      = new Color(0xe3, 0xb3, 0x41);

    /** Raio do ponto (px) e espessura da linha (px) escolhidos no protótipo. */
    public static final float RAIO_PONTO = 2.5f;
    public static final float LINHA      = 1.5f;
    /** Acima disso os pontos individuais somem e fica só a linha. */
    public static final int MAX_PONTOS_VISIVEIS = 120;

    public static final Font FONTE_EIXO    = new Font("SansSerif", Font.PLAIN, 11);
    /** Rótulos dentro do gráfico (ex.: fatias da pizza). */
    public static final Font FONTE_ROTULO  = new Font("SansSerif", Font.PLAIN, 10);

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    public static Color comAlfa(Color c, double alfa) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) Math.round(alfa * 255));
    }

    public static BasicStroke traco(float largura) {
        return new BasicStroke(largura, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }

    public static Ellipse2D circulo(double raio) {
        return new Ellipse2D.Double(-raio, -raio, raio * 2, raio * 2);
    }

    /** Formato dos rótulos do eixo Y: 2 casas para valores pequenos (VAC), inteiro para o resto. */
    public static DecimalFormat formatoEixo(boolean decimais) {
        return new DecimalFormat(decimais ? "#,##0.00" : "#,##0", DecimalFormatSymbols.getInstance(PT_BR));
    }

    // ── Montagem na tela ─────────────────────────────────────────────────

    /** Tooltip de categoria "mês: R$ 1.234,56" (negativos como "-R$ 1.234,56", igual ao FormatUtil.brl). */
    public static org.jfree.chart.labels.StandardCategoryToolTipGenerator tooltipReais() {
        return new org.jfree.chart.labels.StandardCategoryToolTipGenerator("{1}: {2}",
                new DecimalFormat("'R$ '#,##0.00;'-R$ '#,##0.00", DecimalFormatSymbols.getInstance(PT_BR)));
    }

    /**
     * Gráfico sem título, no fundo do card, embutido num nó JavaFX. O ChartPanel é criado
     * na thread do Swing; sem menu de clique direito e com tooltip rápido.
     */
    public static javafx.scene.layout.StackPane noGrafico(org.jfree.chart.JFreeChart chart,
                                                          double largura, double altura) {
        chart.setBackgroundPaint(FUNDO_CARD);
        chart.setBorderVisible(false);
        javafx.embed.swing.SwingNode node = new javafx.embed.swing.SwingNode();
        javax.swing.SwingUtilities.invokeLater(() -> {
            org.jfree.chart.ChartPanel cp = new org.jfree.chart.ChartPanel(chart);
            cp.setBackground(FUNDO_CARD);
            cp.setPopupMenu(null);
            cp.setInitialDelay(100);
            node.setContent(cp);
        });
        javafx.scene.layout.StackPane pane = new javafx.scene.layout.StackPane(node);
        pane.setPrefSize(largura, altura);
        return pane;
    }

    // ── Plot / eixos ─────────────────────────────────────────────────────

    /** Fundo do card, sem contorno, grade horizontal tênue. {@code tracejada} para o estilo de anéis. */
    public static void estilizarPlot(Plot plot, boolean gradeTracejada) {
        plot.setBackgroundPaint(FUNDO_CARD);
        plot.setOutlineVisible(false);
        plot.setInsets(new org.jfree.chart.ui.RectangleInsets(10, 4, 4, 10));
        Stroke grade = gradeTracejada
                ? new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{2f, 4f}, 0f)
                : new BasicStroke(1f);
        Color corGrade = gradeTracejada ? BORDA : comAlfa(BORDA, .7);
        if (plot instanceof XYPlot xy) {
            xy.setRangeGridlinePaint(corGrade);
            xy.setRangeGridlineStroke(grade);
            xy.setDomainGridlinesVisible(false);
            xy.setAxisOffset(org.jfree.chart.ui.RectangleInsets.ZERO_INSETS);
        } else if (plot instanceof CategoryPlot cp) {
            cp.setRangeGridlinePaint(corGrade);
            cp.setRangeGridlineStroke(grade);
            cp.setDomainGridlinesVisible(false);
            cp.setAxisOffset(org.jfree.chart.ui.RectangleInsets.ZERO_INSETS);
        }
    }

    /** Linha de base no zero (rendimentos e dividendos). */
    public static void linhaZero(CategoryPlot plot, double alfa) {
        plot.setRangeZeroBaselineVisible(true);
        plot.setRangeZeroBaselinePaint(comAlfa(TEXTO_MUDO, alfa));
        plot.setRangeZeroBaselineStroke(new BasicStroke(1f));
    }

    /** Eixo sem linha nem marcas: só os rótulos, em cinza. */
    public static void estilizarEixo(Axis eixo) {
        eixo.setLabel(null);
        eixo.setTickLabelPaint(TEXTO_MUDO);
        eixo.setTickLabelFont(FONTE_EIXO);
        eixo.setAxisLineVisible(false);
        eixo.setTickMarksVisible(false);
        if (eixo instanceof CategoryAxis ca) {
            ca.setLowerMargin(0.01);
            ca.setUpperMargin(0.01);
            ca.setCategoryMargin(0.0);
            ca.setMaximumCategoryLabelLines(1);
        }
    }

    public static NumberAxis eixoValores(boolean decimais) {
        NumberAxis y = new NumberAxis();
        estilizarEixo(y);
        y.setNumberFormatOverride(formatoEixo(decimais));
        return y;
    }

    // ── Área em degradê (XY) ─────────────────────────────────────────────

    /**
     * Linha sobre área em degradê (cor α .34 no topo → transparente na base) e anel com
     * halo no último ponto. Os demais pontos não são desenhados, mas mantêm o tooltip.
     *
     * @param corUltimo cor do anel do último ponto (ex.: verde quando é o valor de hoje)
     */
    public static XYLineAndShapeRenderer rendererArea(Color cor, Function<Integer, Color> corUltimo) {
        XYLineAndShapeRenderer r = new XYLineAndShapeRenderer(true, false) {
            private boolean areaDesenhada;

            @Override
            public XYItemRendererState initialise(Graphics2D g2, Rectangle2D area, XYPlot plot,
                                                  XYDataset ds, PlotRenderingInfo info) {
                areaDesenhada = false;
                return super.initialise(g2, area, plot, ds, info);
            }

            @Override
            public void drawItem(Graphics2D g2, XYItemRendererState state, Rectangle2D area,
                                 PlotRenderingInfo info, XYPlot plot, ValueAxis xAxis, ValueAxis yAxis,
                                 XYDataset ds, int serie, int item,
                                 org.jfree.chart.plot.CrosshairState ch, int pass) {
                if (pass == 0 && !areaDesenhada) {
                    areaDesenhada = true;
                    desenharArea(g2, area, plot, xAxis, yAxis, ds, serie, cor);
                }
                super.drawItem(g2, state, area, info, plot, xAxis, yAxis, ds, serie, item, ch, pass);
                int ultimo = ds.getItemCount(serie) - 1;
                if (pass == 1 && item == ultimo) {
                    double x = xAxis.valueToJava2D(ds.getXValue(serie, item), area, plot.getDomainAxisEdge());
                    double y = yAxis.valueToJava2D(ds.getYValue(serie, item), area, plot.getRangeAxisEdge());
                    Color c = corUltimo != null ? corUltimo.apply(item) : cor;
                    anelComHalo(g2, x, y, c);
                }
            }
        };
        r.setSeriesPaint(0, cor);
        r.setSeriesStroke(0, traco(LINHA + .4f));
        r.setDrawSeriesLineAsPath(true);
        return r;
    }

    private static void desenharArea(Graphics2D g2, Rectangle2D area, XYPlot plot, ValueAxis xAxis,
                                     ValueAxis yAxis, XYDataset ds, int serie, Color cor) {
        int n = ds.getItemCount(serie);
        if (n < 2) return;
        RectangleEdge ex = plot.getDomainAxisEdge(), ey = plot.getRangeAxisEdge();
        double base = area.getMaxY();
        Path2D.Double p = new Path2D.Double();
        double x0 = 0, xn = 0;
        for (int i = 0; i < n; i++) {
            double x = xAxis.valueToJava2D(ds.getXValue(serie, i), area, ex);
            double y = yAxis.valueToJava2D(ds.getYValue(serie, i), area, ey);
            if (i == 0) { p.moveTo(x, y); x0 = x; } else p.lineTo(x, y);
            xn = x;
        }
        p.lineTo(xn, base);
        p.lineTo(x0, base);
        p.closePath();
        Paint antes = g2.getPaint();
        g2.setPaint(new GradientPaint(0f, (float) area.getMinY(), comAlfa(cor, .34),
                0f, (float) base, comAlfa(cor, 0)));
        g2.fill(p);
        g2.setPaint(antes);
    }

    private static void anelComHalo(Graphics2D g2, double x, double y, Color cor) {
        Object aa = g2.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        double rh = RAIO_PONTO + 6, ra = RAIO_PONTO + 1;
        g2.setPaint(comAlfa(cor, .18));
        g2.fill(new Ellipse2D.Double(x - rh, y - rh, rh * 2, rh * 2));
        Ellipse2D anel = new Ellipse2D.Double(x - ra, y - ra, ra * 2, ra * 2);
        g2.setPaint(FUNDO_CARD);
        g2.fill(anel);
        g2.setPaint(cor);
        g2.setStroke(new BasicStroke(2.2f));
        g2.draw(anel);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, aa);
    }

    // ── Hastes (categorias) ──────────────────────────────────────────────

    /**
     * Haste vertical do zero até o valor, com ponto cheio na ponta e sem linha ligando
     * os pontos. A haste fica com α .5 da cor do ponto.
     */
    public static LineAndShapeRenderer rendererHastes(Function<Number, Color> corDoValor) {
        LineAndShapeRenderer r = new LineAndShapeRenderer(false, true) {
            @Override public Paint getItemPaint(int row, int col) {
                return corDoValor.apply(getPlot().getDataset().getValue(row, col));
            }
            @Override public Paint getItemFillPaint(int row, int col) { return getItemPaint(row, col); }

            @Override
            public void drawItem(Graphics2D g2, CategoryItemRendererState state, Rectangle2D area,
                                 CategoryPlot plot, CategoryAxis xAxis, ValueAxis yAxis,
                                 CategoryDataset ds, int row, int col, int pass) {
                Number v = ds.getValue(row, col);
                if (pass == 0 && v != null) {
                    double x = xAxis.getCategoryMiddle(col, getColumnCount(), area, plot.getDomainAxisEdge());
                    double y0 = yAxis.valueToJava2D(0, area, plot.getRangeAxisEdge());
                    double y = yAxis.valueToJava2D(v.doubleValue(), area, plot.getRangeAxisEdge());
                    g2.setPaint(comAlfa(corDoValor.apply(v), .5));
                    g2.setStroke(new BasicStroke(Math.max(1f, LINHA), BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
                    g2.draw(new java.awt.geom.Line2D.Double(x, y0, x, y));
                }
                super.drawItem(g2, state, area, plot, xAxis, yAxis, ds, row, col, pass);
            }
        };
        r.setUseFillPaint(true);
        r.setDefaultShapesFilled(true);
        r.setAutoPopulateSeriesShape(false);   // senão o DrawingSupplier troca o círculo por quadrado
        r.setDefaultShape(circulo(RAIO_PONTO));
        r.setDrawOutlines(false);
        return r;
    }

    // ── Anéis e curva suave (categorias) ─────────────────────────────────

    /**
     * Curva suavizada (Catmull-Rom) com anéis ocos: miolo na cor do card, contorno na cor
     * do ponto. Com mais de {@link #MAX_PONTOS_VISIVEIS} pontos fica só o último anel.
     *
     * @param corLinha   cor da curva
     * @param corDoValor cor do anel de cada ponto (ex.: verde/vermelho pelo sinal)
     */
    public static LineAndShapeRenderer rendererAneis(Color corLinha, Function<Number, Color> corDoValor) {
        LineAndShapeRenderer r = new LineAndShapeRenderer(false, true) {
            @Override public Paint getItemOutlinePaint(int row, int col) {
                return corDoValor.apply(getPlot().getDataset().getValue(row, col));
            }
            @Override public Paint getItemPaint(int row, int col) { return getItemOutlinePaint(row, col); }
            @Override public boolean getItemShapeVisible(int row, int col) {
                int n = getPlot().getDataset().getColumnCount();
                return n <= MAX_PONTOS_VISIVEIS || col == n - 1;
            }

            @Override
            public void drawItem(Graphics2D g2, CategoryItemRendererState state, Rectangle2D area,
                                 CategoryPlot plot, CategoryAxis xAxis, ValueAxis yAxis,
                                 CategoryDataset ds, int row, int col, int pass) {
                if (pass == 0 && col == 0) desenharCurva(g2, area, plot, xAxis, yAxis, ds, row, corLinha);
                super.drawItem(g2, state, area, plot, xAxis, yAxis, ds, row, col, pass);
            }
        };
        r.setUseFillPaint(true);
        r.setDefaultFillPaint(FUNDO_CARD);
        r.setDefaultShapesFilled(true);
        r.setDrawOutlines(true);
        r.setUseOutlinePaint(true);
        r.setDefaultOutlineStroke(new BasicStroke(1.8f));
        r.setAutoPopulateSeriesShape(false);
        r.setDefaultShape(circulo(RAIO_PONTO + .5));
        return r;
    }

    private static void desenharCurva(Graphics2D g2, Rectangle2D area, CategoryPlot plot, CategoryAxis xAxis,
                                      ValueAxis yAxis, CategoryDataset ds, int row, Color cor) {
        int n = ds.getColumnCount();
        List<double[]> trecho = new ArrayList<>();
        Path2D.Double p = new Path2D.Double();
        for (int c = 0; c < n; c++) {
            Number v = ds.getValue(row, c);
            if (v == null) { suavizar(p, trecho); trecho.clear(); continue; }
            double x = xAxis.getCategoryMiddle(c, n, area, plot.getDomainAxisEdge());
            double y = yAxis.valueToJava2D(v.doubleValue(), area, plot.getRangeAxisEdge());
            trecho.add(new double[]{x, y});
        }
        suavizar(p, trecho);
        g2.setPaint(cor);
        g2.setStroke(traco(LINHA));
        g2.draw(p);
    }

    /** Catmull-Rom → Bézier cúbica (tensão 1/6), mesmo desenho do protótipo. */
    private static void suavizar(Path2D.Double p, List<double[]> P) {
        if (P.isEmpty()) return;
        p.moveTo(P.get(0)[0], P.get(0)[1]);
        for (int i = 0; i < P.size() - 1; i++) {
            double[] p0 = P.get(Math.max(0, i - 1)), p1 = P.get(i), p2 = P.get(i + 1),
                     p3 = P.get(Math.min(P.size() - 1, i + 2));
            p.curveTo(p1[0] + (p2[0] - p0[0]) / 6, p1[1] + (p2[1] - p0[1]) / 6,
                      p2[0] - (p3[0] - p1[0]) / 6, p2[1] - (p3[1] - p1[1]) / 6,
                      p2[0], p2[1]);
        }
    }
}
