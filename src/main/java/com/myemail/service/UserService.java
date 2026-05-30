package com.myemail.service;

import com.myemail.dto.LoginResponse;
import com.myemail.model.Domain;
import com.myemail.model.User;
import com.myemail.repository.DomainRepository;
import com.myemail.repository.UserRepository;
import com.myemail.security.JwtUtil;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class UserService {

    private final UserRepository userRepo;
    private final DomainRepository domainRepo;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public UserService(UserRepository userRepo, DomainRepository domainRepo,
                       PasswordEncoder passwordEncoder, JwtUtil jwtUtil) {
        this.userRepo = userRepo;
        this.domainRepo = domainRepo;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    public LoginResponse login(String username, String password) {
        User user = userRepo.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (!"ACTIVE".equals(user.getStatus())) {
            throw new RuntimeException("User is disabled");
        }
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new RuntimeException("Invalid password");
        }
        user.setLastLogin(LocalDateTime.now());
        userRepo.save(user);
        String token = jwtUtil.generateToken(user.getId(), user.getUsername(), user.getRole());
        return new LoginResponse(token, user.getUsername(), user.getRole(), user.getEmailAddr());
    }

    @Transactional
    public User createUser(String username, String password, String displayName,
                           String role, Long domainId, Long quota) {
        if (userRepo.existsByUsername(username)) {
            throw new RuntimeException("Username already exists");
        }
        Domain domain = domainRepo.findById(domainId)
                .orElseThrow(() -> new RuntimeException("Domain not found"));
        String emailAddr = username + "@" + domain.getDomainName();
        if (userRepo.existsByEmailAddr(emailAddr)) {
            throw new RuntimeException("Email address already exists");
        }
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setDisplayName(displayName);
        user.setRole(role);
        user.setDomain(domain);
        user.setEmailAddr(emailAddr);
        user.setQuota(quota != null ? quota : 1073741824L);
        user.setStatus("ACTIVE");
        return userRepo.save(user);
    }

    @Transactional
    public User updateUser(Long id, String displayName, String password,
                           Long domainId, Long quota, String status) {
        User user = userRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (displayName != null) user.setDisplayName(displayName);
        if (password != null && !password.isEmpty()) {
            user.setPassword(passwordEncoder.encode(password));
        }
        if (domainId != null) {
            Domain domain = domainRepo.findById(domainId)
                    .orElseThrow(() -> new RuntimeException("Domain not found"));
            String newEmail = user.getUsername() + "@" + domain.getDomainName();
            if (!newEmail.equals(user.getEmailAddr()) && userRepo.existsByEmailAddr(newEmail)) {
                throw new RuntimeException("Email address already exists");
            }
            user.setDomain(domain);
            user.setEmailAddr(newEmail);
        }
        if (quota != null) user.setQuota(quota);
        if (status != null) user.setStatus(status);
        return userRepo.save(user);
    }

    @Transactional
    public void deleteUser(Long id) {
        User user = userRepo.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setStatus("DISABLED");
        userRepo.save(user);
    }

    public User getUserById(Long id) {
        return userRepo.findById(id).orElseThrow(() -> new RuntimeException("User not found"));
    }

    public Optional<User> getUserByUsername(String username) {
        return userRepo.findByUsername(username);
    }

    public Optional<User> getUserByEmail(String email) {
        return userRepo.findByEmailAddr(email);
    }

    public List<User> getAllUsers() {
        return userRepo.findAll();
    }

    public List<User> getUsersByDomain(Long domainId) {
        return userRepo.findByDomainId(domainId);
    }

    @Transactional
    public void initAdminUser() {
        if (!userRepo.existsByUsername("admin")) {
            Domain domain = domainRepo.findByDomainName("localhost")
                    .orElseGet(() -> {
                        Domain d = new Domain();
                        d.setDomainName("localhost");
                        d.setVerified(true);
                        return domainRepo.save(d);
                    });
            User admin = new User();
            admin.setUsername("admin");
            admin.setPassword(passwordEncoder.encode("admin123"));
            admin.setDisplayName("System Administrator");
            admin.setRole("ADMIN");
            admin.setDomain(domain);
            admin.setEmailAddr("admin@localhost");
            admin.setQuota(Long.MAX_VALUE);
            admin.setStatus("ACTIVE");
            userRepo.save(admin);
        }
    }
}
