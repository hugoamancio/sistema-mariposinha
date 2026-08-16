package br.sistema.application.service;

import br.sistema.application.auth.AuthorizationService;
import br.sistema.application.auth.Permissao;
import br.sistema.application.auth.SessionContext;
import br.sistema.application.auth.SessionManager;
import br.sistema.application.port.persistence.ConfiguracaoRepository;
import br.sistema.domain.model.fiscal.AmbienteFiscal;
import br.sistema.domain.model.fiscal.Emitente;
import br.sistema.domain.model.fiscal.FiscalRegras;
import br.sistema.domain.model.fiscal.RegimeTributario;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Lê e grava os dados fiscais da loja.
 *
 * <p>Ficam na tabela {@code configuracao}, não em {@code application.properties}:
 * são dados <b>da loja</b>, editáveis pelo administrador em tempo de execução e
 * que precisam acompanhar o banco no backup. O properties é do build.
 *
 * <p>A leitura é tolerante — qualquer chave ausente vira o valor neutro e o
 * emitente volta incompleto, nunca uma exceção. A tela precisa poder mostrar
 * "faltam estes campos"; estourar no carregamento só deixaria a tela em branco.
 * A <b>escrita</b>, ao contrário, valida: gravar um CNPJ inválido só adiaria o
 * erro para o meio de uma venda.
 */
public final class EmitenteService {

    private static final Logger log = LoggerFactory.getLogger(EmitenteService.class);

    private static final String PREFIXO = "fiscal.emitente.";

    private static final String CNPJ = PREFIXO + "cnpj";
    private static final String RAZAO_SOCIAL = PREFIXO + "razaoSocial";
    private static final String NOME_FANTASIA = PREFIXO + "nomeFantasia";
    private static final String INSCRICAO_ESTADUAL = PREFIXO + "inscricaoEstadual";
    private static final String REGIME = PREFIXO + "regime";
    private static final String AMBIENTE = PREFIXO + "ambiente";
    private static final String SERIE_NFCE = PREFIXO + "serieNfce";
    private static final String LOGRADOURO = PREFIXO + "logradouro";
    private static final String NUMERO = PREFIXO + "numero";
    private static final String COMPLEMENTO = PREFIXO + "complemento";
    private static final String BAIRRO = PREFIXO + "bairro";
    private static final String MUNICIPIO = PREFIXO + "municipio";
    private static final String CODIGO_IBGE = PREFIXO + "codigoMunicipioIbge";
    private static final String UF = PREFIXO + "uf";
    private static final String CEP = PREFIXO + "cep";

    private final ConfiguracaoRepository configuracaoRepository;
    private final AuthorizationService authorizationService;
    private final SessionManager sessionManager;
    private final AuditoriaService auditoriaService;

    public EmitenteService(
            ConfiguracaoRepository configuracaoRepository,
            AuthorizationService authorizationService,
            SessionManager sessionManager,
            AuditoriaService auditoriaService
    ) {
        this.configuracaoRepository = configuracaoRepository;
        this.authorizationService = authorizationService;
        this.sessionManager = sessionManager;
        this.auditoriaService = auditoriaService;
    }

    /**
     * Emitente atual. Nunca lança: instalação nova devolve
     * {@link Emitente#naoConfigurado()}.
     */
    public Emitente carregar() {
        Map<String, String> valores;
        try {
            valores = configuracaoRepository.valoresComPrefixo(PREFIXO);
        } catch (RuntimeException ex) {
            log.warn("Não foi possível ler a configuração fiscal; assumindo emitente não configurado", ex);
            return Emitente.naoConfigurado();
        }
        return new Emitente(
                texto(valores, CNPJ),
                texto(valores, RAZAO_SOCIAL),
                opcional(valores, NOME_FANTASIA),
                texto(valores, INSCRICAO_ESTADUAL),
                regimeDe(texto(valores, REGIME)),
                ambienteDe(texto(valores, AMBIENTE)),
                texto(valores, SERIE_NFCE),
                new Emitente.Endereco(
                        texto(valores, LOGRADOURO),
                        texto(valores, NUMERO),
                        opcional(valores, COMPLEMENTO),
                        texto(valores, BAIRRO),
                        texto(valores, MUNICIPIO),
                        texto(valores, CODIGO_IBGE),
                        texto(valores, UF),
                        texto(valores, CEP))
        );
    }

    /**
     * Grava o emitente. Exige {@link Permissao#CONFIGURAR_SISTEMA}.
     *
     * @throws IllegalArgumentException se o CNPJ informado for inválido
     */
    public Emitente salvar(Emitente emitente) {
        authorizationService.require(Permissao.CONFIGURAR_SISTEMA);
        SessionContext session = sessionManager.requireCurrent();

        // CNPJ vazio é aceito (cadastro em andamento); CNPJ preenchido e errado
        // não — seria um erro de digitação virando rejeição da SEFAZ mais tarde.
        if (!emitente.cnpj().isEmpty()) {
            FiscalRegras.validarCnpjEmitente(emitente.cnpj());
        }

        Emitente anterior = carregar();
        Map<String, String> valores = new LinkedHashMap<>();
        valores.put(CNPJ, emitente.cnpj());
        valores.put(RAZAO_SOCIAL, emitente.razaoSocial());
        valores.put(NOME_FANTASIA, emitente.nomeFantasia().orElse(""));
        valores.put(INSCRICAO_ESTADUAL, emitente.inscricaoEstadual());
        valores.put(REGIME, emitente.regime().name());
        valores.put(AMBIENTE, emitente.ambiente().name());
        valores.put(SERIE_NFCE, emitente.serieNfce());
        Emitente.Endereco endereco = emitente.endereco();
        valores.put(LOGRADOURO, endereco.logradouro());
        valores.put(NUMERO, endereco.numero());
        valores.put(COMPLEMENTO, endereco.complemento().orElse(""));
        valores.put(BAIRRO, endereco.bairro());
        valores.put(MUNICIPIO, endereco.municipio());
        valores.put(CODIGO_IBGE, endereco.codigoMunicipioIbge());
        valores.put(UF, endereco.uf());
        valores.put(CEP, endereco.cep());

        configuracaoRepository.salvarTodas(valores);

        auditoriaService.registrarConfiguracaoFiscal(session, descreverMudanca(anterior, emitente));
        return carregar();
    }

    /** {@code true} se o emitente tem o mínimo para emitir. */
    public boolean configurado() {
        return carregar().configurado();
    }

    /**
     * Descreve a mudança para a auditoria, destacando a troca de ambiente — é a
     * alteração com consequência jurídica, não apenas administrativa.
     */
    private static String descreverMudanca(Emitente anterior, Emitente novo) {
        StringBuilder texto = new StringBuilder("cnpj=" + mascarar(novo.cnpj()));
        if (anterior.ambiente() != novo.ambiente()) {
            texto.append("; ambiente: ")
                    .append(anterior.ambiente().rotulo())
                    .append(" -> ")
                    .append(novo.ambiente().rotulo());
        }
        if (anterior.regime() != novo.regime()) {
            texto.append("; regime: ")
                    .append(anterior.regime().name())
                    .append(" -> ")
                    .append(novo.regime().name());
        }
        return texto.toString();
    }

    /** CNPJ no log fica parcialmente oculto — auditoria não precisa do número inteiro. */
    private static String mascarar(String cnpj) {
        if (cnpj == null || cnpj.length() < 6) {
            return "(vazio)";
        }
        return cnpj.substring(0, 2) + "***" + cnpj.substring(cnpj.length() - 4);
    }

    private static String texto(Map<String, String> valores, String chave) {
        String valor = valores.get(chave);
        return valor == null ? "" : valor;
    }

    private static Optional<String> opcional(Map<String, String> valores, String chave) {
        String valor = texto(valores, chave);
        return valor.isBlank() ? Optional.empty() : Optional.of(valor);
    }

    /** Valor inválido no banco não pode derrubar a tela; cai no padrão mais conservador. */
    private static RegimeTributario regimeDe(String valor) {
        try {
            return valor.isBlank() ? RegimeTributario.SIMPLES_NACIONAL : RegimeTributario.valueOf(valor);
        } catch (IllegalArgumentException e) {
            log.warn("Regime tributário desconhecido na configuração: '{}'", valor);
            return RegimeTributario.SIMPLES_NACIONAL;
        }
    }

    /**
     * Ambiente desconhecido vira {@link AmbienteFiscal#HOMOLOGACAO}. O erro
     * seguro é o que <b>não</b> emite documento com valor fiscal.
     */
    private static AmbienteFiscal ambienteDe(String valor) {
        try {
            return valor.isBlank() ? AmbienteFiscal.HOMOLOGACAO : AmbienteFiscal.valueOf(valor);
        } catch (IllegalArgumentException e) {
            log.warn("Ambiente fiscal desconhecido na configuração: '{}'", valor);
            return AmbienteFiscal.HOMOLOGACAO;
        }
    }
}
