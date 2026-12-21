package com.estudo.gateway.contract;

import com.google.protobuf.Descriptors.Descriptor;
import com.google.protobuf.Descriptors.FieldDescriptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Helper dos testes de contrato do gateway (Fase 11 / task 11). Centraliza o
 * assert de descritor (nomes/numbers/tipos dos campos). Mesma estrategia dos
 * testes de contrato da Fase 5 (D-004 opcao (b)), aplicada a cada servico
 * consumido pelo gateway. A subida do servidor fake em localhost e feita em cada
 * teste (mesmo padrao do modulo order).
 */
final class ContractSupport {

    private ContractSupport() {
    }

    static void assertField(Descriptor message, String name, int number, FieldDescriptor.Type type) {
        FieldDescriptor field = message.findFieldByName(name);
        assertNotNull(field, "campo ausente no .proto: " + name + " (" + message.getName() + ")");
        assertEquals(number, field.getNumber(), "field number de " + name);
        assertEquals(type, field.getType(), "field type de " + name);
    }
}