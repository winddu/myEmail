package com.myemail.repository;

import com.myemail.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);
    Optional<User> findByEmailAddr(String emailAddr);
    List<User> findByRole(String role);
    List<User> findByDomainId(Long domainId);
    boolean existsByUsername(String username);
    boolean existsByEmailAddr(String emailAddr);

    @Modifying
    @Query("UPDATE User u SET u.storageUsed = u.storageUsed + ?2 WHERE u.id = ?1")
    void addStorageUsed(Long userId, Long size);

    @Modifying
    @Query("UPDATE User u SET u.storageUsed = u.storageUsed - ?2 WHERE u.id = ?1")
    void subtractStorageUsed(Long userId, Long size);
}
