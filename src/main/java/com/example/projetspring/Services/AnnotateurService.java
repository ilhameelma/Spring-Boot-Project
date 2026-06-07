package com.example.projetspring.Services;

import com.example.projetspring.Models.Annotateur;
import com.example.projetspring.Models.Role;
import com.example.projetspring.Repositories.AnnotateurRepository;
import com.example.projetspring.Repositories.RoleRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class AnnotateurService {

    @Autowired
    private AnnotateurRepository annotateurRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    public List<Annotateur> findAll() {
        return annotateurRepository.findAllByOrderByNomAsc();
    }

    public Optional<Annotateur> findById(Long id) {
        return annotateurRepository.findById(id);
    }

    public Annotateur creerAnnotateur(String nom, String prenom, String login, String password) {
        Annotateur annotateur = new Annotateur();
        annotateur.setNom(nom);
        annotateur.setPrenom(prenom);
        annotateur.setLogin(login);
        annotateur.setPassword(passwordEncoder.encode(password));

        Role role = roleRepository.findByNomRole("ANNOTATOR_ROLE")
                .orElseThrow(() -> new RuntimeException("Rôle ANNOTATOR_ROLE introuvable en base"));
        annotateur.getRoles().add(role);

        return annotateurRepository.save(annotateur);
    }

    public void deleteById(Long id) {
        annotateurRepository.deleteById(id);
    }
}