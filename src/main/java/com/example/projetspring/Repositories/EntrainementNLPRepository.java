// Repositories/EntrainementNLPRepository.java
package com.example.projetspring.Repositories;

import com.example.projetspring.Models.EntrainementNLP;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface EntrainementNLPRepository extends JpaRepository<EntrainementNLP, Long> {
    List<EntrainementNLP> findByDatasetIdOrderByDateEntrainementDesc(Long datasetId);
}