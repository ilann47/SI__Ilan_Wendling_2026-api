package com.kaneko.estacionamento.financeiro;

import com.kaneko.estacionamento.common.exception.ConflitoException;
import java.math.BigDecimal;

final class FinanceiroRegras {
    private static final int ESCALA = 6;

    private FinanceiroRegras() { }

    static BigDecimal totalEmMilionesimos(BigDecimal original, BigDecimal desconto, BigDecimal juros,
            BigDecimal multa, BigDecimal informado) {
        for (BigDecimal valor : new BigDecimal[]{original, desconto, juros, multa}) {
            if (valor == null || valor.signum() < 0 || valor.stripTrailingZeros().scale() > ESCALA
                    || valor.precision() - valor.scale() > 13) {
                throw new ConflitoException("Valores monetários devem ser não negativos e ter até " + ESCALA + " casas decimais.");
            }
        }
        BigDecimal total = original.subtract(desconto).add(juros).add(multa);
        if (desconto.compareTo(original) > 0 || total.signum() < 0 || total.precision() - total.scale() > 13
                || (informado != null && informado.compareTo(total) != 0)) {
            throw new ConflitoException("O total deve corresponder ao valor original menos desconto, mais juros e multa.");
        }
        return total;
    }

    static void validarBaixaEmMilionesimos(BigDecimal valor) {
        if (valor == null || valor.signum() <= 0 || valor.stripTrailingZeros().scale() > ESCALA) {
            throw new ConflitoException("A baixa deve ser positiva e ter até seis casas decimais.");
        }
    }
}
