package com.example.projetspring.Models;
import jakarta.persistence.*;
import lombok.*;
import com.example.projetspring.Models.Dataset;
@Entity
@Data
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = {"dataset"})  // ← ajouter exclude
public class ClassePossible {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String libelleClasse;

    @ManyToOne
    @JoinColumn(name = "dataset_id")
    private Dataset dataset;
}