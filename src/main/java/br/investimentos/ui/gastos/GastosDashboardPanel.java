package br.investimentos.ui.gastos;

import br.investimentos.service.GastosService;
import br.investimentos.service.GastosService.ResumoMensal;
import br.investimentos.ui.util.FormatUtil;
import br.investimentos.ui.util.GraficoUtil;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import org.jfree.chart.JFreeChart;
import org.jfree.data.category.DefaultCategoryDataset;

import java.time.LocalDate;
import java.util.List;
import javafx.util.StringConverter;

public class GastosDashboardPanel extends BorderPane {

    private static final String[] MESES_ABREV = {
        "", "Jan", "Fev", "Mar", "Abr", "Mai", "Jun",
        "Jul", "Ago", "Set", "Out", "Nov", "Dez"
    };

    private final GastosService svc;

    private ComboBox<Integer> yearCombo;
    private VBox contentBox;
    private int anoSelecionado;

    public GastosDashboardPanel(GastosService svc) {
        this.svc = svc;
        this.anoSelecionado = LocalDate.now().getYear();
        construir();
    }

    private void construir() {
        HBox header = new HBox(12);
        header.getStyleClass().add("dash-header");
        header.setAlignment(Pos.CENTER_LEFT);

        Label title = new Label("💸 Gastos — Dashboard");
        title.getStyleClass().add("page-title");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        yearCombo = new ComboBox<>();
        yearCombo.setPrefWidth(160);
        yearCombo.setConverter(new StringConverter<>() {
            @Override public String toString(Integer v) {
                if (v == null) return "";
                return v == GastosService.ANO_TODOS ? "Todos os anos" : String.valueOf(v);
            }
            @Override public Integer fromString(String s) { return null; }
        });
        yearCombo.setOnAction(e -> {
            if (yearCombo.getValue() != null) { anoSelecionado = yearCombo.getValue(); refresh(); }
        });
        populateYearCombo();

        header.getChildren().addAll(title, spacer, yearCombo);
        setTop(header);

        contentBox = new VBox(16);
        contentBox.setPadding(new Insets(20, 24, 24, 24));

        ScrollPane scroll = new ScrollPane(contentBox);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
        setCenter(scroll);

        refresh();
    }

    private void populateYearCombo() {
        List<Integer> anos = svc.anosComDados();
        int atual = LocalDate.now().getYear();
        if (!anos.contains(atual)) anos.add(0, atual);
        yearCombo.getItems().setAll(anos);
        yearCombo.getItems().add(GastosService.ANO_TODOS);
        yearCombo.setValue(anoSelecionado);
    }

    public void refresh() {
        double gt  = svc.calcularGT(anoSelecionado);
        double gat = svc.calcularGAT(anoSelecionado);
        double gdt = svc.calcularGDT(anoSelecionado);
        double gmt = svc.calcularGMT(anoSelecionado);
        double gmp = svc.calcularGMP();
        double vma = svc.calcularValorMensalAtivas();

        List<ResumoMensal> porMes = svc.calcularPorMes(anoSelecionado);

        contentBox.getChildren().clear();
        contentBox.getChildren().add(buildKpiRow(gt, gat, gdt, gmt));
        contentBox.getChildren().add(buildMensalidadesRow(gmp, vma));
        contentBox.getChildren().add(buildMultiLineChart(porMes));
        contentBox.getChildren().add(buildTotalLineChart(porMes));
        contentBox.getChildren().add(buildTabelaMensal(porMes));
    }

    // ── KPI cards ────────────────────────────────────────────────────────

    private HBox buildKpiRow(double gt, double gat, double gdt, double gmt) {
        HBox row = new HBox(12);

        VBox kGT  = makeKpiCard("Gastos Totais",      FormatUtil.brl(gt),  "GT",  "#f0883e");
        VBox kGAT = makeKpiCard("Gastos Alimentar",   FormatUtil.brl(gat), "GAT", "#e3b341");
        VBox kGDT = makeKpiCard("Gastos Diversos",    FormatUtil.brl(gdt), "GDT", "#58a6ff");
        VBox kGMT = makeKpiCard("Gastos Mensalidades",FormatUtil.brl(gmt), "GMT", "#bc8cff");

        for (VBox card : new VBox[]{kGT, kGAT, kGDT, kGMT}) {
            card.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(card, Priority.ALWAYS);
        }
        row.getChildren().addAll(kGT, kGAT, kGDT, kGMT);
        return row;
    }

    private VBox makeKpiCard(String label, String value, String sublabel, String accent) {
        VBox card = new VBox(6);
        card.getStyleClass().add("kpi-card");
        card.setStyle(String.format(
                "-fx-border-color: #2a3441 #2a3441 #2a3441 %s; -fx-border-width: 1 1 1 3; " +
                "-fx-border-radius: 0 10 10 0; -fx-background-radius: 0 10 10 0;", accent));

        Label lbl = new Label(label);
        lbl.getStyleClass().add("kpi-label");

        Label val = new Label(value);
        val.getStyleClass().add("kpi-value");

        Label sub = new Label(sublabel);
        sub.getStyleClass().add("card-label");

        card.getChildren().addAll(lbl, val, sub);
        return card;
    }

    // ── GMP + valor mensal das mensalidades ativas ───────────────────────

    private HBox buildMensalidadesRow(double gmp, double vma) {
        int anoAtual = java.time.LocalDate.now().getYear();

        VBox card = new VBox(6);
        card.getStyleClass().add("kpi-card");
        card.setStyle("-fx-border-color: #2a3441 #2a3441 #2a3441 #3fb950; " +
                "-fx-border-width: 1 1 1 3; -fx-border-radius: 0 10 10 0; -fx-background-radius: 0 10 10 0;");

        Label lbl = new Label("Previsão de mensalidades para " + anoAtual);
        lbl.getStyleClass().add("kpi-label");

        Label val = new Label(FormatUtil.brl(gmp));
        val.getStyleClass().add("kpi-value");

        Label sub = new Label("GMP — do início até Dez/" + anoAtual);
        sub.getStyleClass().add("card-label");

        card.getChildren().addAll(lbl, val, sub);
        card.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(card, Priority.ALWAYS);

        VBox vmaCard = makeKpiCard("Valor mensal das mensalidades", FormatUtil.brl(vma),
                "Soma das mensalidades ativas", "#bc8cff");
        vmaCard.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(vmaCard, Priority.ALWAYS);

        return new HBox(12, card, vmaCard);
    }

    // ── Gráfico multi-série (GAT + GDT + GMT), em degraus ───────────────

    private VBox buildMultiLineChart(List<ResumoMensal> dados) {
        DefaultCategoryDataset ds = new DefaultCategoryDataset();
        for (ResumoMensal r : dados) {
            String label = mesLabel(r.mes(), r.ano());
            ds.addValue(r.alimentar(),   "Alimentar",    label);
            ds.addValue(r.diverso(),     "Diversos",     label);
            ds.addValue(r.mensalidade(), "Mensalidades", label);
        }

        org.jfree.chart.plot.CategoryPlot plot = planoDegrau(ds,
                GraficoUtil.AMBAR, GraficoUtil.AZUL, GraficoUtil.ROXO);
        JFreeChart chart = new JFreeChart(null, null, plot, true);
        org.jfree.chart.title.LegendTitle legend = chart.getLegend();
        legend.setBackgroundPaint(GraficoUtil.FUNDO_CARD);
        legend.setItemPaint(GraficoUtil.TEXTO_MUDO);
        legend.setItemFont(GraficoUtil.FONTE_EIXO);
        legend.setFrame(org.jfree.chart.block.BlockBorder.NONE);

        StackPane wrapper = GraficoUtil.noGrafico(chart, 400, 260);
        return GraficoUtil.card("Gastos por tipo e mês", wrapper);
    }

    // ── Gráfico GT por mês, em degraus ───────────────────────────────────

    private VBox buildTotalLineChart(List<ResumoMensal> dados) {
        DefaultCategoryDataset ds = new DefaultCategoryDataset();
        for (ResumoMensal r : dados) {
            ds.addValue(r.total(), "Total", mesLabel(r.mes(), r.ano()));
        }
        org.jfree.chart.plot.CategoryPlot plot = planoDegrau(ds, new java.awt.Color(0xf0, 0x88, 0x3e));
        StackPane wrapper = GraficoUtil.noGrafico(new JFreeChart(null, null, plot, false), 400, 220);
        return GraficoUtil.card("Gastos totais por mês (GT)", wrapper);
    }

    /** Plot em degraus com eixo de siglas ("jan/26" → "jan"), grade suave e tooltip em R$. */
    private org.jfree.chart.plot.CategoryPlot planoDegrau(DefaultCategoryDataset ds, java.awt.Color... cores) {
        org.jfree.chart.renderer.category.LineAndShapeRenderer rend = GraficoUtil.rendererDegrau(cores);
        rend.setDefaultToolTipGenerator(new org.jfree.chart.labels.StandardCategoryToolTipGenerator(
                "{0}, {1}: {2}", GraficoUtil.tooltipReais().getNumberFormat()));
        org.jfree.chart.axis.CategoryAxis x = GraficoUtil.eixoCategorias(
                s -> s.contains("/") ? s.substring(0, s.indexOf('/')) : s);
        org.jfree.chart.plot.CategoryPlot plot = new org.jfree.chart.plot.CategoryPlot(
                ds, x, GraficoUtil.eixoValores(false), rend);
        GraficoUtil.estilizarPlot(plot, false);
        GraficoUtil.linhaZero(plot, .6);
        return plot;
    }

    // ── Tabela mensal ────────────────────────────────────────────────────

    private VBox buildTabelaMensal(List<ResumoMensal> dados) {
        TableView<ResumoMensal> table = new TableView<>();
        table.getStyleClass().add("table-view");
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("Sem gastos no período selecionado."));

        TableColumn<ResumoMensal, String> cMes = new TableColumn<>("Mês");
        cMes.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(
                FormatUtil.mesAno(c.getValue().mes(), c.getValue().ano())));
        cMes.setPrefWidth(90);

        TableColumn<ResumoMensal, String> cAli = new TableColumn<>("Alimentar");
        cAli.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(
                FormatUtil.brl(c.getValue().alimentar())));
        cAli.setStyle("-fx-alignment: CENTER-RIGHT;");
        cAli.setPrefWidth(130);

        TableColumn<ResumoMensal, String> cDiv = new TableColumn<>("Diversos");
        cDiv.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(
                FormatUtil.brl(c.getValue().diverso())));
        cDiv.setStyle("-fx-alignment: CENTER-RIGHT;");
        cDiv.setPrefWidth(130);

        TableColumn<ResumoMensal, String> cMen = new TableColumn<>("Mensalidades");
        cMen.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(
                FormatUtil.brl(c.getValue().mensalidade())));
        cMen.setStyle("-fx-alignment: CENTER-RIGHT;");
        cMen.setPrefWidth(130);

        TableColumn<ResumoMensal, String> cTot = new TableColumn<>("Total");
        cTot.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(
                FormatUtil.brl(c.getValue().total())));
        cTot.setStyle("-fx-alignment: CENTER-RIGHT;");
        cTot.setPrefWidth(130);
        cTot.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setText(null); setStyle(""); return; }
                setText(item);
                setStyle("-fx-alignment: CENTER-RIGHT; -fx-font-weight: bold;");
            }
        });

        table.getColumns().addAll(cMes, cAli, cDiv, cMen, cTot);
        table.getItems().addAll(dados);

        int rowH = 32, headerH = 30;
        table.setPrefHeight(Math.max(3, dados.size()) * rowH + headerH);

        Label titleLbl = new Label("Resumo Mensal");
        titleLbl.getStyleClass().add("section-title");
        VBox box = new VBox(8, titleLbl, table);
        box.getStyleClass().add("card");
        return box;
    }

    private String mesLabel(int mes, int ano) {
        return MESES_ABREV[mes] + "/" + (ano % 100);
    }
}
