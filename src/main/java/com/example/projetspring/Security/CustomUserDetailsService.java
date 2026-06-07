package com.example.projetspring.Security;

import com.example.projetspring.Models.Utilisateur;
import com.example.projetspring.Repositories.UtilisateurRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service("customUserDetailsService")
public class CustomUserDetailsService implements UserDetailsService {

    @Autowired
    private UtilisateurRepository utilisateurRepository;

    @Override
    @Transactional
    public UserDetails loadUserByUsername(String login) throws UsernameNotFoundException {
        Utilisateur utilisateur = utilisateurRepository.findByLogin(login)
                .orElseThrow(() -> new UsernameNotFoundException("Utilisateur non trouvé : " + login));
        System.out.println("=== LOGIN: " + utilisateur.getLogin());
        System.out.println("=== PASSWORD FROM DB: [" + utilisateur.getPassword() + "]");
        System.out.println("=== PASSWORD LENGTH: " + (utilisateur.getPassword() != null ? utilisateur.getPassword().length() : "NULL"));

        List<GrantedAuthority> authorities = utilisateur.getRoles().stream()
                .map(role -> {
                    String nom = role.getNomRole();
                    // "ADMIN_ROLE"     -> "ROLE_ADMIN"
                    // "ANNOTATOR_ROLE" -> "ROLE_ANNOTATOR"
                    if (nom.equals("ADMIN_ROLE"))     return new SimpleGrantedAuthority("ROLE_ADMIN");
                    if (nom.equals("ANNOTATOR_ROLE")) return new SimpleGrantedAuthority("ROLE_ANNOTATOR");
                    return new SimpleGrantedAuthority("ROLE_" + nom);
                })
                .collect(Collectors.toList());

        return new User(utilisateur.getLogin(), utilisateur.getPassword(), authorities);
    }
}