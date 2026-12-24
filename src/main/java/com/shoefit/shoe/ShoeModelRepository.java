package com.shoefit.shoe;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ShoeModelRepository extends JpaRepository<ShoeModel, Long> {
    List<ShoeModel> findAllByOrderByBrandAscNameAsc();

    /** 추천 후보(active). */
    List<ShoeModel> findByActiveTrue();

    List<ShoeModel> findByActiveTrueOrderByBrandAscNameAsc();
}
