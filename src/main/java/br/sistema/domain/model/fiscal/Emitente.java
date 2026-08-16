package br.sistema.domain.model.fiscal;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A loja, do ponto de vista fiscal.
 *
 * <p>Nenhum destes dados existia no sistema — o cadastro era puramente
 * comercial. Sem eles não há emissão possível, e por isso o record sabe dizer
 * {@link #pendencias()}: a interface precisa listar o que falta, não apenas
 * recusar a emissão.
 *
 * <p>Segredos ({@code cscToken}, senha de certificado, token do provedor) são
 * mantidos fora deste record de propósito — ver
 * {@code CredenciaisFiscais}. Assim o emitente pode ser logado, serializado e
 * exibido sem risco de vazar credencial.
 */
public record Emitente(
        String cnpj,
        String razaoSocial,
        Optional<String> nomeFantasia,
        String inscricaoEstadual,
        RegimeTributario regime,
        AmbienteFiscal ambiente,
        String serieNfce,
        Endereco endereco
) {

    /** Série usada quando o cadastro não define outra. */
    public static final String SERIE_PADRAO = "1";

    public Emitente {
        cnpj = FiscalRegras.apenasDigitos(cnpj);
        razaoSocial = textoOuVazio(razaoSocial);
        inscricaoEstadual = textoOuVazio(inscricaoEstadual).toUpperCase(java.util.Locale.ROOT);
        serieNfce = textoOuVazio(serieNfce).isEmpty() ? SERIE_PADRAO : textoOuVazio(serieNfce);
        nomeFantasia = nomeFantasia == null ? Optional.empty() : nomeFantasia;
        regime = regime == null ? RegimeTributario.SIMPLES_NACIONAL : regime;
        ambiente = ambiente == null ? AmbienteFiscal.HOMOLOGACAO : ambiente;
        endereco = endereco == null ? Endereco.vazio() : endereco;
    }

    /** Emitente ainda não configurado — estado inicial de toda instalação. */
    public static Emitente naoConfigurado() {
        return new Emitente(
                "", "", Optional.empty(), "",
                RegimeTributario.SIMPLES_NACIONAL,
                AmbienteFiscal.HOMOLOGACAO,
                SERIE_PADRAO,
                Endereco.vazio());
    }

    /**
     * Tudo que impede a emissão, em linguagem de operador. Lista vazia = pronto.
     */
    public List<String> pendencias() {
        List<String> faltando = new ArrayList<>();
        if (!FiscalRegras.cnpjValido(cnpj)) {
            faltando.add(cnpj.isEmpty() ? "CNPJ" : "CNPJ inválido (dígito verificador não confere)");
        }
        if (razaoSocial.isEmpty()) {
            faltando.add("Razão social");
        }
        if (inscricaoEstadual.isEmpty()) {
            faltando.add("Inscrição Estadual (use ISENTO se for o caso)");
        }
        faltando.addAll(endereco.pendencias());
        return faltando;
    }

    public boolean configurado() {
        return pendencias().isEmpty();
    }

    /** Nome a exibir: fantasia quando houver, senão a razão social. */
    public String nomeExibicao() {
        return nomeFantasia.filter(n -> !n.isBlank()).orElse(razaoSocial);
    }

    private static String textoOuVazio(String valor) {
        return valor == null ? "" : valor.trim();
    }

    /**
     * Endereço do emitente. O {@code codigoMunicipioIbge} é o campo que costuma
     * ser esquecido: a SEFAZ não aceita o nome do município como identificação —
     * exige o código de 7 dígitos da tabela do IBGE.
     */
    public record Endereco(
            String logradouro,
            String numero,
            Optional<String> complemento,
            String bairro,
            String municipio,
            String codigoMunicipioIbge,
            String uf,
            String cep
    ) {

        public Endereco {
            logradouro = textoOuVazio(logradouro);
            numero = textoOuVazio(numero);
            bairro = textoOuVazio(bairro);
            municipio = textoOuVazio(municipio);
            codigoMunicipioIbge = FiscalRegras.apenasDigitos(codigoMunicipioIbge);
            uf = textoOuVazio(uf).toUpperCase(java.util.Locale.ROOT);
            cep = FiscalRegras.apenasDigitos(cep);
            complemento = complemento == null ? Optional.empty() : complemento;
        }

        public static Endereco vazio() {
            return new Endereco("", "", Optional.empty(), "", "", "", "", "");
        }

        public List<String> pendencias() {
            List<String> faltando = new ArrayList<>();
            if (logradouro.isEmpty()) {
                faltando.add("Logradouro");
            }
            if (numero.isEmpty()) {
                faltando.add("Número");
            }
            if (bairro.isEmpty()) {
                faltando.add("Bairro");
            }
            if (municipio.isEmpty()) {
                faltando.add("Município");
            }
            if (codigoMunicipioIbge.length() != 7) {
                faltando.add("Código IBGE do município (7 dígitos)");
            }
            if (uf.length() != 2) {
                faltando.add("UF");
            }
            if (cep.length() != 8) {
                faltando.add("CEP (8 dígitos)");
            }
            return faltando;
        }
    }
}
