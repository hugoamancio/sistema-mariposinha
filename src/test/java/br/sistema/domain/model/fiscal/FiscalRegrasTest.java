package br.sistema.domain.model.fiscal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FiscalRegrasTest {

    @Nested
    @DisplayName("CNPJ")
    class Cnpj {

        @ParameterizedTest
        @ValueSource(strings = {
                "11222333000181",
                "11.222.333/0001-81",
                "34028316000103"   // ECT — CNPJ público, dígitos conferem
        })
        void aceitaCnpjComDigitoVerificadorCorreto(String cnpj) {
            assertTrue(FiscalRegras.cnpjValido(cnpj));
        }

        @Test
        void recusaCnpjComDigitoVerificadorErrado() {
            assertFalse(FiscalRegras.cnpjValido("11222333000182"));
        }

        @Test
        void recusaCnpjComTamanhoErrado() {
            assertFalse(FiscalRegras.cnpjValido("1122233300018"));
            assertFalse(FiscalRegras.cnpjValido(""));
            assertFalse(FiscalRegras.cnpjValido(null));
        }

        /**
         * Sequências repetidas passam na conta do dígito verificador — é
         * justamente por isso que precisam ser barradas à parte.
         */
        @Test
        void recusaSequenciaDeDigitosIguais() {
            assertFalse(FiscalRegras.cnpjValido("00000000000000"));
            assertFalse(FiscalRegras.cnpjValido("11111111111111"));
        }
    }

    @Nested
    @DisplayName("CPF")
    class Cpf {

        @ParameterizedTest
        @ValueSource(strings = {"52998224725", "529.982.247-25", "11144477735"})
        void aceitaCpfValido(String cpf) {
            assertTrue(FiscalRegras.cpfValido(cpf));
        }

        @Test
        void recusaCpfInvalido() {
            assertFalse(FiscalRegras.cpfValido("52998224726"));
            assertFalse(FiscalRegras.cpfValido("11111111111"));
            assertFalse(FiscalRegras.cpfValido("123"));
        }

        @Test
        void cpfOuCnpjDecidePeloComprimento() {
            assertTrue(FiscalRegras.cpfOuCnpjValido("52998224725"));
            assertTrue(FiscalRegras.cpfOuCnpjValido("11222333000181"));
            assertFalse(FiscalRegras.cpfOuCnpjValido("1234567890"));
        }
    }

    @Nested
    @DisplayName("Documento do consumidor")
    class DocumentoConsumidor {

        /** Consumidor não identificado é o caso normal da NFC-e, não um erro. */
        @Test
        void aceitaDocumentoVazio() {
            FiscalRegras.validarDocumentoConsumidor("");
            FiscalRegras.validarDocumentoConsumidor(null);
            FiscalRegras.validarDocumentoConsumidor("   ");
        }

        @Test
        void recusaDocumentoPreenchidoEInvalido() {
            IllegalArgumentException erro = assertThrows(
                    IllegalArgumentException.class,
                    () -> FiscalRegras.validarDocumentoConsumidor("11111111111"));
            assertTrue(erro.getMessage().contains("CPF/CNPJ"));
        }
    }

    @Nested
    @DisplayName("Códigos do produto")
    class CodigosProduto {

        @Test
        void ncmPrecisaTerOitoDigitos() {
            assertTrue(FiscalRegras.ncmValido("61091000"));
            assertTrue(FiscalRegras.ncmValido("6109.10.00"));
            assertFalse(FiscalRegras.ncmValido("6109100"));
            assertFalse(FiscalRegras.ncmValido(""));
            assertThrows(IllegalArgumentException.class, () -> FiscalRegras.validarNcm("123"));
        }

        @Test
        void cfopPrecisaTerQuatroDigitosComecandoEntreUmESete() {
            assertTrue(FiscalRegras.cfopValido("5102"));
            assertTrue(FiscalRegras.cfopValido("6.102"));
            assertFalse(FiscalRegras.cfopValido("102"));
            assertFalse(FiscalRegras.cfopValido("8102"));
            assertFalse(FiscalRegras.cfopValido("0102"));
        }

        @Test
        void cestPrecisaTerSeteDigitos() {
            assertTrue(FiscalRegras.cestValido("2806400"));
            assertFalse(FiscalRegras.cestValido("280640"));
        }
    }

    @Nested
    @DisplayName("GTIN")
    class Gtin {

        @ParameterizedTest
        @ValueSource(strings = {
                "7891000315507",  // EAN-13
                "4006381333931",  // EAN-13
                "96385074"        // EAN-8
        })
        void aceitaGtinComDigitoVerificadorCorreto(String gtin) {
            assertTrue(FiscalRegras.gtinValido(gtin));
        }

        @Test
        void recusaGtinComDigitoVerificadorErrado() {
            assertFalse(FiscalRegras.gtinValido("7891000315508"));
        }

        /**
         * Código interno da loja não é GTIN. Tem que ser recusado aqui, senão
         * viaja para o XML e a SEFAZ rejeita a nota.
         */
        @Test
        void recusaCodigoInternoDaLoja() {
            assertFalse(FiscalRegras.gtinValido("P3K9F2A1"));
            assertFalse(FiscalRegras.gtinValido("12345"));
        }
    }

    @Nested
    @DisplayName("Chave de acesso")
    class ChaveAcesso {

        /**
         * Os 43 dígitos que antecedem o verificador, montados campo a campo
         * conforme o layout: cUF(2) AAMM(4) CNPJ(14) modelo(2) série(3)
         * número(9) tipoEmissão(1) códigoNumérico(8).
         */
        private static final String CHAVE_SEM_DV =
                "35"                // cUF — São Paulo
                        + "2401"            // AAMM — janeiro de 2024
                        + "11222333000181"  // CNPJ do emitente
                        + "65"              // modelo — NFC-e
                        + "001"             // série
                        + "000000001"       // número da nota
                        + "1"               // tipo de emissão — normal
                        + "12345678";       // código numérico

        @Test
        void calculaDigitoVerificadorEValidaAChaveResultante() {
            String semDv = CHAVE_SEM_DV;
            assertEquals(43, semDv.length(), "pré-condição do teste");

            int dv = FiscalRegras.digitoVerificadorChave(semDv);
            assertTrue(dv >= 0 && dv <= 9);
            assertTrue(FiscalRegras.chaveAcessoValida(semDv + dv));
        }

        @Test
        void recusaChaveComDigitoVerificadorTrocado() {
            String semDv = CHAVE_SEM_DV;
            int dv = FiscalRegras.digitoVerificadorChave(semDv);
            int dvErrado = (dv + 1) % 10;
            assertFalse(FiscalRegras.chaveAcessoValida(semDv + dvErrado));
        }

        @Test
        void recusaChaveComTamanhoErrado() {
            assertFalse(FiscalRegras.chaveAcessoValida("123"));
            assertFalse(FiscalRegras.chaveAcessoValida("1".repeat(43)));
        }

        @Test
        void exigeExatamente43DigitosParaCalcularODigito() {
            assertThrows(IllegalArgumentException.class,
                    () -> FiscalRegras.digitoVerificadorChave("123"));
        }
    }

    @Test
    void apenasDigitosRemoveFormatacaoETrataNulo() {
        assertEquals("11222333000181", FiscalRegras.apenasDigitos("11.222.333/0001-81"));
        assertEquals("", FiscalRegras.apenasDigitos(null));
        assertEquals("", FiscalRegras.apenasDigitos("abc"));
    }
}
