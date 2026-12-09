package com.placementhub.auth.security;

import com.placementhub.auth.repository.UserRepository;
import com.placementhub.auth.service.EmailNormalizer;
import java.time.Clock;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AppUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final Clock clock;

    public AppUserDetailsService(UserRepository userRepository, Clock clock) {
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        return userRepository.findByEmail(EmailNormalizer.normalize(email))
                .filter(user -> user.getPasswordHash() != null) // Google-only accounts cannot use a password
                .map(user -> AppUserPrincipal.from(user, clock.instant()))
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
    }
}
