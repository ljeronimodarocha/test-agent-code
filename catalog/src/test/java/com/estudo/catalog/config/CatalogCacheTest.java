package com.estudo.catalog.config;

import org.junit.jupiter.api.Test;
import org.springframework.cache.interceptor.KeyGenerator;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Teste unitario da logica de cache do catalogo (Fase 11 / task 10). Cobre o
 * key generator da listagem paginada (funcao pura): chave por pagina/tamanho e
 * defaults quando nao ha parametros. A invalidacao pos-mutacao (@CacheEvict) eh
 * via AOP (requer contexto Spring) e ja eh exercida nos testes E2E.
 */
class CatalogCacheTest {

    private final KeyGenerator keyGenerator = new CacheConfig().productListKeyGenerator();

    private static class Holder {
        public void list() {
        }
    }

    private Method listMethod() {
        try {
            return Holder.class.getMethod("list");
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void geraChavePorPaginaETamanho() {
        Object key = keyGenerator.generate(new Holder(), listMethod(), new Object[]{2, 50});

        assertThat(key).isEqualTo("page:2:size:50");
    }

    @Test
    void usaDefaultsQuandoSemParametros() {
        Object key = keyGenerator.generate(new Holder(), listMethod(), new Object[]{});

        assertThat(key).isEqualTo("page:0:size:20");
    }

    @Test
    void usaDefaultsParaParametrosParciais() {
        // so o primeiro param (page); size cai para o default 20
        Object key = keyGenerator.generate(new Holder(), listMethod(), new Object[]{3});

        assertThat(key).isEqualTo("page:3:size:20");
    }
}