package com.myemail.repository;

import com.myemail.model.Attachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface AttachmentRepository extends JpaRepository<Attachment, Long> {
    List<Attachment> findByEmailId(Long emailId);
    List<Attachment> findByEmailIdAndIsInlineFalse(Long emailId);

    @Query("SELECT COALESCE(SUM(a.size), 0) FROM Attachment a WHERE a.email.owner.id = :ownerId")
    Long getTotalAttachmentSizeByOwnerId(@Param("ownerId") Long ownerId);

    @Query("SELECT COALESCE(SUM(a.size), 0) FROM Attachment a")
    Long getTotalAttachmentSize();
}
