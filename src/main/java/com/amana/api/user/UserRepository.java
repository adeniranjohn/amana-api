package com.amana.api.user;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    Optional<User> findByGoogleSubject(String googleSubject);

    /** Staff who should hear about new requests and worker interest. */
    List<User> findByRoleInAndActiveTrue(Collection<Role> roles);

    List<User> findByRoleInOrderByRoleAscFullNameAsc(Collection<Role> roles);
}
