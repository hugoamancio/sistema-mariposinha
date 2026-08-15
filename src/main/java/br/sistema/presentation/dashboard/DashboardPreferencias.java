package br.sistema.presentation.dashboard;

import br.sistema.application.dto.BlocoDashboard;
import br.sistema.application.dto.MetricaDashboard;
import br.sistema.domain.model.dashboard.DashboardRegras;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * Preferências do painel guardadas na máquina do usuário.
 *
 * <p>Período, métrica do gráfico e blocos escolhidos sobrevivem ao fechamento do
 * app — quem trabalha olhando "Últimos 7 dias / Ticket médio" não quer
 * reconfigurar isso toda manhã. Fica em {@link Preferences} (registro do usuário
 * no Windows), e não no banco, porque é gosto de quem está na frente da tela, não
 * dado do negócio.
 *
 * <p>Qualquer leitura inválida (valor de enum removido, armazenamento
 * indisponível) cai no padrão em vez de estourar: preferência corrompida não pode
 * impedir o painel de abrir.
 */
final class DashboardPreferencias {

    private static final String CHAVE_PERIODO = "periodo";
    private static final String CHAVE_METRICA = "metrica";
    private static final String CHAVE_BLOCOS = "blocos";
    private static final String CHAVE_KPIS = "kpis";
    private static final String SEPARADOR = ",";

    private static final PeriodoPreset PERIODO_PADRAO = PeriodoPreset.ULTIMOS_30_DIAS;
    private static final MetricaDashboard METRICA_PADRAO = MetricaDashboard.FATURAMENTO;
    private static final List<BlocoDashboard> BLOCOS_PADRAO =
            List.of(BlocoDashboard.TOP_PRODUTOS, BlocoDashboard.ULTIMAS_VENDAS);

    private final Preferences prefs;

    DashboardPreferencias() {
        this(Preferences.userNodeForPackage(DashboardPreferencias.class).node("dashboard"));
    }

    DashboardPreferencias(Preferences prefs) {
        this.prefs = prefs;
    }

    PeriodoPreset periodo() {
        return lerEnum(CHAVE_PERIODO, PeriodoPreset.class, PERIODO_PADRAO);
    }

    void salvarPeriodo(PeriodoPreset preset) {
        gravar(CHAVE_PERIODO, preset.name());
    }

    MetricaDashboard metrica() {
        return lerEnum(CHAVE_METRICA, MetricaDashboard.class, METRICA_PADRAO);
    }

    void salvarMetrica(MetricaDashboard metrica) {
        gravar(CHAVE_METRICA, metrica.name());
    }

    /** Blocos complementares, já limitados ao máximo que o painel comporta. */
    Set<BlocoDashboard> blocos() {
        String bruto = ler(CHAVE_BLOCOS, null);
        if (bruto == null) {
            return new LinkedHashSet<>(BLOCOS_PADRAO);
        }
        Set<BlocoDashboard> blocos = new LinkedHashSet<>();
        for (String nome : bruto.split(SEPARADOR)) {
            String limpo = nome.trim();
            if (limpo.isEmpty() || blocos.size() >= DashboardRegras.MAX_BLOCOS_SECUNDARIOS) {
                continue;
            }
            try {
                blocos.add(BlocoDashboard.valueOf(limpo));
            } catch (IllegalArgumentException ignored) {
                // Bloco que não existe mais nesta versão: ignora e segue.
            }
        }
        return blocos;
    }

    /**
     * Indicadores exibidos no topo. Some um card e os outros ocupam o espaço; some
     * o último e o painel perderia sua razão de existir, então pelo menos um
     * sempre volta.
     */
    Set<MetricaDashboard> kpis() {
        String bruto = ler(CHAVE_KPIS, null);
        if (bruto == null) {
            return new LinkedHashSet<>(List.of(MetricaDashboard.values()));
        }
        Set<MetricaDashboard> kpis = new LinkedHashSet<>();
        for (MetricaDashboard metrica : MetricaDashboard.values()) {
            for (String nome : bruto.split(SEPARADOR)) {
                if (metrica.name().equals(nome.trim())) {
                    kpis.add(metrica);
                }
            }
        }
        return kpis.isEmpty() ? new LinkedHashSet<>(List.of(MetricaDashboard.values())) : kpis;
    }

    void salvarKpis(Set<MetricaDashboard> kpis) {
        List<String> nomes = new ArrayList<>();
        for (MetricaDashboard metrica : kpis) {
            nomes.add(metrica.name());
        }
        gravar(CHAVE_KPIS, String.join(SEPARADOR, nomes));
    }

    void salvarBlocos(Set<BlocoDashboard> blocos) {
        List<String> nomes = new ArrayList<>();
        for (BlocoDashboard bloco : blocos) {
            if (nomes.size() >= DashboardRegras.MAX_BLOCOS_SECUNDARIOS) {
                break;
            }
            nomes.add(bloco.name());
        }
        gravar(CHAVE_BLOCOS, String.join(SEPARADOR, nomes));
    }

    private <E extends Enum<E>> E lerEnum(String chave, Class<E> tipo, E padrao) {
        String valor = ler(chave, null);
        if (valor == null) {
            return padrao;
        }
        try {
            return Enum.valueOf(tipo, valor);
        } catch (IllegalArgumentException e) {
            return padrao;
        }
    }

    private String ler(String chave, String padrao) {
        try {
            return prefs.get(chave, padrao);
        } catch (RuntimeException e) {
            return padrao;
        }
    }

    private void gravar(String chave, String valor) {
        try {
            prefs.put(chave, valor);
            prefs.flush();
        } catch (BackingStoreException | RuntimeException e) {
            // Sem persistir, o painel continua funcionando na sessão atual.
        }
    }
}
