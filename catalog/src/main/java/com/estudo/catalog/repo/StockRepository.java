package com.estudo.catalog.repo;

import com.estudo.catalog.domain.Stock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface StockRepository extends JpaRepository<Stock, Long> {

    Optional<Stock> findByProductId(Long productId);

    /**
     * Decremento ATOMICO do estoque (Fase 11 / task 04 — elimina o oversell do
     * read-modify-write): o UPDATE so decrementa se houver saldo
     * (WHERE quantity >= :quantity). Rows affected: 1 = reservado; 0 = saldo
     * insuficiente (ou produto inexistente — o service distingue via
     * findByProductId). Duas sagas concorrentes nao vendem alem do saldo.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Stock s set s.quantity = s.quantity - :quantity "
            + "where s.productId = :productId and s.quantity >= :quantity")
    int decrement(@Param("productId") long productId, @Param("quantity") int quantity);

    /**
     * Incremento ATOMICo (liberacao/compensacao da saga): evita lost update do
     * read-modify-write em liberacoes concorrentes. Rows affected: 1 = liberado;
     * 0 = produto inexistente.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Stock s set s.quantity = s.quantity + :quantity where s.productId = :productId")
    int increment(@Param("productId") long productId, @Param("quantity") int quantity);
}