package com.trading.blockchain.repository;

import com.trading.blockchain.domain.Block;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** 【職責】Block 持久化。 */
public interface BlockRepository extends JpaRepository<Block, Long> {
    Optional<Block> findTopByOrderByBlockIndexDesc();

    List<Block> findAllByOrderByBlockIndexAsc();
}
