package br.investimentos.ui.rendavariavel;

import br.investimentos.model.VacMensal;
import br.investimentos.ui.util.GraficoUtil;
import br.investimentos.ui.util.SerieZoomCard;

import java.util.List;

/** Card "Valor da Cota": histórico diário do VAC de um ativo, com zoom, no estilo área. */
public class ValorCotaCard extends SerieZoomCard {

    /**
     * @param vacs       histórico completo do ativo, em ordem cronológica
     * @param anoInicial ano mostrado ao abrir (ou {@code null} para todo o período)
     */
    public ValorCotaCard(List<VacMensal> vacs, Integer anoInicial) {
        super("Valor da Cota",
              vacs.stream().map(v -> new Ponto(v.getData(), v.getVac())).toList(),
              anoInicial, Estilo.AREA, GraficoUtil.AZUL, "Nenhum VAC registrado.");
    }
}
