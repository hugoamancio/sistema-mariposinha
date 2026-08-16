package br.sistema.domain.model.fiscal;

/**
 * Validações fiscais puras — sem I/O, sem dependência de framework.
 *
 * <p>Existem para que um dado inválido seja barrado <b>aqui</b>, no cadastro, e
 * não lá na frente como rejeição da SEFAZ no meio de uma venda com o cliente no
 * caixa. Um CNPJ com dígito verificador errado ou um NCM de 7 dígitos são erros
 * detectáveis localmente; deixá-los passar transforma um erro de digitação em
 * uma venda travada.
 *
 * <p>O que estas regras <b>não</b> fazem: dizer se o NCM/CFOP/CST escolhido é o
 * correto para a mercadoria. Isso é competência do contador da loja — aqui só se
 * verifica formato e dígito verificador.
 */
public final class FiscalRegras {

    private static final int TAMANHO_CPF = 11;
    private static final int TAMANHO_CNPJ = 14;
    private static final int TAMANHO_NCM = 8;
    private static final int TAMANHO_CFOP = 4;
    private static final int TAMANHO_CEST = 7;
    private static final int TAMANHO_CHAVE_ACESSO = 44;

    private FiscalRegras() {
    }

    /** Remove tudo que não for dígito. {@code null} vira string vazia. */
    public static String apenasDigitos(String valor) {
        return valor == null ? "" : valor.replaceAll("\\D", "");
    }

    // ---------------------------------------------------------------- CPF/CNPJ

    public static boolean cpfValido(String cpf) {
        String digitos = apenasDigitos(cpf);
        if (digitos.length() != TAMANHO_CPF || todosDigitosIguais(digitos)) {
            return false;
        }
        int primeiro = digitoVerificadorCpf(digitos, 9);
        int segundo = digitoVerificadorCpf(digitos, 10);
        return primeiro == digitoEm(digitos, 9) && segundo == digitoEm(digitos, 10);
    }

    public static boolean cnpjValido(String cnpj) {
        String digitos = apenasDigitos(cnpj);
        if (digitos.length() != TAMANHO_CNPJ || todosDigitosIguais(digitos)) {
            return false;
        }
        int primeiro = digitoVerificadorCnpj(digitos, 12);
        int segundo = digitoVerificadorCnpj(digitos, 13);
        return primeiro == digitoEm(digitos, 12) && segundo == digitoEm(digitos, 13);
    }

    /**
     * Aceita CPF ou CNPJ, decidindo pelo comprimento. Usado no destinatário da
     * NFC-e, onde o consumidor pode informar qualquer um dos dois.
     */
    public static boolean cpfOuCnpjValido(String documento) {
        String digitos = apenasDigitos(documento);
        return switch (digitos.length()) {
            case TAMANHO_CPF -> cpfValido(digitos);
            case TAMANHO_CNPJ -> cnpjValido(digitos);
            default -> false;
        };
    }

    public static void validarCnpjEmitente(String cnpj) {
        if (!cnpjValido(cnpj)) {
            throw new IllegalArgumentException("CNPJ do emitente inválido");
        }
    }

    /**
     * Valida o documento do consumidor. Vazio é <b>permitido</b>: na NFC-e a
     * identificação do destinatário é opcional ("consumidor não identificado").
     */
    public static void validarDocumentoConsumidor(String documento) {
        String digitos = apenasDigitos(documento);
        if (digitos.isEmpty()) {
            return;
        }
        if (!cpfOuCnpjValido(digitos)) {
            throw new IllegalArgumentException("CPF/CNPJ do consumidor inválido");
        }
    }

    // ------------------------------------------------------- Códigos do produto

    public static boolean ncmValido(String ncm) {
        String digitos = apenasDigitos(ncm);
        return digitos.length() == TAMANHO_NCM;
    }

    public static void validarNcm(String ncm) {
        if (!ncmValido(ncm)) {
            throw new IllegalArgumentException("NCM deve ter 8 dígitos");
        }
    }

    public static boolean cfopValido(String cfop) {
        String digitos = apenasDigitos(cfop);
        return digitos.length() == TAMANHO_CFOP && digitos.charAt(0) >= '1' && digitos.charAt(0) <= '7';
    }

    public static void validarCfop(String cfop) {
        if (!cfopValido(cfop)) {
            throw new IllegalArgumentException("CFOP deve ter 4 dígitos e começar entre 1 e 7");
        }
    }

    public static boolean cestValido(String cest) {
        return apenasDigitos(cest).length() == TAMANHO_CEST;
    }

    /**
     * GTIN (EAN/UPC) válido: 8, 12, 13 ou 14 dígitos com dígito verificador
     * correto. Código de barras interno da loja não é GTIN — nesse caso o campo
     * deve ficar vazio, e a nota vai com o literal {@code SEM GTIN}.
     */
    public static boolean gtinValido(String gtin) {
        String digitos = apenasDigitos(gtin);
        int tamanho = digitos.length();
        if (tamanho != 8 && tamanho != 12 && tamanho != 13 && tamanho != 14) {
            return false;
        }
        int soma = 0;
        // Da direita para a esquerda, ignorando o DV: pesos alternam 3 e 1.
        for (int i = tamanho - 2, posicao = 0; i >= 0; i--, posicao++) {
            int peso = posicao % 2 == 0 ? 3 : 1;
            soma += digitoEm(digitos, i) * peso;
        }
        int dv = (10 - (soma % 10)) % 10;
        return dv == digitoEm(digitos, tamanho - 1);
    }

    // -------------------------------------------------------- Chave de acesso

    /**
     * Confere os 44 dígitos e o dígito verificador (módulo 11) da chave de
     * acesso. Serve para detectar chave truncada ou corrompida antes de gravá-la
     * como se fosse boa — foi exatamente o que o emissor simulado produzia.
     */
    public static boolean chaveAcessoValida(String chave) {
        String digitos = apenasDigitos(chave);
        if (digitos.length() != TAMANHO_CHAVE_ACESSO) {
            return false;
        }
        return digitoVerificadorChave(digitos.substring(0, 43)) == digitoEm(digitos, 43);
    }

    /**
     * Calcula o dígito verificador (módulo 11) dos 43 primeiros dígitos da chave.
     *
     * @throws IllegalArgumentException se não receber exatamente 43 dígitos
     */
    public static int digitoVerificadorChave(String chaveSemDv) {
        String digitos = apenasDigitos(chaveSemDv);
        if (digitos.length() != TAMANHO_CHAVE_ACESSO - 1) {
            throw new IllegalArgumentException("Chave de acesso sem DV deve ter 43 dígitos");
        }
        int soma = 0;
        int peso = 2;
        for (int i = digitos.length() - 1; i >= 0; i--) {
            soma += digitoEm(digitos, i) * peso;
            peso = peso == 9 ? 2 : peso + 1;
        }
        int resto = soma % 11;
        return (resto == 0 || resto == 1) ? 0 : 11 - resto;
    }

    // ------------------------------------------------------------------ Apoio

    private static int digitoVerificadorCpf(String digitos, int posicao) {
        int soma = 0;
        int peso = posicao + 1;
        for (int i = 0; i < posicao; i++) {
            soma += digitoEm(digitos, i) * peso--;
        }
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }

    private static int digitoVerificadorCnpj(String digitos, int posicao) {
        int soma = 0;
        int peso = posicao - 7;
        for (int i = 0; i < posicao; i++) {
            soma += digitoEm(digitos, i) * peso;
            peso = peso == 2 ? 9 : peso - 1;
        }
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }

    private static boolean todosDigitosIguais(String digitos) {
        return digitos.chars().distinct().count() == 1;
    }

    private static int digitoEm(String digitos, int indice) {
        return digitos.charAt(indice) - '0';
    }
}
