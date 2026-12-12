package com.sep.clientservice.merchant;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface MerchantMethodConfigRepository extends JpaRepository<MerchantMethodConfig, MerchantMethodConfigId> {

    @EntityGraph(attributePaths = "field")
    List<MerchantMethodConfig> findByIdMerchantId(String merchantId);

    @Modifying
    @Query("delete from MerchantMethodConfig c where c.id.fieldId = :fieldId")
    int deleteByFieldId(Long fieldId);
}
