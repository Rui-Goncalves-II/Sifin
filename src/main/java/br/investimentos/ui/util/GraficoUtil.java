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
 *   <li>{@link #rendererColunas}: colunas chapadas (Dividendos, Rendimento mensal).</li>
 *   <li>{@link #rendererDegrau}: linha em degraus com preenchimento leve (Gastos).</li>
 *   <li>{@link #rendererAneis} / {@link #rendererOnda}: curva suave com anéis (Rendimento acumulado, Saldo RF).</li>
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

    /** Card com título JavaFX ({@code card-title}) e o gráfico ocupando o resto. */
    public static javafx.scene.layout.VBox card(String titulo, javafx.scene.layout.Region grafico) {
        javafx.scene.control.Label t = new javafx.scene.control.Label(titulo);
        t.getStyleClass().add("card-title");
        javafx.scene.layout.VBox box = new javafx.scene.layout.VBox(8, t, grafico);
        javafx.scene.layout.VBox.setVgrow(grafico, javafx.scene.layout.Priority.ALWAYS);
        box.getStyleClass().add("card");
        box.setPadding(new javafx.geometry.Insets(12, 14, 10, 14));
        return box;
    }

    /**
     * Gráfico de categorias no estilo onda (curva suave + anéis), com linha no zero, grade
     * tracejada e tooltip em R$.
     */
    public static javafx.scene.layout.StackPane graficoOnda(CategoryDataset ds, CategoryAxis eixoX,
                                                            Color corLinha, Function<Number, Color> corDoValor,
                                                            double largura, double altura) {
        LineAndShapeRenderer rend = rendererAneis(corLinha, corDoValor);
        rend.setDefaultToolTipGenerator(tooltipReais());
        CategoryPlot plot = new CategoryPlot(ds, eixoX, eixoValores(false), rend);
        estilizarPlot(plot, true);
        linhaZero(plot, .55);
        return noGrafico(new org.jfree.chart.JFreeChart(null, null, plot, false), largura, altura);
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

    private static final String[] MESES = {"jan", "fev", "mar", "abr", "mai", "jun",
                                           "jul", "ago", "set", "out", "nov", "dez"};

    /** Eixo de categorias que mostra cada chave transformada por {@code rotulo}; as chaves não mudam. */
    public static CategoryAxis eixoCategorias(Function<String, String> rotulo) {
        CategoryAxis eixo = new CategoryAxis() {
            @Override
            protected org.jfree.chart.text.TextBlock createLabel(Comparable categoria, float largura,
                                                                 RectangleEdge borda, Graphics2D g2) {
                String texto = rotulo.apply(String.valueOf(categoria));
                // Rótulo maior que a categoria: mostra um a cada "passo" (sempre o último),
                // com espaço de "passo" categorias, em vez de truncar todos em "1...".
                int passo = 1;
                if (largura > 0 && getPlot() instanceof CategoryPlot cp && cp.getCategories() != null) {
                    List<?> cats = cp.getCategories();
                    // passo único, pelo rótulo mais largo, para os rótulos ficarem em intervalos regulares
                    java.awt.FontMetrics fm = g2.getFontMetrics(getTickLabelFont(categoria));
                    int maior = 0;
                    for (Object c : cats) maior = Math.max(maior, fm.stringWidth(rotulo.apply(String.valueOf(c))));
                    // "largura" exclui o vão entre colunas, mas o rótulo pode ocupá-lo
                    float espaco = largura / (float) Math.max(0.1, 1 - getCategoryMargin());
                    passo = Math.max(1, (int) Math.ceil((maior + 4f) / espaco));
                    int idx = cats.indexOf(categoria);
                    if (passo > 1 && idx >= 0 && (cats.size() - 1 - idx) % passo != 0) texto = "";
                }
                float espacoTotal = largura / (float) Math.max(0.1, 1 - getCategoryMargin());
                return super.createLabel(texto, espacoTotal * passo, borda, g2);
            }
        };
        estilizarEixo(eixo);
        return eixo;
    }

    /**
     * Chaves "MM/aaaa" (FormatUtil.mesAno) exibidas só como sigla do mês ("nov"). Meses de
     * anos diferentes continuam separados e o tooltip segue com mês e ano.
     */
    public static CategoryAxis eixoMeses() {
        return eixoCategorias(GraficoUtil::siglaMes);
    }

    /** Chaves "dd/MM/aaaa" (FormatUtil.diaMesAno) exibidas como "dd/MM"; o tooltip mantém o ano. */
    public static CategoryAxis eixoDiaMes() {
        return eixoCategorias(s -> s.length() >= 5 && s.charAt(2) == '/' ? s.substring(0, 5) : s);
    }

    private static String siglaMes(String s) {
        int barra = s.indexOf('/');
        if (barra > 0) {
            try {
                int mes = Integer.parseInt(s.substring(0, barra));
                if (mes >= 1 && mes <= 12) return MESES[mes - 1];
            } catch (NumberFormatException ignorado) { /* não é "MM/aaaa": mostra como veio */ }
        }
        return s;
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

    // ── Colunas (categorias) ─────────────────────────────────────────────

    /** Espaço entre colunas (fração do eixo); use no eixo X de todo gráfico de colunas. */
    public static final double MARGEM_COLUNAS = 0.3;

    /** Colunas chapadas (sem brilho nem sombra), cor única, largura limitada para poucos meses. */
    public static org.jfree.chart.renderer.category.BarRenderer rendererColunas(Color cor) {
        return rendererColunas(v -> cor);
    }

    /** Colunas chapadas com a cor definida pelo valor (ex.: verde positivo, vermelho negativo). */
    public static org.jfree.chart.renderer.category.BarRenderer rendererColunas(Function<Number, Color> corDoValor) {
        org.jfree.chart.renderer.category.BarRenderer r = new org.jfree.chart.renderer.category.BarRenderer() {
            @Override public Paint getItemPaint(int row, int col) {
                return comAlfa(corDoValor.apply(getPlot().getDataset().getValue(row, col)), .85);
            }
        };
        r.setBarPainter(new org.jfree.chart.renderer.category.StandardBarPainter());
        r.setShadowVisible(false);
        r.setDrawBarOutline(false);
        r.setMaximumBarWidth(0.06);
        r.setItemMargin(0);
        return r;
    }

    /** Máximo de colunas visíveis ao mesmo tempo: um ano em gráficos mensais, um mês em diários. */
    public static final int MAX_COLUNAS_MENSAL = 12;
    public static final int MAX_COLUNAS_DIARIO = 30;

    /**
     * Gráfico de colunas por categoria (linha no zero, grade suave, tooltip em R$) que mostra
     * no máximo {@code maxColunas} de cada vez, começando pelas mais recentes. Com mais dados,
     * aparece embaixo uma barra com ‹ › (anda uma janela inteira) e o período visível; a roda
     * do mouse sobre o gráfico anda uma coluna.
     */
    public static javafx.scene.layout.Region graficoColunas(CategoryDataset ds, CategoryAxis eixoX,
                                                            Function<Number, Color> corDoValor, int maxColunas,
                                                            double largura, double altura) {
        int total = ds.getColumnCount();
        int inicio = Math.max(0, total - maxColunas);
        org.jfree.data.category.SlidingCategoryDataset janela =
                new org.jfree.data.category.SlidingCategoryDataset(ds, inicio, maxColunas);

        org.jfree.chart.renderer.category.BarRenderer rend = rendererColunas(corDoValor);
        rend.setDefaultToolTipGenerator(tooltipReais());
        eixoX.setCategoryMargin(MARGEM_COLUNAS);
        CategoryPlot plot = new CategoryPlot(janela, eixoX, eixoValores(false), rend);
        estilizarPlot(plot, false);
        linhaZero(plot, .6);
        javafx.scene.layout.StackPane grafico =
                noGrafico(new org.jfree.chart.JFreeChart(null, null, plot, false), largura, altura);
        if (total <= maxColunas) return grafico;

        // ── Navegação pela janela ──
        javafx.scene.control.Button anterior = new javafx.scene.control.Button("‹");
        javafx.scene.control.Button proximo = new javafx.scene.control.Button("›");
        for (javafx.scene.control.Button b : new javafx.scene.control.Button[]{anterior, proximo}) {
            b.getStyleClass().addAll("pill-btn", "pill-chart");
            b.setFocusTraversable(true);
        }
        anterior.setTooltip(new javafx.scene.control.Tooltip("Mostrar período anterior"));
        proximo.setTooltip(new javafx.scene.control.Tooltip("Mostrar período seguinte"));
        javafx.scene.control.Label periodo = new javafx.scene.control.Label();
        periodo.setStyle("-fx-text-fill: #7d8fa0; -fx-font-size: 12px;");

        int ultimoInicio = total - maxColunas;
        int[] pos = {inicio};
        java.util.function.IntConsumer mover = delta -> {
            pos[0] = Math.max(0, Math.min(ultimoInicio, pos[0] + delta));
            int p = pos[0];
            periodo.setText(ds.getColumnKey(p) + " a " + ds.getColumnKey(p + maxColunas - 1));
            anterior.setDisable(p == 0);
            proximo.setDisable(p == ultimoInicio);
            javax.swing.SwingUtilities.invokeLater(() -> janela.setFirstCategoryIndex(p));  // dataset é do Swing
        };
        anterior.setOnAction(e -> mover.accept(-maxColunas));
        proximo.setOnAction(e -> mover.accept(maxColunas));
        grafico.addEventFilter(javafx.scene.input.ScrollEvent.SCROLL, e -> {
            if (e.getDeltaY() != 0) mover.accept(e.getDeltaY() > 0 ? -1 : 1);
            e.consume();   // a roda move o gráfico, não a página
        });
        mover.accept(0);

        javafx.scene.layout.HBox barra = new javafx.scene.layout.HBox(8, anterior, periodo, proximo);
        barra.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
        javafx.scene.layout.VBox box = new javafx.scene.layout.VBox(6, grafico, barra);
        javafx.scene.layout.VBox.setVgrow(grafico, javafx.scene.layout.Priority.ALWAYS);
        return box;
    }

    // ── Degraus (categorias, uma ou mais séries) ─────────────────────────

    /**
     * Linha em degrau: o valor fica parado até o mês seguinte e então sobe/desce na vertical.
     * Preenchimento leve até o zero e ponto pequeno no início de cada degrau. Cada série usa
     * a cor de {@code cores} na mesma posição (também na legenda).
     */
    public static LineAndShapeRenderer rendererDegrau(Color... cores) {
        LineAndShapeRenderer r = new LineAndShapeRenderer(false, true) {
            @Override
            public void drawItem(Graphics2D g2, CategoryItemRendererState state, Rectangle2D area,
                                 CategoryPlot plot, CategoryAxis xAxis, ValueAxis yAxis,
                                 CategoryDataset ds, int row, int col, int pass) {
                if (pass == 0 && col == 0) desenharDegrau(g2, area, plot, xAxis, yAxis, ds, row,
                        cores[row % cores.length], ds.getRowCount());
                super.drawItem(g2, state, area, plot, xAxis, yAxis, ds, row, col, pass);
            }
        };
        for (int i = 0; i < cores.length; i++) {
            r.setSeriesPaint(i, cores[i]);
            r.setSeriesFillPaint(i, cores[i]);
        }
        r.setUseFillPaint(true);
        r.setDefaultShapesFilled(true);
        r.setDrawOutlines(false);
        r.setAutoPopulateSeriesShape(false);
        r.setDefaultShape(circulo(RAIO_PONTO - .5));
        r.setDefaultLegendShape(circulo(4));
        return r;
    }

    private static void desenharDegrau(Graphics2D g2, Rectangle2D area, CategoryPlot plot, CategoryAxis xAxis,
                                       ValueAxis yAxis, CategoryDataset ds, int row, Color cor, int nSeries) {
        int n = ds.getColumnCount();
        double base = yAxis.valueToJava2D(0, area, plot.getRangeAxisEdge());
        base = Math.max(area.getMinY(), Math.min(area.getMaxY(), base));
        Path2D.Double linha = new Path2D.Double();
        double x0 = Double.NaN, xFim = Double.NaN, yAnt = Double.NaN;
        for (int c = 0; c < n; c++) {
            Number v = ds.getValue(row, c);
            if (v == null) continue;
            double x = xAxis.getCategoryMiddle(c, n, area, plot.getDomainAxisEdge());
            double y = yAxis.valueToJava2D(v.doubleValue(), area, plot.getRangeAxisEdge());
            if (Double.isNaN(x0)) { linha.moveTo(x, y); x0 = x; }
            else { linha.lineTo(x, yAnt); linha.lineTo(x, y); }
            yAnt = y;
            xFim = x;
        }
        if (Double.isNaN(x0)) return;
        // o último mês também ganha um degrau visível (meia categoria), senão vira um ponto solto
        double meia = (xAxis.getCategoryEnd(0, n, area, plot.getDomainAxisEdge())
                - xAxis.getCategoryStart(0, n, area, plot.getDomainAxisEdge())) / 2;
        xFim += meia;
        linha.lineTo(xFim, yAnt);
        Path2D.Double preenchimento = new Path2D.Double(linha);
        preenchimento.lineTo(xFim, base);
        preenchimento.lineTo(x0, base);
        preenchimento.closePath();
        g2.setPaint(comAlfa(cor, nSeries > 1 ? .05 : .09));   // várias séries: mais leve para não embolar
        g2.fill(preenchimento);
        g2.setPaint(cor);
        g2.setStroke(traco(LINHA));
        g2.draw(linha);
    }

    // ── Anéis e curva suave (categorias) ─────────────────────────────────

    /**
     * Curva suavizada (cúbica monotônica) com anéis ocos: miolo na cor do card, contorno na cor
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

    /**
     * Versão XY da onda, para séries com eixo de datas e zoom: curva suave sobre todos os
     * pontos e anéis ocos. Visibilidade dos anéis fica a cargo de quem usa
     * ({@code setSeriesShapesVisible}), conforme a quantidade de pontos na janela.
     *
     * @param corDoItem cor do anel de cada item (ex.: verde quando é o valor de hoje)
     */
    public static XYLineAndShapeRenderer rendererOnda(Color corLinha, Function<Integer, Color> corDoItem) {
        XYLineAndShapeRenderer r = new XYLineAndShapeRenderer(false, true) {
            private boolean curvaDesenhada;

            @Override
            public XYItemRendererState initialise(Graphics2D g2, Rectangle2D area, XYPlot plot,
                                                  XYDataset ds, PlotRenderingInfo info) {
                curvaDesenhada = false;
                return super.initialise(g2, area, plot, ds, info);
            }

            @Override public Paint getItemOutlinePaint(int serie, int item) { return corDoItem.apply(item); }
            @Override public Paint getItemPaint(int serie, int item) { return corDoItem.apply(item); }

            @Override
            public void drawItem(Graphics2D g2, XYItemRendererState state, Rectangle2D area,
                                 PlotRenderingInfo info, XYPlot plot, ValueAxis xAxis, ValueAxis yAxis,
                                 XYDataset ds, int serie, int item,
                                 org.jfree.chart.plot.CrosshairState ch, int pass) {
                if (pass == 0 && !curvaDesenhada) {
                    curvaDesenhada = true;
                    List<double[]> pts = new ArrayList<>();
                    for (int i = 0; i < ds.getItemCount(serie); i++) {
                        pts.add(new double[]{
                            xAxis.valueToJava2D(ds.getXValue(serie, i), area, plot.getDomainAxisEdge()),
                            yAxis.valueToJava2D(ds.getYValue(serie, i), area, plot.getRangeAxisEdge())});
                    }
                    Path2D.Double p = new Path2D.Double();
                    suavizar(p, pts);
                    g2.setPaint(corLinha);
                    g2.setStroke(traco(LINHA));
                    g2.draw(p);
                }
                super.drawItem(g2, state, area, info, plot, xAxis, yAxis, ds, serie, item, ch, pass);
            }
        };
        r.setUseFillPaint(true);
        r.setSeriesFillPaint(0, FUNDO_CARD);
        r.setDrawOutlines(true);
        r.setUseOutlinePaint(true);
        r.setSeriesOutlineStroke(0, new BasicStroke(1.8f));
        r.setAutoPopulateSeriesShape(false);
        r.setSeriesShape(0, circulo(RAIO_PONTO + .5));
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

    /**
     * Interpolação cúbica monotônica (Fritsch–Carlson) em Bézier: suave como o protótipo, mas
     * a curva nunca passa do valor dos pontos vizinhos, então não inventa quedas ou picos
     * entre registros (ex.: antes de um aporte grande no saldo).
     */
    private static void suavizar(Path2D.Double p, List<double[]> P) {
        int n = P.size();
        if (n == 0) return;
        p.moveTo(P.get(0)[0], P.get(0)[1]);
        if (n == 1) return;
        double[] d = new double[n - 1], m = new double[n];
        for (int i = 0; i < n - 1; i++) {
            double dx = P.get(i + 1)[0] - P.get(i)[0];
            d[i] = dx == 0 ? 0 : (P.get(i + 1)[1] - P.get(i)[1]) / dx;
        }
        m[0] = d[0];
        m[n - 1] = d[n - 2];
        for (int i = 1; i < n - 1; i++) m[i] = d[i - 1] * d[i] <= 0 ? 0 : (d[i - 1] + d[i]) / 2;
        for (int i = 0; i < n - 1; i++) {
            if (d[i] == 0) { m[i] = 0; m[i + 1] = 0; continue; }
            double a = m[i] / d[i], b = m[i + 1] / d[i], h = a * a + b * b;
            if (h > 9) {
                double t = 3 / Math.sqrt(h);
                m[i] = t * a * d[i];
                m[i + 1] = t * b * d[i];
            }
        }
        for (int i = 0; i < n - 1; i++) {
            double[] a = P.get(i), b = P.get(i + 1);
            double dx = b[0] - a[0];
            if (dx == 0) { p.lineTo(b[0], b[1]); continue; }
            p.curveTo(a[0] + dx / 3, a[1] + m[i] * dx / 3,
                      b[0] - dx / 3, b[1] - m[i + 1] * dx / 3,
                      b[0], b[1]);
        }
    }
}
