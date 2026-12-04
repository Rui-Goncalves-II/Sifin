package br.investimentos.ui.rendavariavel;

import br.investimentos.model.Investimento;
import br.investimentos.model.VacMensal;
import br.investimentos.repository.VacMensalRepository;
import br.investimentos.ui.util.InputUtil;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Modality;

import java.time.LocalDate;

public class VacFormDialog extends Dialog<Void> {

    /** Novo registro — data padrão = hoje. */
    public VacFormDialog(Investimento inv, VacMensalRepository vacRepo) {
        this(inv, vacRepo, null);
    }

    /** Edição de registro existente — período pré-preenchido e bloqueado. */
    public VacFormDialog(Investimento inv, VacMensalRepository vacRepo, VacMensal existente) {
        setTitle((existente == null ? "Atualizar" : "Editar") + " VAC — " + inv.getNome());
        initModality(Modality.APPLICATION_MODAL);

        LocalDate hoje = LocalDate.now();
        int diaInicial = existente != null ? existente.getPeriodoDia() : hoje.getDayOfMonth();
        int mesInicial = existente != null ? existente.getPeriodoMes() : hoje.getMonthValue();
        int anoInicial = existente != null ? existente.getPeriodoAno() : hoje.getYear();

        GridPane form = new GridPane();
        form.setHgap(12); form.setVgap(10);
        form.setPadding(new Insets(20, 24, 20, 24));
        form.setMinWidth(380);

        ComboBox<Integer> fDia = new ComboBox<>();
        for (int d = 1; d <= 31; d++) fDia.getItems().add(d);
        fDia.setValue(diaInicial);
        ComboBox<Integer> fMes = new ComboBox<>();
        for (int m = 1; m <= 12; m++) fMes.getItems().add(m);
        fMes.setValue(mesInicial);
        TextField fAno = new TextField();
        fAno.setPrefWidth(80);
        InputUtil.applyIntegerFilter(fAno);
        fAno.setText(String.valueOf(anoInicial));

        // Ao editar, período é fixo
        if (existente != null) {
            fDia.setDisable(true);
            fMes.setDisable(true);
            fAno.setDisable(true);
        }

        HBox periodoBox = new HBox(8, fDia, new Label("/"), fMes, new Label("/ "), fAno);
        periodoBox.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        addRow(form, 0, "Data (dia/mês/ano)", periodoBox);

        TextField fVac = new TextField();
        InputUtil.applyDecimalFilter(fVac);
        fVac.setPromptText("Ex: 12,50");
        addRow(form, 1, "VAC (R$) *", fVac);

        if (existente != null) {
            fVac.setText(String.valueOf(existente.getVac()).replace(".", ","));
        } else {
            vacRepo.find(inv.getId(), diaInicial, mesInicial, anoInicial).ifPresent(v ->
                    fVac.setText(String.valueOf(v.getVac()).replace(".", ",")));
        }

        Label errLabel = new Label();
        errLabel.setStyle("-fx-text-fill: #c62828;");
        getDialogPane().setContent(new VBox(8, form, errLabel));

        ButtonType btnSalvar = new ButtonType("Salvar VAC", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(btnSalvar, ButtonType.CANCEL);

        ((Button) getDialogPane().lookupButton(btnSalvar)).addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
            try {
                int dia = fDia.getValue();
                int mes = fMes.getValue();
                int ano = Integer.parseInt(fAno.getText().strip());
                if (dia > java.time.YearMonth.of(ano, mes).lengthOfMonth()) {
                    errLabel.setText("Dia inválido para o mês informado.");
                    e.consume();
                    return;
                }
                double vac = InputUtil.parseDoubleField(fVac.getText());
                VacMensal v = existente != null ? existente : new VacMensal();
                v.setInvestimentoId(inv.getId());
                v.setPeriodoDia(dia);
                v.setPeriodoMes(mes);
                v.setPeriodoAno(ano);
                v.setVac(vac);
                v.setFonte("MANUAL");
                vacRepo.salvar(v);
            } catch (NumberFormatException ex) {
                errLabel.setText("Valor inválido.");
                e.consume();
            }
        });

        setResultConverter(b -> null);
        getDialogPane().setMinWidth(420);
    }

    private void addRow(GridPane grid, int row, String label, javafx.scene.Node field) {
        Label lbl = new Label(label); lbl.getStyleClass().add("form-label");
        GridPane.setColumnIndex(lbl, 0); GridPane.setRowIndex(lbl, row);
        GridPane.setColumnIndex(field, 1); GridPane.setRowIndex(field, row);
        GridPane.setHgrow(field, Priority.ALWAYS);
        grid.getChildren().addAll(lbl, field);
    }
}
