package com.kaneko.estacionamento.common.util;

import com.kaneko.estacionamento.common.exception.CampoInvalidoException;

/**
 * Utilitario para normalizacao de documentos (CPF/CNPJ). Armazena-se apenas os
 * digitos, tornando a unicidade robusta a mascaras diferentes (por exemplo
 * {@code 123.456.789-09} e {@code 12345678909} passam a colidir corretamente).
 */
public final class Documentos {

    private Documentos() {
    }

    /**
     * Retorna somente os digitos do valor, ou string vazia quando nenhum digito
     * estiver presente.
     */
    public static String soDigitos(String valor) {
        if (valor == null) {
            return null;
        }
        return valor.replaceAll("\\D", "");
    }

    /**
     * Extrai os digitos obrigatorios do campo informado, lancando
     * {@link CampoInvalidoException} quando o resultado ficar vazio.
     */
    public static String exigirDigitos(String valor, String campo, String mensagem) {
        String digitos = soDigitos(valor);
        if (digitos == null || digitos.isEmpty()) {
            throw new CampoInvalidoException(campo, mensagem);
        }
        return digitos;
    }
}
