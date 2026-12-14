package com.swain.ChargeHarbour.repository;

import java.util.Optional;

import com.swain.ChargeHarbour.entity.UserAccount;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<UserAccount, Long> {

    Optional<UserAccount> findByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UserAccount u where u.id = :id")
    Optional<UserAccount> lockById(long id);

    @Modifying
    @Query(value = """
            insert into chargeharbour.users (email, display_name, password_hash, role)
            values (:email, 'Station administrator', :passwordHash, 'ADMIN')
            on conflict (email) do nothing
            """, nativeQuery = true)
    void insertAdminIfAbsent(String email, String passwordHash);
}
