package com.kaneko.estacionamento;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Verifica que a documentacao OpenAPI (springdoc) sobe no contexto Boot 4 e
 * publica os endpoints do cadastro de Pais.
 */
@SpringBootTest
@AutoConfigureMockMvc
class OpenApiDocsTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void publicaContinuidadeOperacionalEUploadXmlBinario() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/administrative-sales']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/administrative-sales/{id}']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/administrative-sales/{id}/outbound-note']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/administrative-sales/{id}/documents']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/administrative-sales/{id}/confirmation']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/administrative-sales/{id}/cancellation']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/notas-saida'].post").exists())
                .andExpect(jsonPath("$.paths['/api/notas-saida/{id}/confirmacao'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/purchase-orders']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/purchase-orders/{id}']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/service-orders/{id}/service-note'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/service-orders/{id}/documents'].get").exists())
                .andExpect(jsonPath("$.paths['/api/contas-pagar/resumo'].get").exists())
                .andExpect(jsonPath("$.paths['/api/contas-receber/{id}/baixas'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/operational-pendencies'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/stock-movements/{id}/origin'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/stock-adjustments']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/stock-movements/{id}/compensation']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/notas-entrada/importacoes'].get").exists())
                .andExpect(jsonPath("$.paths['/api/notas-entrada/importacoes'].post.requestBody.content['application/xml'].schema.format").value("binary"))
                .andExpect(jsonPath("$.paths['/api/notas-entrada/importacoes/{id}/conciliacao'].put").exists())
                .andExpect(jsonPath("$.paths['/api/notas-entrada/importacoes/{id}/conferencia'].post").exists())
                .andExpect(jsonPath("$.paths['/api/notas-entrada/previa'].post").exists())
                .andExpect(jsonPath("$.paths['/api/notas-entrada/{id}'].put").exists())
                .andExpect(jsonPath("$.paths['/api/notas-entrada/{id}/previa'].post").exists())
                .andExpect(jsonPath("$.paths['/api/notas-entrada/recebimentos-legados']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/notas-entrada/importacoes/{id}/previa'].get").exists())
                .andExpect(jsonPath("$.paths['/api/notas-entrada/importacoes/{id}/confirmacao'].post").exists());
    }

    @Test
    void publicaOpenApiComEndpointsDePais() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists())
                .andExpect(jsonPath("$.paths['/api/paises']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/organizations'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/organizations'].get").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/organizations/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/organizations/{id}'].patch").exists())
                .andExpect(jsonPath("$.paths['/api/v1/organizations/{id}'].put").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/organizations/{id}'].delete").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/organizations/{organizationId}/memberships'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/organizations/{organizationId}/memberships'].get").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/organizations/{organizationId}/memberships/{membershipId}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/organizations/{organizationId}/memberships/{membershipId}'].patch").exists())
                .andExpect(jsonPath("$.paths['/api/v1/me'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/me/password'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/me/organizations'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/me/active-organization'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/me/permissions'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/search'].get").exists())
                .andExpect(jsonPath("$.paths['/api/notas-entrada/{id}/detalhes'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/organizations/{organizationId}/memberships/{membershipId}/role-assignments'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/organizations/{organizationId}/memberships/{membershipId}/role-assignments'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/organizations/{organizationId}/memberships/{membershipId}/role-assignments/{assignmentId}'].delete").exists())
                .andExpect(jsonPath("$.paths['/api/v1/parking-facilities'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/parking-facilities'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/parking-facilities/management'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/parking-facilities/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/parking-facilities/{id}'].put.parameters[?(@.name == 'If-Match')].required").value(true))
                .andExpect(jsonPath("$.paths['/api/v1/parking-facilities/{parkingFacilityId}/sectors'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/sectors/{sectorId}/spaces'].post.requestBody.required").value(true))
                .andExpect(jsonPath("$.paths['/api/v1/sectors/{sectorId}/spaces:batch'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/spaces'].get.parameters[?(@.name == 'code')].in").value("query"))
                .andExpect(jsonPath("$.paths['/api/v1/spaces'].get.parameters[?(@.name == 'sectorId')].in").value("query"))
                .andExpect(jsonPath("$.paths['/api/v1/spaces/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/spaces/{id}/status'].patch.parameters[?(@.name == 'If-Match')].required").value(true))
                .andExpect(jsonPath("$.paths['/api/v1/spaces/{id}'].put.parameters[?(@.name == 'If-Match')].required").value(true))
                .andExpect(jsonPath("$.paths['/api/v1/sectors'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/sectors/management'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/sectors/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/sectors/{id}'].put.parameters[?(@.name == 'If-Match')].required").value(true))
                .andExpect(jsonPath("$.paths['/api/v1/venues'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/venues'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/venues/management'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/venues/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/venues/{id}'].put.parameters[?(@.name == 'If-Match')].required").value(true))
                .andExpect(jsonPath("$.paths['/api/v1/installation-cities'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/events'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/events'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/events/{eventoId}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/events/{eventoId}/parking-allocations'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/events/{eventoId}/parking-allocations'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/parking-allocations/{alocacaoId}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/parking-allocations/{alocacaoId}'].patch").exists())
                .andExpect(jsonPath("$.paths['/api/v1/parking-allocations/{alocacaoId}'].delete").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/events/{eventoId}/parking-products'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/events/{eventoId}/parking-products'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/parking-products/{produtoId}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/parking-products/{produtoId}/price-tiers'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/parking-products/{produtoId}/price-tiers'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/parking-products/{produtoId}/publication'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/events/{eventoId}/publication'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/events/{eventoId}/availability'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/events/{eventoId}/sales-opening'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/inventory-holds'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/inventory-holds/{holdId}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/inventory-holds/{holdId}/release'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/orders'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/orders'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/orders/{orderId}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/orders/{orderId}/manual-confirmation'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/orders/{orderId}/cancellation'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/orders/{orderId}/credentials'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/credentials/{credentialId}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/credentials/{credentialId}/qr-code'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/credentials/{credentialId}/blocking'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/events/{eventoId}/sales-closing'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/events/{eventoId}/operation-start'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/check-ins'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/check-outs'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/access-validations'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/access-attempts'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/events/{eventoId}/operation-closing'].post").exists());
    }
}
