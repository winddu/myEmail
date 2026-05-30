package com.myemail.repository;

import com.myemail.model.AliyunAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface AliyunAccountRepository extends JpaRepository<AliyunAccount, Long> {
    Optional<AliyunAccount> findByIsDefaultTrue();
}
