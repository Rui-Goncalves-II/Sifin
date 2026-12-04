package br.investimentos.ui.util;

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
 * Card com uma série diária de valores em R$ e zoom (roda do mouse, arrastar para
 * selecionar, atalhos 7D…Tudo, duplo clique = tudo) e rodapé com a variação do período.
 * Usado pelo Valor da Cota (renda variável) e pelo Saldo (renda fixa).
 */
public class SerieZoomCard extends VBox {

    /** Um registro da série. */
    public record Ponto(LocalDate data, double valor) {}

    /** {@code AREA}: linha com degradê e destaque só no último ponto. {@code ONDA}: curva suave com anéis. */
    public enum Estilo { AREA, ONDA }

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final long DIA_MS = 24L * 60 * 60 * 1000;
    private static final DateTimeFormatter FMT_DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final List<Ponto> pontos;
    private final Estilo estilo;
    private final XYLineAndShapeRenderer renderer;
    private final DateAxis eixoX;
    private final NumberAxis eixoY;
    private final Label rodape = new Label();
    private final ToggleGroup atalhos = new ToggleGroup();
    /** Intervalo aplicado pelo último atalho; zoom manual diferente desmarca o atalho. */
    private volatile long[] intervaloAtalho;
    /** true depois que o ChartPanel foi entregue à thread do Swing. */
    private volatile boolean exibido;

    /**
     * @param titulo       título do card (também nome da série)
     * @param pontos       histórico completo, em ordem cronológica
     * @param anoInicial   ano mostrado ao abrir (ou {@code null} para todo o período)
     * @param estilo       visual da série
     * @param cor          cor da linha/pontos
     * @param textoVazio   mensagem quando não há registros
     */
    public SerieZoomCard(String titulo, List<Ponto> pontos, Integer anoInicial, Estilo estilo,
                         java.awt.Color cor, String textoVazio) {
        this.pontos = pontos;
        this.estilo = estilo;
        getStyleClass().add("card");
        setSpacing(8);
        setPadding(new Insets(12, 14, 10, 14));

        java.awt.Color bgCard  = GraficoUtil.FUNDO_CARD;
        java.awt.Color verde   = GraficoUtil.VERDE;

        // ── Série ─────────────────────────────────────────────────────────
        TimeSeries serie = new TimeSeries(titulo);
        for (Ponto p : pontos) {
            LocalDate d = p.data();
            serie.addOrUpdate(new Day(d.getDayOfMonth(), d.getMonthValue(), d.getYear()), p.valor());
        }
        TimeSeriesCollection ds = new TimeSeriesCollection(serie, TimeZone.getDefault());
        ds.setXPosition(org.jfree.data.time.TimePeriodAnchor.MIDDLE);

        // ── Eixos ─────────────────────────────────────────────────────────
        eixoX = new DateAxis(null, TimeZone.getDefault(), PT_BR);
        eixoX.setStandardTickUnits(DateAxis.createStandardDateTickUnits(TimeZone.getDefault(), PT_BR));
        GraficoUtil.estilizarEixo(eixoX);
        eixoX.setLowerMargin(0.02); eixoX.setUpperMargin(0.02);

        // centavos só fazem diferença em valores pequenos (cota); saldos ficam em reais inteiros
        double maior = pontos.stream().mapToDouble(p -> Math.abs(p.valor())).max().orElse(0);
        eixoY = GraficoUtil.eixoValores(maior < 1000);
        eixoY.setAutoRangeIncludesZero(false);

        // ── Renderer ──────────────────────────────────────────────────────
        LocalDate hoje = LocalDate.now();
        long hojeMs = inicioDoDia(hoje);
        // o ponto de hoje fica verde
        java.util.function.Function<Integer, java.awt.Color> corDoItem =
                item -> serie.getTimePeriod(item).getFirstMillisecond() == hojeMs ? verde : cor;
        renderer = estilo == Estilo.ONDA
                ? GraficoUtil.rendererOnda(cor, corDoItem)
                : GraficoUtil.rendererArea(cor, corDoItem);
        DecimalFormat brl = new DecimalFormat("'R$ '#,##0.00", DecimalFormatSymbols.getInstance(PT_BR));
        renderer.setDefaultToolTipGenerator(new StandardXYToolTipGenerator(
                "{1} — {2}", new SimpleDateFormat("dd/MM/yyyy", PT_BR), brl));

        // ── Plot / chart ──────────────────────────────────────────────────
        XYPlot plot = new XYPlot(ds, eixoX, eixoY, renderer);
        GraficoUtil.estilizarPlot(plot, estilo == Estilo.ONDA);
        plot.setDomainPannable(true);

        ValueMarker marcaHoje = new ValueMarker(hojeMs + DIA_MS / 2,
                GraficoUtil.comAlfa(verde, .35), new java.awt.BasicStroke(1f));
        marcaHoje.setLabel("Hoje");
        marcaHoje.setLabelFont(GraficoUtil.FONTE_EIXO);
        marcaHoje.setLabelPaint(verde);
        marcaHoje.setLabelAnchor(RectangleAnchor.TOP_LEFT);
        marcaHoje.setLabelTextAnchor(TextAnchor.TOP_RIGHT);
        plot.addDomainMarker(marcaHoje, org.jfree.chart.ui.Layer.BACKGROUND);

        JFreeChart chart = new JFreeChart(null, null, plot, false);
        chart.setBackgroundPaint(bgCard);
        chart.setBorderVisible(false);

        eixoX.addChangeListener(e -> aoMudarIntervalo());

        // ── Cabeçalho com atalhos de período ──────────────────────────────
        Label lblTitulo = new Label(titulo);
        lblTitulo.getStyleClass().add("card-title");
        Tooltip.install(lblTitulo, new Tooltip(
                "Roda do mouse: zoom • Arrastar: selecionar período • Ctrl + arrastar: mover • Duplo clique: tudo"));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(6, lblTitulo, spacer);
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

        if (pontos.isEmpty()) {
            Label vazio = new Label(textoVazio);
            vazio.setStyle("-fx-text-fill: #7d8fa0;");
            StackPane holder = new StackPane(vazio);
            holder.setPrefSize(400, 240);
            header.getChildren().stream().filter(n -> n instanceof ToggleButton).forEach(n -> n.setDisable(true));
            getChildren().addAll(header, holder);
            return;
        }

        // Visão inicial: ano selecionado (se houver dados nele) ou tudo
        boolean temNoAno = anoInicial != null && pontos.stream().anyMatch(p -> p.data().getYear() == anoInicial);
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

    private LocalDate primeiraData() { return pontos.get(0).data(); }

    private LocalDate ultimaData() {
        return pontos.stream().map(Ponto::data).max(LocalDate::compareTo).orElse(LocalDate.now());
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

    /** Ajusta o eixo Y aos pontos visíveis, mostra/esconde os anéis (onda) e atualiza o rodapé. */
    private void aoMudarIntervalo() {
        long ini = (long) eixoX.getLowerBound();
        long fim = (long) eixoX.getUpperBound();

        Ponto primeiro = null, ultimo = null;
        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        int n = 0;
        for (Ponto v : pontos) {
            long t = inicioDoDia(v.data()) + DIA_MS / 2;
            if (t < ini || t > fim) continue;
            if (primeiro == null) primeiro = v;
            ultimo = v;
            min = Math.min(min, v.valor());
            max = Math.max(max, v.valor());
            n++;
        }

        if (n > 0) {
            double folga = Math.max((max - min) * 0.08, Math.max(Math.abs(max) * 0.01, 0.01));
            eixoY.setRange(min - folga, max + folga);
        }
        if (estilo == Estilo.ONDA) renderer.setSeriesShapesVisible(0, n <= GraficoUtil.MAX_PONTOS_VISIVEIS);

        long[] at = intervaloAtalho;
        boolean manual = at == null || Math.abs(at[0] - ini) > 1000 || Math.abs(at[1] - fim) > 1000;

        String periodo = FMT_DATA.format(toLocalDate(ini)) + " – " + FMT_DATA.format(toLocalDate(fim - 1));
        String texto;
        if (n == 0) {
            texto = periodo + "  ·  sem registros no período";
        } else if (n == 1) {
            texto = periodo + "  ·  1 registro  ·  " + FormatUtil.brl(primeiro.valor());
        } else {
            double delta = ultimo.valor() - primeiro.valor();
            double pct = primeiro.valor() != 0 ? delta / primeiro.valor() * 100 : 0;
            texto = periodo + "  ·  " + n + " registros  ·  " +
                    FormatUtil.brl(primeiro.valor()) + " → " + FormatUtil.brl(ultimo.valor()) +
                    "  ·  " + FormatUtil.sinalBrl(delta) + " (" + FormatUtil.sinalPct(pct) + ")" +
                    "  ·  mín " + FormatUtil.brl(min) + "  máx " + FormatUtil.brl(max);
        }
        String cor = n < 2 ? "#7d8fa0"
                : (ultimo.valor() >= primeiro.valor() ? "#3fb950" : "#f85149");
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
