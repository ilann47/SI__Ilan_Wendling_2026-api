-- Libera origens operacionais de pátio (movimentação e mensalista) na Nota de Serviço tenant-aware,
-- garantindo integridade de tenant por FK composta e gatilho de validação.
ALTER TABLE nota_servico DROP CONSTRAINT ck_nota_servico_origem_contextual;

ALTER TABLE nota_servico
    ADD CONSTRAINT fk_nota_servico_mensalista_tenant
        FOREIGN KEY (organizacao_id, mensalista_id)
        REFERENCES mensalista (organizacao_id, id) ON DELETE RESTRICT,
    ADD CONSTRAINT fk_nota_servico_movimentacao_tenant
        FOREIGN KEY (organizacao_id, movimentacao_id)
        REFERENCES movimentacao (organizacao_id, id) ON DELETE RESTRICT;

DROP TRIGGER tg_nota_servico_owner_v57 ON nota_servico;

CREATE OR REPLACE FUNCTION validar_nota_servico_owner_v57() RETURNS trigger
LANGUAGE plpgsql SET search_path FROM CURRENT AS $$
DECLARE
    owner_ref BIGINT;
    cliente_mensalista BIGINT;
BEGIN
    SELECT organizacao_id INTO owner_ref FROM cliente WHERE id = NEW.cliente_id;
    IF NOT FOUND OR owner_ref IS DISTINCT FROM NEW.organizacao_id THEN
        RAISE EXCEPTION 'owner da nota diverge do cliente [fk_nota_servico_cliente_tenant]'
            USING ERRCODE = '23503', CONSTRAINT = 'fk_nota_servico_cliente_tenant';
    END IF;

    IF NEW.servico_id IS NOT NULL THEN
        SELECT organizacao_id INTO owner_ref FROM servico WHERE id = NEW.servico_id;
        IF NOT FOUND OR owner_ref IS DISTINCT FROM NEW.organizacao_id THEN
            IF NEW.organizacao_id IS NULL THEN
                RAISE EXCEPTION 'nota global exige servico sem owner [fk_nota_servico_servico_owner]'
                    USING ERRCODE = '23503', CONSTRAINT = 'fk_nota_servico_servico_owner';
            END IF;
            RAISE EXCEPTION 'owner da nota diverge do servico [fk_nota_servico_servico_tenant]'
                USING ERRCODE = '23503', CONSTRAINT = 'fk_nota_servico_servico_tenant';
        END IF;
    END IF;

    IF NEW.condicao_pagamento_id IS NOT NULL THEN
        SELECT organizacao_id INTO owner_ref FROM condicao_pagamento WHERE id = NEW.condicao_pagamento_id;
        IF NOT FOUND OR owner_ref IS DISTINCT FROM NEW.organizacao_id THEN
            RAISE EXCEPTION 'owner da nota diverge da condicao [fk_nota_servico_condicao_tenant]'
                USING ERRCODE = '23503', CONSTRAINT = 'fk_nota_servico_condicao_tenant';
        END IF;
    END IF;

    IF NEW.forma_pagamento_id IS NOT NULL THEN
        SELECT organizacao_id INTO owner_ref FROM forma_pagamento WHERE id = NEW.forma_pagamento_id;
        IF NOT FOUND OR owner_ref IS DISTINCT FROM NEW.organizacao_id THEN
            RAISE EXCEPTION 'owner da nota diverge da forma [fk_nota_servico_forma_tenant]'
                USING ERRCODE = '23503', CONSTRAINT = 'fk_nota_servico_forma_tenant';
        END IF;
    END IF;

    IF NEW.movimentacao_id IS NOT NULL THEN
        SELECT organizacao_id INTO owner_ref FROM movimentacao WHERE id = NEW.movimentacao_id;
        IF NOT FOUND OR owner_ref IS DISTINCT FROM NEW.organizacao_id THEN
            RAISE EXCEPTION 'owner da nota diverge da movimentacao [fk_nota_servico_movimentacao_tenant]'
                USING ERRCODE = '23503', CONSTRAINT = 'fk_nota_servico_movimentacao_tenant';
        END IF;
    END IF;

    IF NEW.mensalista_id IS NOT NULL THEN
        SELECT organizacao_id, cliente_id INTO owner_ref, cliente_mensalista
          FROM mensalista WHERE id = NEW.mensalista_id;
        IF NOT FOUND OR owner_ref IS DISTINCT FROM NEW.organizacao_id THEN
            RAISE EXCEPTION 'owner da nota diverge do mensalista [fk_nota_servico_mensalista_tenant]'
                USING ERRCODE = '23503', CONSTRAINT = 'fk_nota_servico_mensalista_tenant';
        END IF;
        IF cliente_mensalista IS DISTINCT FROM NEW.cliente_id THEN
            RAISE EXCEPTION 'cliente da nota diverge do mensalista [ck_nota_servico_mensalista_cliente]'
                USING ERRCODE = '23514', CONSTRAINT = 'ck_nota_servico_mensalista_cliente';
        END IF;
    END IF;

    RETURN NEW;
END;
$$;

CREATE TRIGGER tg_nota_servico_owner_v57
BEFORE INSERT OR UPDATE OF organizacao_id, cliente_id, servico_id, condicao_pagamento_id, forma_pagamento_id, movimentacao_id, mensalista_id
ON nota_servico FOR EACH ROW EXECUTE FUNCTION validar_nota_servico_owner_v57();
