package br.investimentos.ui.rendavariavel;

import br.investimentos.model.VacMensal;
import br.investimentos.ui.util.FormatUtil;
import javafx.application.Platform;
import javafx.embed.swing.SwingNode;
import javafx.event.Event;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.DateAxis;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.labels.StandardXYToolTipGenerator;
import org.jfree.chart.plot.ValueMarker;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
import org.jfree.chart.ui.RectangleAnchor;
import org.jfree.chart.ui.TextAnchor;
import org.jfree.data.time.Day;
import org.jfree.data.time.TimeSeries;
import org.jfree.data.time.TimeSeriesCollection;

import javax.swing.SwingUtilities;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Card "Valor da Cota": histórico diário do VAC de um ativo com zoom
 * (roda do mouse, arrastar para selecionar, atalhos 7D…Tudo).
 */
public class ValorCotaCard extends VBox {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final long DIA_MS = 24L * 60 * 60 * 1000;
    private static final int MAX_PONTOS_COM_MARCADOR = 120;
    private static final DateTimeFormatter FMT_DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final List<VacMensal> vacs;
    private final DateAxis eixoX;
    private final NumberAxis eixoY;
    private final XYLineAndShapeRenderer renderer;
    private final Label rodape = new Label();
    private final ToggleGroup atalhos = new ToggleGroup();
    /** Intervalo aplicado pelo último atalho; zoom manual diferente desmarca o atalho. */
    private volatile long[] intervaloAtalho;
    /** true depois que o ChartPanel foi entregue à thread do Swing. */
    private volatile boolean exibido;

    /**
     * @param vacs         histórico completo do ativo, em ordem cronológica
     * @param anoInicial   ano mostrado ao abrir (ou {@code null} para todo o período)
     */
    public ValorCotaCard(List<VacMensal> vacs, Integer anoInicial) {
        this.vacs = vacs;
        getStyleClass().add("card");
        setSpacing(8);
        setPadding(new Insets(12, 14, 10, 14));

        java.awt.Color bgCard  = new java.awt.Color(0x16, 0x1b, 0x22);
        java.awt.Color border  = new java.awt.Color(0x2a, 0x34, 0x41);
        java.awt.Color textMut = new java.awt.Color(0x7d, 0x8f, 0xa0);
        java.awt.Color blue    = new java.awt.Color(0x58, 0xa6, 0xff);
        java.awt.Color verde   = new java.awt.Color(0x4c, 0xd1, 0x64);
        java.awt.Font  fontXs  = new java.awt.Font("SansSerif", java.awt.Font.PLAIN, 10);

        // ── Série ─────────────────────────────────────────────────────────
        TimeSeries serie = new TimeSeries("VAC");
        for (VacMensal v : vacs) {
            LocalDate d = v.getData();
            serie.addOrUpdate(new Day(d.getDayOfMonth(), d.getMonthValue(), d.getYear()), v.getVac());
        }
        TimeSeriesCollection ds = new TimeSeriesCollection(serie, TimeZone.getDefault());
        ds.setXPosition(org.jfree.data.time.TimePeriodAnchor.MIDDLE);

        // ── Eixos ─────────────────────────────────────────────────────────
        eixoX = new DateAxis(null, TimeZone.getDefault(), PT_BR);
        eixoX.setStandardTickUnits(DateAxis.createStandardDateTickUnits(TimeZone.getDefault(), PT_BR));
        eixoX.setTickLabelPaint(textMut); eixoX.setTickLabelFont(fontXs);
        eixoX.setAxisLinePaint(border); eixoX.setTickMarkPaint(border);
        eixoX.setLowerMargin(0.02); eixoX.setUpperMargin(0.02);

        eixoY = new NumberAxis("R$");
        eixoY.setLabelPaint(textMut); eixoY.setLabelFont(fontXs);
        eixoY.setTickLabelPaint(textMut); eixoY.setTickLabelFont(fontXs);
        eixoY.setAxisLinePaint(border); eixoY.setTickMarkPaint(border);
        eixoY.setAutoRangeIncludesZero(false);
        eixoY.setNumberFormatOverride(new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(PT_BR)));

        // ── Renderer ──────────────────────────────────────────────────────
        LocalDate hoje = LocalDate.now();
        long hojeMs = inicioDoDia(hoje);
        renderer = new XYLineAndShapeRenderer(true, true) {
            @Override public java.awt.Paint getItemPaint(int row, int col) {
                return ehHoje(col) ? verde : blue;
            }
            @Override public java.awt.Paint getItemFillPaint(int row, int col) {
                return ehHoje(col) ? verde : blue;
            }
            private boolean ehHoje(int col) {
                return serie.getTimePeriod(col).getFirstMillisecond() == hojeMs;
            }
        };
        renderer.setSeriesPaint(0, blue);
        renderer.setUseFillPaint(true);
        renderer.setDefaultShapesFilled(true);
        renderer.setSeriesShape(0, new java.awt.geom.Ellipse2D.Double(-3.5, -3.5, 7, 7));
        renderer.setSeriesStroke(0, new java.awt.BasicStroke(
                1.6f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
        DecimalFormat brl = new DecimalFormat("'R$ '#,##0.00", DecimalFormatSymbols.getInstance(PT_BR));
        renderer.setDefaultToolTipGenerator(new StandardXYToolTipGenerator(
                "{1} — {2}", new SimpleDateFormat("dd/MM/yyyy", PT_BR), brl));

        // ── Plot / chart ──────────────────────────────────────────────────
        XYPlot plot = new XYPlot(ds, eixoX, eixoY, renderer);
        plot.setBackgroundPaint(bgCard); plot.setOutlinePaint(border);
        plot.setRangeGridlinePaint(border); plot.setDomainGridlinePaint(border);
        plot.setDomainGridlinesVisible(false);
        plot.setDomainPannable(true);

        ValueMarker marcaHoje = new ValueMarker(hojeMs + DIA_MS / 2,
                new java.awt.Color(0x4c, 0xd1, 0x64, 90), new java.awt.BasicStroke(1f));
        marcaHoje.setLabel("Hoje");
        marcaHoje.setLabelFont(fontXs);
        marcaHoje.setLabelPaint(verde);
        marcaHoje.setLabelAnchor(RectangleAnchor.TOP_LEFT);
        marcaHoje.setLabelTextAnchor(TextAnchor.TOP_RIGHT);
        plot.addDomainMarker(marcaHoje, org.jfree.chart.ui.Layer.BACKGROUND);

        JFreeChart chart = new JFreeChart(null, null, plot, false);
        chart.setBackgroundPaint(bgCard);
        chart.setBorderVisible(false);

        eixoX.addChangeListener(e -> aoMudarIntervalo());

        // ── Cabeçalho com atalhos de período ──────────────────────────────
        Label titulo = new Label("Valor da Cota");
        titulo.getStyleClass().add("card-title");
        Tooltip.install(titulo, new Tooltip(
                "Roda do mouse: zoom • Arrastar: selecionar período • Ctrl + arrastar: mover • Duplo clique: tudo"));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(6, titulo, spacer);
        header.setAlignment(Pos.CENTER_LEFT);
        ToggleButton btnTudo = null;
        for (String[] a : new String[][]{{"7D", "7"}, {"1M", "30"}, {"3M", "91"}, {"6M", "182"}, {"1A", "365"}, {"Tudo", "0"}}) {
            ToggleButton b = new ToggleButton(a[0]);
            b.getStyleClass().addAll("pill-btn", "pill-chart", "pill-range");
            b.setToggleGroup(atalhos);
            int dias = Integer.parseInt(a[1]);
            b.setOnAction(e -> {
                b.setSelected(true);
                aplicarUltimosDias(dias);
            });
            header.getChildren().add(b);
            if (dias == 0) btnTudo = b;
        }

        // ── Corpo ─────────────────────────────────────────────────────────
        SwingNode node = new SwingNode();
        StackPane chartPane = new StackPane(node);
        chartPane.setPrefSize(400, 240);
        chartPane.setMinHeight(200);
        // a roda do mouse fica com o gráfico (zoom) e não rola a página
        chartPane.addEventHandler(ScrollEvent.ANY, Event::consume);

        rodape.setStyle("-fx-text-fill: #7d8fa0; -fx-font-size: 12px;");

        if (vacs.isEmpty()) {
            Label vazio = new Label("Nenhum VAC registrado.");
            vazio.setStyle("-fx-text-fill: #7d8fa0;");
            StackPane holder = new StackPane(vazio);
            holder.setPrefSize(400, 240);
            header.getChildren().stream().filter(n -> n instanceof ToggleButton).forEach(n -> n.setDisable(true));
            getChildren().addAll(header, holder);
            return;
        }

        // Visão inicial: ano selecionado (se houver dados nele) ou tudo
        boolean temNoAno = anoInicial != null && vacs.stream().anyMatch(v -> v.getPeriodoAno() == anoInicial);
        if (temNoAno) {
            LocalDate ini = LocalDate.of(anoInicial, 1, 1);
            LocalDate fim = LocalDate.of(anoInicial, 12, 31);
            LocalDate ultimo = ultimaData();
            if (ultimo.isBefore(fim)) fim = ultimo;
            aplicarIntervalo(inicioDoDia(ini), inicioDoDia(fim) + DIA_MS, false);
        } else {
            btnTudo.setSelected(true);
            aplicarTudo();
        }

        exibido = true;
        SwingUtilities.invokeLater(() -> {
            ChartPanel cp = new ChartPanel(chart);
            cp.setBackground(bgCard);
            cp.setMouseWheelEnabled(true);
            cp.setDomainZoomable(true);
            cp.setRangeZoomable(false);
            cp.setMouseZoomable(true);
            cp.setZoomAroundAnchor(true);
            cp.setPopupMenu(null);
            cp.setInitialDelay(100);
            cp.setDismissDelay(10_000);
            cp.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                    if (e.getClickCount() == 2) {
                        aplicarTudo();
                        Platform.runLater(() -> atalhos.getToggles().stream()
                                .filter(t -> "Tudo".equals(((ToggleButton) t).getText()))
                                .findFirst().ifPresent(t -> t.setSelected(true)));
                    }
                }
            });
            node.setContent(cp);
        });

        VBox.setVgrow(chartPane, Priority.ALWAYS);
        getChildren().addAll(header, chartPane, rodape);
    }

    // ── Intervalos ────────────────────────────────────────────────────────

    private LocalDate primeiraData() { return vacs.get(0).getData(); }

    private LocalDate ultimaData() {
        return vacs.stream().map(VacMensal::getData).max(LocalDate::compareTo).orElse(LocalDate.now());
    }

    /** Últimos N dias até o registro mais recente (0 = todo o histórico). */
    private void aplicarUltimosDias(int dias) {
        if (dias == 0) { aplicarTudo(); return; }
        long fim = inicioDoDia(ultimaData()) + DIA_MS;
        aplicarIntervalo(fim - (long) dias * DIA_MS, fim, true);
    }

    private void aplicarTudo() {
        long ini = inicioDoDia(primeiraData());
        long fim = inicioDoDia(ultimaData()) + DIA_MS;
        long folga = Math.max(DIA_MS, (fim - ini) / 50);
        aplicarIntervalo(ini - folga, fim + folga, true);
    }

    private void aplicarIntervalo(long ini, long fim, boolean marcarAtalho) {
        if (fim - ini < DIA_MS) { ini -= DIA_MS; fim += DIA_MS; }
        long[] intervalo = {ini, fim};
        intervaloAtalho = marcarAtalho ? intervalo : null;
        Runnable r = () -> eixoX.setRange(new java.util.Date(intervalo[0]), new java.util.Date(intervalo[1]));
        // antes de o gráfico ir para a tela o eixo pode ser alterado direto; depois, só na thread do Swing
        if (!exibido || SwingUtilities.isEventDispatchThread()) r.run();
        else SwingUtilities.invokeLater(r);
    }

    /** Ajusta o eixo Y aos pontos visíveis, liga/desliga marcadores e atualiza o rodapé. */
    private void aoMudarIntervalo() {
        long ini = (long) eixoX.getLowerBound();
        long fim = (long) eixoX.getUpperBound();

        VacMensal primeiro = null, ultimo = null;
        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        int n = 0;
        for (VacMensal v : vacs) {
            long t = inicioDoDia(v.getData()) + DIA_MS / 2;
            if (t < ini || t > fim) continue;
            if (primeiro == null) primeiro = v;
            ultimo = v;
            min = Math.min(min, v.getVac());
            max = Math.max(max, v.getVac());
            n++;
        }

        if (n > 0) {
            double folga = Math.max((max - min) * 0.08, Math.max(Math.abs(max) * 0.01, 0.01));
            eixoY.setRange(min - folga, max + folga);
        }
        renderer.setSeriesShapesVisible(0, n <= MAX_PONTOS_COM_MARCADOR);

        long[] at = intervaloAtalho;
        boolean manual = at == null || Math.abs(at[0] - ini) > 1000 || Math.abs(at[1] - fim) > 1000;

        String periodo = FMT_DATA.format(toLocalDate(ini)) + " – " + FMT_DATA.format(toLocalDate(fim - 1));
        String texto;
        if (n == 0) {
            texto = periodo + "  ·  sem registros no período";
        } else if (n == 1) {
            texto = periodo + "  ·  1 registro  ·  " + FormatUtil.brl(primeiro.getVac());
        } else {
            double delta = ultimo.getVac() - primeiro.getVac();
            double pct = primeiro.getVac() != 0 ? delta / primeiro.getVac() * 100 : 0;
            texto = periodo + "  ·  " + n + " registros  ·  " +
                    FormatUtil.brl(primeiro.getVac()) + " → " + FormatUtil.brl(ultimo.getVac()) +
                    "  ·  " + FormatUtil.sinalBrl(delta) + " (" + FormatUtil.sinalPct(pct) + ")" +
                    "  ·  mín " + FormatUtil.brl(min) + "  máx " + FormatUtil.brl(max);
        }
        String cor = n < 2 ? "#7d8fa0"
                : (ultimo.getVac() >= primeiro.getVac() ? "#3fb950" : "#f85149");
        Platform.runLater(() -> {
            rodape.setText(texto);
            rodape.setStyle("-fx-text-fill: " + cor + "; -fx-font-size: 12px;");
            if (manual && atalhos.getSelectedToggle() != null) atalhos.selectToggle(null);
        });
    }

    private static long inicioDoDia(LocalDate d) {
        return d.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private static LocalDate toLocalDate(long ms) {
        return java.time.Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate();
    }
}
