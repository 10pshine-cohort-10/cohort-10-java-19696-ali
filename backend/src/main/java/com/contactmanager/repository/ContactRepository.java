package com.contactmanager.repository;

import com.contactmanager.entity.Contact;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContactRepository extends JpaRepository<Contact, Long> {

    Optional<Contact> findByIdAndOwnerId(Long id, Long ownerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Contact c where c.id = :id and c.owner.id = :ownerId")
    Optional<Contact> findByIdAndOwnerIdForUpdate(@Param("id") Long id, @Param("ownerId") Long ownerId);

    Page<Contact> findByOwnerId(Long ownerId, Pageable pageable);

    List<Contact> findByOwnerIdOrderByLastNameAscFirstNameAsc(Long ownerId);

    long countByOwnerId(Long ownerId);

    /**
     * Case-insensitive search on first name, last name and "first last".
     * {@code pattern} must already be lower-cased, wrapped in % and have its LIKE wildcards escaped with '!'
     * (the caller escapes user input; '!' is the escape character used in the query).
     */
    @Query("""
            select c from Contact c
            where c.owner.id = :ownerId
              and (lower(c.firstName) like :pattern escape '!'
                or lower(c.lastName) like :pattern escape '!'
                or lower(concat(c.firstName, ' ', c.lastName)) like :pattern escape '!')
            """)
    Page<Contact> search(@Param("ownerId") Long ownerId, @Param("pattern") String pattern, Pageable pageable);
}
