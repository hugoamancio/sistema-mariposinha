package br.sistema.presentation.dashboard;

import br.sistema.application.dto.BlocoDashboard;
import br.sistema.application.dto.MetricaDashboard;
import br.sistema.domain.model.dashboard.DashboardRegras;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DashboardPreferenciasTest {

    private Preferences node;
    private DashboardPreferencias preferencias;

    @BeforeEach
    void setUp() throws Exception {
        node = Preferences.userNodeForPackage(DashboardPreferenciasTest.class)
                .node("teste-dashboard-" + System.nanoTime());
        preferencias = new DashboardPreferencias(node);
    }

    @AfterEach
    void tearDown() throws Exception {
        node.removeNode();
    }

    @Test
    void semNadaGravadoUsaOsPadroes() {
        assertEquals(PeriodoPreset.ULTIMOS_30_DIAS, preferencias.periodo());
        assertEquals(MetricaDashboard.FATURAMENTO, preferencias.metrica());
        assertEquals(
                Set.of(BlocoDashboard.TOP_PRODUTOS, BlocoDashboard.ULTIMAS_VENDAS),
                preferencias.blocos());
        assertEquals(MetricaDashboard.values().length, preferencias.kpis().size());
    }

    @Test
    void periodoEMetricaSobrevivemAoFechamento() {
        preferencias.salvarPeriodo(PeriodoPreset.ULTIMOS_7_DIAS);
        preferencias.salvarMetrica(MetricaDashboard.TICKET_MEDIO);

        DashboardPreferencias novaSessao = new DashboardPreferencias(node);
        assertEquals(PeriodoPreset.ULTIMOS_7_DIAS, novaSessao.periodo());
        assertEquals(MetricaDashboard.TICKET_MEDIO, novaSessao.metrica());
    }

    @Test
    void blocosSobrevivemAoFechamento() {
        preferencias.salvarBlocos(new LinkedHashSet<>(
                Set.of(BlocoDashboard.FORMAS_PAGAMENTO, BlocoDashboard.ESTOQUE_BAIXO)));

        Set<BlocoDashboard> lidos = new DashboardPreferencias(node).blocos();
        assertEquals(2, lidos.size());
        assertTrue(lidos.contains(BlocoDashboard.FORMAS_PAGAMENTO));
        assertTrue(lidos.contains(BlocoDashboard.ESTOQUE_BAIXO));
    }

    @Test
    void nenhumBlocoTambemEhUmaEscolhaValida() {
        preferencias.salvarBlocos(new LinkedHashSet<>());

        assertTrue(new DashboardPreferencias(node).blocos().isEmpty());
    }

    @Test
    void naoDevolveMaisBlocosDoQueOPainelComporta() {
        // Mesmo com lixo gravado por uma versão anterior, a leitura respeita o teto.
        node.put("blocos", "TOP_PRODUTOS,ULTIMAS_VENDAS,CATEGORIAS,ESTOQUE_BAIXO");

        assertEquals(DashboardRegras.MAX_BLOCOS_SECUNDARIOS, preferencias.blocos().size());
    }

    @Test
    void valorDesconhecidoNaoImpedeOPainelDeAbrir() {
        node.put("periodo", "PERIODO_QUE_NAO_EXISTE");
        node.put("metrica", "METRICA_ANTIGA");
        node.put("blocos", "BLOCO_REMOVIDO,ULTIMAS_VENDAS");

        assertEquals(PeriodoPreset.ULTIMOS_30_DIAS, preferencias.periodo());
        assertEquals(MetricaDashboard.FATURAMENTO, preferencias.metrica());
        assertEquals(Set.of(BlocoDashboard.ULTIMAS_VENDAS), preferencias.blocos());
    }

    @Test
    void kpisSobrevivemEnuncaFicamVazios() {
        preferencias.salvarKpis(new LinkedHashSet<>(Set.of(MetricaDashboard.VENDAS)));
        assertEquals(Set.of(MetricaDashboard.VENDAS), new DashboardPreferencias(node).kpis());

        node.put("kpis", "");
        Set<MetricaDashboard> recuperados = new DashboardPreferencias(node).kpis();
        assertFalse(recuperados.isEmpty(), "sem indicadores o topo do painel ficaria vazio");
    }
}
