package com.myemail.repository;

import com.myemail.model.Email;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface EmailRepository extends JpaRepository<Email, Long> {
    Page<Email> findByOwnerIdAndFolderAndIsDeletedFalseOrderByReceivedDateDesc(Long ownerId, String folder, Pageable pageable);
    List<Email> findByOwnerIdAndFolderAndIsDeletedFalseOrderByReceivedDateDesc(Long ownerId, String folder);
    Optional<Email> findByIdAndOwnerId(Long id, Long ownerId);
    List<Email> findByMessageId(String messageId);
    List<Email> findByDomainId(Long domainId);

    @Query("SELECT COALESCE(MAX(e.uid), 0) FROM Email e WHERE e.owner.id = :ownerId")
    Integer getMaxUidByOwnerId(@Param("ownerId") Long ownerId);

    @Query("SELECT e FROM Email e WHERE e.owner.id = :ownerId AND e.uid = :uid AND e.folder = :folder")
    Optional<Email> findByUidAndFolder(@Param("ownerId") Long ownerId, @Param("uid") Integer uid, @Param("folder") String folder);

    @Query("SELECT e FROM Email e WHERE e.owner.id = :ownerId AND e.folder = :folder AND e.isDeleted = false AND e.uid > :sinceUid")
    List<Email> findByUidGreaterThan(@Param("ownerId") Long ownerId, @Param("folder") String folder, @Param("sinceUid") Integer sinceUid);

    @Modifying
    @Query("UPDATE Email e SET e.folder = :newFolder WHERE e.id = :id")
    void moveToFolder(@Param("id") Long id, @Param("newFolder") String newFolder);

    @Modifying
    @Query("UPDATE Email e SET e.isRead = :isRead WHERE e.id = :id")
    void setReadStatus(@Param("id") Long id, @Param("isRead") Boolean isRead);

    @Modifying
    @Query("UPDATE Email e SET e.isFlagged = :isFlagged WHERE e.id = :id")
    void setFlaggedStatus(@Param("id") Long id, @Param("isFlagged") Boolean isFlagged);

    Long countByOwnerIdAndFolderAndIsDeletedFalse(Long ownerId, String folder);
    Long countByDomainId(Long domainId);

    @Query("SELECT COALESCE(SUM(e.size), 0) FROM Email e WHERE e.owner.id = :ownerId")
    Long getTotalSizeByOwnerId(@Param("ownerId") Long ownerId);

    @Query("SELECT COALESCE(SUM(e.size), 0) FROM Email e")
    Long getTotalSizeAll();

    @Query("SELECT COALESCE(SUM(e.size), 0) FROM Email e WHERE e.domain.id = :domainId")
    Long getTotalSizeByDomainId(@Param("domainId") Long domainId);
}
